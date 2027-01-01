#include "rack.hpp"
#include "abi1-bounds.hpp"
#include <jni.h>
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
#define JNI(name) Java_org_mwave_seqtik_soundlab_FmxPilot_##name
extern "C" JNIEXPORT jboolean JNICALL JNI(openNative)(JNIEnv* e,jclass,jbyteArray a){
 if(ctx||!a||e->GetArrayLength(a)!=64276)return false;
 auto x=std::make_unique<Context>();x->binary.resize(64276);e->GetByteArrayRegion(a,0,64276,reinterpret_cast<jbyte*>(x->binary.data()));if(e->ExceptionCheck()||!x->open())return false;ctx=std::move(x);return true;}
extern "C" JNIEXPORT jint JNICALL JNI(commandNative)(JNIEnv*,jclass,jint op,jint a,jint b){
 if(!ctx)return -1;auto& x=*ctx;
 if(op==5){ctx.reset();return 0;}
 if(x.fault)return -2;
 bool ok=false;
 if(op==1&&a>=0&&a<16){int p=map[a];float v=float(b)/scale[a];auto bound=flow07::Bounds[p];ok=v>=bound.lo&&v<=bound.hi&&(!bound.step||std::floor(v)==v)&&x.track.event({0,p,v});}
 else if((op==2||op==3)&&a>=1&&a<=127){bool down=op==2;ok=down?b>=1&&b<=127&&!x.track.gates[a]&&x.track.gates.count()<4&&x.track.event({144,a,float(b)}):!x.track.gates[a]||x.track.event({128,a,0});}
 else if(op==4){ok=true;for(int p=0;p<128;p++)if(x.track.gates[p])ok=x.track.event({128,p,0})&&ok;}
 if(!ok){x.fault=true;return -3;}return 0;
}
extern "C" JNIEXPORT jint JNICALL JNI(renderNative)(JNIEnv* e,jclass,jobject target){
 if(!ctx||ctx->fault||!target||e->GetDirectBufferCapacity(target)<1024)return -1;
 auto p=static_cast<float*>(e->GetDirectBufferAddress(target));if(!p)return -1;
 std::array<float,256> tmp{};if(!ctx->render(tmp.data())){ctx->fault=true;return -2;}std::copy(tmp.begin(),tmp.end(),p);return 0;
}
