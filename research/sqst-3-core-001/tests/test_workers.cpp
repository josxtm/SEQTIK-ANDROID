// SPDX-License-Identifier: GPL-3.0-only
// Evaluation only: persistent workers with actual F06 BASS control contexts.
// No music, render, product JNI, or physical timing claims.
extern "C" {
#include "bench.h"
}
#include <atomic>
#include <chrono>
#include <thread>
#include <cstdlib>
#include <iostream>
using namespace std::chrono_literals;
struct Job {uint64_t id;unsigned note,velocity;int op;};
struct Worker{
 std::atomic<unsigned> slot{0}; // 0 empty, 1 queued, 2 complete
 std::atomic<bool> stop{false},ready{false};
 Job job{};int result=-99; std::thread thread;
 Worker():thread([this]{
  const lab_controls* api=bass_controls();void* mem=std::calloc(1,api->bytes);
  if(!mem||api->init(mem,api->bytes,0)!=0){std::free(mem);stop=true;return;}ready.store(true,std::memory_order_release);
  while(!stop.load(std::memory_order_acquire)){
   if(slot.load(std::memory_order_acquire)==1){
    result=job.op==NOTE_ON?api->note_on(mem,job.note,job.velocity):job.op==NOTE_OFF?api->note_off(mem,job.note):job.op==RELEASE?api->release(mem):BAD;
    slot.store(2,std::memory_order_release);
   }else std::this_thread::sleep_for(50us);
  }
  api->release(mem);api->close(mem);std::free(mem);
 }){}
 bool submit(Job j){if(!ready.load(std::memory_order_acquire)||slot.load(std::memory_order_acquire)!=0)return false;job=j;slot.store(1,std::memory_order_release);return true;}
 bool poll(uint64_t id,int&out){if(slot.load(std::memory_order_acquire)!=2||job.id!=id)return false;out=result;slot.store(0,std::memory_order_release);return true;}
 ~Worker(){stop.store(true,std::memory_order_release);thread.join();}
};
static unsigned checks=0;
#define C(x) do{if(!(x)){std::cerr<<"FAIL line "<<__LINE__<<"\n";std::exit(1);}checks++;}while(0)
int main(){
 Worker a,b;auto until=std::chrono::steady_clock::now()+2s;
 while((!a.ready||!b.ready)&&std::chrono::steady_clock::now()<until)std::this_thread::sleep_for(1ms);
 C(a.ready&&b.ready);
 auto result=[&](Worker&w,uint64_t id,int expected){int x=-999;auto end=std::chrono::steady_clock::now()+2s;while(!w.poll(id,x)&&std::chrono::steady_clock::now()<end)std::this_thread::sleep_for(100us);C(w.slot==0&&x==expected);};
 C(a.submit({1,60,90,NOTE_ON}));C(b.submit({2,67,90,NOTE_ON}));C(!a.submit({3,62,90,NOTE_ON}));
 int bad;C(!a.poll(999,bad));result(a,1,OK);result(b,2,OK);
 C(a.submit({4,67,0,NOTE_OFF}));result(a,4,BAD);
 C(b.submit({5,67,0,NOTE_OFF}));result(b,5,OK);
 C(a.submit({6,60,0,NOTE_OFF}));result(a,6,OK);
 C(a.submit({7,62,90,NOTE_ON}));result(a,7,OK);
 C(a.submit({8,0,0,RELEASE}));result(a,8,OK);
 C(a.submit({9,62,0,NOTE_OFF}));result(a,9,BAD);
 std::cout<<"PASS "<<checks<<" persistent-worker controls; nonblocking caller API; host control only\n";
}
