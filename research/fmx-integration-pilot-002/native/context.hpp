#pragma once
#include "rack.hpp"
#include "abi1-bounds.hpp"
#include "drum-bounds.hpp"
#include <memory>
#include <thread>
#include <atomic>
namespace pilot {
constexpr int synthMap[16]={0,1,2,3,4,5,6,7,8,9,10,11,12,13,16,27};
constexpr int synthScale[16]={10,1,10,1,1,10,10,10,10,2,10,100,1,1,1,10};
struct Context {
 lab::Bytes binary;wasm_module_t module=nullptr;lab::Track track;lab::Block block{};
 int key;int cursor=256,valid=256,phase=0;float prev[2]{},next[2]{};bool primed=false,ready=false,fault=false;
 uint64_t fullscale=0,nativeFrames=0,prerollFrames=0;float rawPeak=0;std::bitset<128> attacked;
 explicit Context(int k):key(k){}
 bool drum()const{return key==7;}
 ~Context(){track.close();if(module)wasm_runtime_unload(module);}
 bool open(){
  char error[256]{};if(!lab::initRuntime())return false;
  module=wasm_runtime_load(binary.data(),binary.size(),error,sizeof(error));
  if(!module||!track.init(module,error,drum()?35:30))return false;
  if(drum())for(int i=0;i<35;i++)track.params[i]=drumabi::bounds[i].def;
  else for(int i=0;i<30;i++)track.params[i]=flow07::Bounds[i].initial;
  ready=!drum();return true;
 }
 bool resetGuest(){
  auto f=wasm_runtime_lookup_function(track.inst,"reset");uint32_t a[1]{};
  if(!f||!wasm_runtime_call_wasm(track.env,f,0,a))return false;
  track.gates.reset();attacked.reset();primed=false;cursor=valid=256;phase=0;prev[0]=prev[1]=next[0]=next[1]=0;
  ready=!drum();return true;
 }
 bool process(int n,bool pre=false){
  if(!track.render(block,n))return false;
  for(int j=0;j<2*n;j++){float v=block[j];if(!std::isfinite(v)||std::abs(v)>8)return false;if(!pre){rawPeak=std::max(rawPeak,std::abs(v));if(std::abs(v)>=1.f)fullscale++;}}
  if(pre)prerollFrames+=n;else nativeFrames+=n;
  cursor=0;valid=n;return true;
 }
 bool prepare(){if(!drum())return true;if(ready)return true;for(int i=0;i<4;i++)if(!process(256,true))return false;cursor=valid=256;phase=0;primed=false;ready=true;return true;}
 bool advance(float* target){if(cursor==valid){if(drum()||!process(256))return false;}target[0]=block[2*cursor];target[1]=block[2*cursor+1];cursor++;return true;}
 bool render(float* out){
  if(!ready||fault)return false;
  if(drum()){
   // Generate only the native frames consumed this DAW block. This permits
   // attacks at each 128-frame DAW boundary, including one-shot ON/OFF in
   // one block, without collapsing different blocks into a 256-frame queue.
   int n=(phase+128*160)/147+(!primed?2:0);
   if(cursor!=valid||!process(n))return false;
  }
  if(!primed){if(!advance(prev)||!advance(next))return false;primed=true;}
  for(int i=0;i<128;i++){for(int ch=0;ch<2;ch++)out[2*i+ch]=prev[ch]+(next[ch]-prev[ch])*(phase/147.f);
   phase+=160;while(phase>=147){phase-=147;prev[0]=next[0];prev[1]=next[1];if(!advance(next))return false;}}
  if(drum()&&cursor!=valid)return false;attacked.reset();return true;
 }
 bool noteAllowed(int p)const{return p>=1&&p<=127&&(!drum()||std::find(std::begin(drumabi::notes),std::end(drumabi::notes),p)!=std::end(drumabi::notes));}
 int command(int op,int a,int b){
  if(fault&&op!=4)return -2;
  bool ok=false;
  if(op==1&&a>=0&&a<(drum()?35:16)){
   if(drum()){auto bd=drumabi::bounds[a];float v=float(b)/bd.scale;ok=v>=bd.lo&&v<=bd.hi&&track.event({0,a,v});}
   else{int p=synthMap[a];float v=float(b)/synthScale[a];auto bd=flow07::Bounds[p];ok=v>=bd.lo&&v<=bd.hi&&(!bd.step||std::floor(v)==v)&&track.event({0,p,v});}
  }else if(op==6)ok=prepare();
  else if((op==2||op==3)&&noteAllowed(a)&&ready){
   if(op==2){
    if(drum()){ok=b>=1&&b<=127&&!attacked[a]&&track.event({144,a,float(b)});if(ok)attacked.set(a);}
    else ok=b>=1&&b<=127&&!track.gates[a]&&track.gates.count()<4&&track.event({144,a,float(b)});
   }else ok=!track.gates[a]||track.event({128,a,0});
  }else if(op==4){
   if(drum())ok=resetGuest()&&prepare();else{ok=true;for(int p=0;p<128;p++)if(track.gates[p])ok=track.event({128,p,0})&&ok;}
  }
  if(!ok){fault=true;return -3;}return 0;
 }
};
// Exactly one context of each model in an owner thread. Monotonic handles,
// no stale pointer dereference, no shared DSP state, thread env held until
// final close. AOT bytes pin-verified by Java before entry.
struct Bank {
 std::array<std::unique_ptr<Context>,2> slots;std::array<int64_t,2> ids{};inline static std::atomic<int64_t> serial{0};bool ownsEnv=false;
 ~Bank(){closeAll();}
 void closeAll(){for(auto& x:slots)x.reset();ids.fill(0);if(ownsEnv){wasm_runtime_destroy_thread_env();ownsEnv=false;}}
 int64_t open(int key,lab::Bytes b){
  if(key!=6&&key!=7)return 0;int i=key-6;
#ifdef PILOT_HOST_TEST
  size_t size=key==6?74264u:68368u;
#else
  size_t size=key==6?64276u:55288u;
#endif
  if(slots[i]||b.size()!=size||serial==INT64_MAX)return 0;
  if(!lab::initRuntime())return 0;
  if(!wasm_runtime_thread_env_inited()){ownsEnv=wasm_runtime_init_thread_env();if(!ownsEnv)return 0;}
  auto x=std::make_unique<Context>(key);x->binary=std::move(b);if(!x->open()){x.reset();if(!slots[0]&&!slots[1]&&ownsEnv){wasm_runtime_destroy_thread_env();ownsEnv=false;}return 0;}
  slots[i]=std::move(x);return ids[i]=++serial;
 }
 Context* get(int64_t id){for(int i=0;i<2;i++)if(id>0&&ids[i]==id)return slots[i].get();return nullptr;}
 int close(int64_t id){for(int i=0;i<2;i++)if(ids[i]==id&&id>0){slots[i].reset();ids[i]=0;if(!slots[0]&&!slots[1]&&ownsEnv){wasm_runtime_destroy_thread_env();ownsEnv=false;}return 0;}return -1;}
};
}
