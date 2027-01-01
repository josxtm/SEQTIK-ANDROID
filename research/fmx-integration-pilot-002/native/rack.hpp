#pragma once
#include <wasm_export.h>

#include <algorithm>
#include <array>
#include <bitset>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <vector>

extern "C" {
void* flow_open(const uint8_t*, size_t);
int flow_event(void*, int, int, float);
int flow_defaults(const uint8_t*, size_t, float*);
int flow_render(void*, float*, size_t);
void flow_close(void*);
}

namespace lab {
using Bytes = std::vector<uint8_t>;
constexpr int Frames = 256, Samples = Frames * 2, Tracks = 32;
using Block = std::array<float, Samples>;
struct Event {
  int type, key;
  float value;
  int track = -1;
};

inline void onAbort(wasm_exec_env_t e, int, int, int, int) {
  wasm_runtime_set_exception(wasm_runtime_get_module_inst(e), "FMX abort");
}
inline int expose(wasm_exec_env_t, int, int, int, int) { return 0; }

// WAMR is process-wide. The loader mutates a private copy and native symbols
// must outlive the module. Only the pinned AOT binary is admitted by callers.
inline bool initRuntime() {
  static const bool ok = []() {
    static NativeSymbol symbols[] = {
        {"abort", (void*)onAbort, "(iiii)", nullptr},
        {"hostExposeBuffer", (void*)expose, "(iiii)i", nullptr}};
    return wasm_runtime_init() &&
           wasm_runtime_register_natives("env", symbols, 2);
  }();
  return ok;
}
struct Track {
  void* wasmi = nullptr;
  wasm_module_inst_t inst = nullptr;
  wasm_exec_env_t env = nullptr;
  wasm_function_inst_t on = nullptr, off = nullptr, process = nullptr;
  wasm_memory_inst_t memory = nullptr;
  uint32_t base = 0;
  std::array<float, 35> params{};
  int count=30;
  std::bitset<128> gates;
  Track() = default;
  Track(const Track&) = delete;
  ~Track() { close(); }
  void close() {
    if (wasmi) flow_close(wasmi);
    if (env) wasm_runtime_destroy_exec_env(env);
    if (inst) wasm_runtime_deinstantiate(inst);
    wasmi = nullptr;
    env = nullptr;
    inst = nullptr;
  }
  bool init(wasm_module_t mod, char* error, int n=30) {
    count=n;
    InstantiationArgs args{65536,0,17};
    inst = n==35?wasm_runtime_instantiate_ex(mod,&args,error,256):wasm_runtime_instantiate(mod, 65536, 0, error, 256);
    if (!inst || !(env = wasm_runtime_create_exec_env(inst, 65536)))
      return false;
    auto fn = [&](const char* n) {
      return wasm_runtime_lookup_function(inst, n);
    };
    auto check = [&](const char* n, uint32_t want) {
      uint32_t arg[2] = {};
      auto f = fn(n);
      return f && wasm_runtime_call_wasm(env, f, 0, arg) && arg[0] == want;
    };
    on = fn("noteOn");
    off = fn("noteOff");
    process = fn("process");
    auto init = fn("init");
    float sr = 48000.f;
    uint32_t a[2] = {};
    memcpy(a, &sr, 4);
    if (!on || !off || !process || !init || !check("getAbiVersion", 1) ||
        !check("getNumParams", count) || !wasm_runtime_call_wasm(env, init, 1, a))
      return false;
    memory = wasm_runtime_get_default_memory(inst);
    if (!memory || wasm_memory_get_bytes_per_page(memory) != 65536)
      return false;
    auto pages = wasm_memory_get_cur_page_count(memory);
    if (pages < 2 || pages >= 256 || (count==35&&(pages!=16||wasm_memory_get_max_page_count(memory)!=17)) || !wasm_memory_enlarge(memory, 1))
      return false;
    base = uint32_t(pages * 65536);
    return true;
  }
  bool event(Event e) {
    if (!std::isfinite(e.value) || e.key < 0) return false;
    if (e.type == 0) {
      if (e.key >= count) return false;
      params[e.key] = e.value;
    } else if ((e.type != 128 && e.type != 144) || e.key > 127 || e.value < 0 ||
               e.value > 127)
      return false;
    if (e.type != 0 && std::floor(e.value) != e.value) return false;
    bool down = e.type == 144 && e.value > 0;
    bool ok;
    if (wasmi) ok = flow_event(wasmi, e.type, e.key, e.value) == 0;
    else if (e.type == 0) ok = true;
    else {
      uint32_t args[2] = {uint32_t(e.key), uint32_t(e.value)};
      ok = wasm_runtime_call_wasm(env, down ? on : off, down ? 2 : 1, args);
    }
    if (ok && e.type != 0) gates.set(e.key, down);
    return ok;
  }
  bool render(Block& out,int frames=Frames) {
    if(frames<1||frames>Frames)return false;
    if (wasmi) return flow_render(wasmi, out.data(), frames) == frames;
    auto p = (uint8_t*)wasm_memory_get_base_address(memory);
    memcpy(p + 65536, params.data(), count*4);
    memset(p + base, 0, 4096 + frames * 4);
    uint32_t args[] = {0, 0, base, base + 4096, uint32_t(frames)};
    if (!wasm_runtime_call_wasm(env, process, 5, args)||(count==35&&wasm_memory_get_cur_page_count(memory)!=17)) return false;
    p = (uint8_t*)wasm_memory_get_base_address(memory);
    auto l = (const float*)(p + base), r = (const float*)(p + base + 4096);
    for (int i = 0; i < frames; i++) {
      out[i * 2] = l[i];
      out[i * 2 + 1] = r[i];
    }
    return true;
  }
};
struct Rack {
  std::array<Track, Tracks> tracks;
  Bytes binary;
  wasm_module_t module = nullptr;
  char error[256] = {};
  Block scratch{};
  bool ownsEnv = false;
  int count = 0;
  ~Rack() {
    for (auto& t : tracks) t.close();
    if (module) wasm_runtime_unload(module);
    if (ownsEnv) wasm_runtime_destroy_thread_env();
  }
  bool open(const Bytes& raw, const Bytes& aot, int n) {
    if (count || n < 1 || n > Tracks) return false;
    count = n;
    if (!aot.empty()) {
      if (!initRuntime()) return false;
      if (!wasm_runtime_thread_env_inited()) {
        ownsEnv = wasm_runtime_init_thread_env();
        if (!ownsEnv) return false;
      }
      binary = aot;
      module =
          wasm_runtime_load(binary.data(), binary.size(), error, sizeof(error));
      if (!module) return false;
    }
    if (flow_defaults(raw.data(), raw.size(), tracks[0].params.data()))
      return false;
    for (int i = 0; i < n; ++i) {
      auto& t = tracks[i];
      t.params = tracks[0].params;
      if (module) {
        if (!t.init(module, error)) return false;
      } else if (!(t.wasmi = flow_open(raw.data(), raw.size())))
        return false;
    }
    return true;
  }
  bool event(Event e) {
    if (e.track >= 0) return e.track < count && tracks[e.track].event(e);
    for (int i = 0; i < count; i++)
      if (!tracks[i].event(e)) return false;
    return true;
  }
  bool mix(Block& out) {
    out.fill(0);
    for (int i = 0; i < count; ++i) {
      if (!tracks[i].render(scratch)) return false;
      for (int j = 0; j < Samples; ++j) out[j] += scratch[j];
    }
    const float gain = 0.32f / count;
    for (float& x : out) {
      if (!std::isfinite(x)) return false;
      x = std::clamp(x * gain, -0.32f, 0.32f);
    }
    return true;
  }
};
}  // namespace lab
