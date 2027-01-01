#include "rack.hpp"
#include "abi1-bounds.hpp"

#include <memory>
#include <thread>
#include <chrono>
// This pilot only admits pinned ARM64 AOT. No Wasmi fallback.
extern "C" void* flow_open(const uint8_t*,size_t){return nullptr;}
extern "C" int flow_event(void*,int,int,float){return -1;}
extern "C" int flow_defaults(const uint8_t*,size_t,float*){return -1;}
extern "C" int flow_render(void*,float*,size_t){return -1;}
extern "C" void flow_close(void*){}
namespace {
constexpr int map[16]={0,1,2,3,4,5,6,7,8,9,10,11,12,13,16,27};
constexpr int scale[16]={10,1,10,1,1,10,10,10,10,2,10,100,1,1,1,10};
struct Context {
 lab::Bytes binary; wasm_module_t module=nullptr; bool env=false;
 lab::Track track; lab::Block block{};
 int cursor=256, phase=0; float prev[2]{},next[2]{}; bool primed=false;
 bool fault=false;
 ~Context(){track.close();if(module)wasm_runtime_unload(module);if(env)wasm_runtime_destroy_thread_env();}
 bool open(){if(!lab::initRuntime())return false;
  if(!wasm_runtime_thread_env_inited()){env=wasm_runtime_init_thread_env();if(!env)return false;}
  char error[256]{};module=wasm_runtime_load(binary.data(),binary.size(),error,sizeof(error));
  if(!module||!track.init(module,error))return false;
  for(size_t i=0;i<30;i++)track.params[i]=flow07::Bounds[i].initial;
  return true;
 }
 bool advance(float* target){
  if(cursor==256){if(!track.render(block))return false;for(float v:block)if(!std::isfinite(v)||std::abs(v)>8)return false;cursor=0;}
  target[0]=block[2*cursor];target[1]=block[2*cursor+1];cursor++;return true;
 }
 // 48000→44100 rational linear SRC, no reset across DAW blocks.
 bool render(float* out){
  if(!primed){if(!advance(prev)||!advance(next))return false;primed=true;}
  for(int i=0;i<128;i++){for(int ch=0;ch<2;ch++)out[2*i+ch]=prev[ch]+(next[ch]-prev[ch])*(phase/147.f);
   phase+=160;while(phase>=147){phase-=147;prev[0]=next[0];prev[1]=next[1];if(!advance(next))return false;}}
  return true;
 }
};
thread_local std::unique_ptr<Context> ctx;
}

#include <iostream>
#include <fstream>
int main(int argc,char** argv){if(argc!=2)return 1;std::ifstream f(argv[1],std::ios::binary);Context c;c.binary.assign(std::istreambuf_iterator<char>(f),{});if(!c.open())return 2;uint64_t hash=1469598103934665603ULL;float out[256];for(int i=0;i<384;i++){if(i==0){for(int k:{48,55,60,67})if(!c.track.event({144,k,90}))return 3;}if(i==80)c.track.event({0,10,1800});if(i==160)for(int k:{48,55,60,67})c.track.event({128,k,0});if(i==200)c.track.event({144,64,100});if(i==300)c.track.event({128,64,0});if(!c.render(out))return 4;for(float v:out){uint32_t x;memcpy(&x,&v,4);hash=(hash^x)*1099511628211ULL;}}std::cout<<hash<<" 98304 values\n";}
