#include "context.hpp"
#include <jni.h>
extern "C" void* flow_open(const uint8_t*,size_t){return nullptr;}
extern "C" int flow_event(void*,int,int,float){return -1;}
extern "C" int flow_defaults(const uint8_t*,size_t,float*){return -1;}
extern "C" int flow_render(void*,float*,size_t){return -1;}
extern "C" void flow_close(void*){}
namespace {thread_local pilot::Bank bank;}
#define JNI(name) Java_org_mwave_seqtik_soundlab_FmxPilot_##name
extern "C" JNIEXPORT jlong JNICALL JNI(openNative)(JNIEnv* e,jclass,jint key,jbyteArray a){
 if(!a||e->GetArrayLength(a)!=(key==6?64276:key==7?55288:-1))return 0;
 lab::Bytes data(e->GetArrayLength(a));e->GetByteArrayRegion(a,0,data.size(),reinterpret_cast<jbyte*>(data.data()));if(e->ExceptionCheck())return 0;return bank.open(key,std::move(data));}
extern "C" JNIEXPORT jint JNICALL JNI(commandNative)(JNIEnv*,jclass,jlong h,jint op,jint a,jint b){
 if(op==5)return bank.close(h);auto p=bank.get(h);return p?p->command(op,a,b):-1;}
extern "C" JNIEXPORT jint JNICALL JNI(renderNative)(JNIEnv* e,jclass,jlong h,jobject target){
 auto c=bank.get(h);if(!c||!target||e->GetDirectBufferCapacity(target)<1024)return -1;
 auto p=static_cast<float*>(e->GetDirectBufferAddress(target));if(!p)return -1;
 std::array<float,256> tmp{};if(!c->render(tmp.data())){c->fault=true;return -2;}std::copy(tmp.begin(),tmp.end(),p);return 0;}
extern "C" JNIEXPORT jlong JNICALL JNI(metricNative)(JNIEnv*,jclass,jlong h,jint k){auto p=bank.get(h);if(!p)return -1;switch(k){case 0:return p->fullscale;case 1:return p->nativeFrames;case 2:return p->prerollFrames;case 3:return (jlong)(p->rawPeak*1000000);default:return -1;}}
