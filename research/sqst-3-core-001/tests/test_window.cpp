// SPDX-License-Identifier: GPL-3.0-only
#include "../src/window.hpp"
#include <iostream>
#include <chrono>
#include <random>
#include <cstdlib>
#include <memory>
#include <thread>
#include <sys/resource.h>
using namespace core;
static unsigned long long checks=0;
#define C(x) do{if(!(x)){std::cerr<<"FAIL line "<<__LINE__<<" "<<#x<<"\n";std::exit(1);}++checks;}while(0)
static Note n(uint32_t id,uint32_t tick,uint32_t len,uint16_t lane,uint8_t key=60){return {id,tick,len,lane,key,90};}
int main(){
 C(frame(960,120)==22016);C(frame(0,120)==0);C(frame(END,30)>0);
 Plan p;std::vector<Note> notes{n(1,0,960,0),n(2,960,960,0),n(3,1920,1920,1)};
 std::vector<Control> ctrl{{960,0,2,100}};
 C(p.build(notes,ctrl,120,1)==OK);C(p.events.size()==7);C(p.period==frame(3840,120));
 Cursor c;C(c.attach(p,0)==OK);Packet b;C(c.read(0,b)==OK&&b.count==1&&b.e[0].kind==ON);
 C(c.seek(frame(960,120))==OK);C(c.read(frame(960,120),b)==OK&&b.count==3&&b.e[0].kind==CONTROL&&b.e[1].kind==OFF&&b.e[2].kind==ON);
 C(c.read(frame(960,120),b)==STALE);C(c.seek(p.period)==OK);C(c.read(p.period,b)==OK&&b.count==1&&b.e[0].kind==OFF);
 C(c.seek(0)==OK);C(c.read(0,b)==OK&&b.e[0].id==1);
 // Changes to a score are prepared outside owner, then adopted by new generation.
 Plan q;C(q.build({n(1,0,1920,0),n(4,1920,960,0)}, {},120,2)==OK);
 C(c.adopt(q,frame(960,120))==OK);C(c.read(frame(960,120),b)==OK&&b.count==0&&b.generation==2);
 C(c.adopt(p,0)==STALE);C(c.seek(127)==BAD);
 // Old generation packet rejected, ownership uses stable ids, not physical pitch alone.
 GateLedger g;Packet a{};a.generation=1;a.count=2;a.e[0]={0,10,0,60,90,ON,0};a.e[1]={0,11,0,60,90,ON,0};C(g.reset(1)==OK);C(g.apply(a)==OK);C(g.count==2&&g.refs(0,60)==2);
 a.count=1;a.e[0]={128,10,0,60,0,OFF,0};C(g.apply(a)==OK&&g.count==1&&g.refs(0,60)==1);
 C(g.apply(a)==BAD&&g.count==1);C(g.reset(2)==OK&&g.count==0);C(g.apply(a)==STALE);
 Packet invalid{};invalid.generation=2;invalid.count=2;invalid.e[0]={0,100,0,60,90,ON,0};invalid.e[1]={0,100,0,61,90,ON,0};
 C(g.apply(invalid)==BAD&&g.count==0);
 for(unsigned chunk=0;chunk<8;chunk++){Packet full{};full.generation=2;full.count=512;
  for(unsigned i=0;i<512;i++)full.e[i]={0,1000+chunk*512+i,0,60,90,ON,0};
  C(g.apply(full)==OK);}
 C(g.count==4096);invalid.count=1;invalid.e[0].id=99999;C(g.apply(invalid)==OVERFLOW&&g.count==4096);
 C(g.reset(3)==OK&&g.count==0);

 // A preserved gate can receive its updated end from the new generation.
 GateLedger r;Packet pa{};pa.generation=1;pa.count=2;pa.e[0]={0,1,0,60,90,ON,0};pa.e[1]={0,99,1,60,90,ON,0};
 C(r.reset(1)==OK&&r.apply(pa)==OK);
 std::array<GateLedger::Gate,MAXGATE> released{};unsigned nr=0;
 C(r.reconcile(q,frame(960,120),released,nr)==OK&&nr==1&&released[0].id==99&&r.count==1&&r.refs(0,60)==1);
 C(r.apply(pa)==STALE);
 auto mb=std::make_unique<WindowMailbox>();
 C(mb->consume(1,0,b)==OVERFLOW);C(mb->fill(p,0)==OK);C(mb->fill(p,0)==OVERFLOW);C(mb->consume(2,0,b)==STALE);
 C(mb->consume(1,0,b)==OK&&b.count==1&&b.e[0].id==1);C(mb->consume(1,0,b)==STALE);
 for(uint32_t f=128;f<WIN;f+=128)C(mb->consume(1,f,b)==OK);
 C(mb->consume(1,0,b)==STALE);C(mb->fill(p,WIN)==OK);mb->reset_quiescent();C(mb->consume(1,WIN,b)==OVERFLOW);
 // Cross-thread SPSC; immutable plan and no owner-side allocation.
 std::atomic<bool> doneProducer{false};std::atomic<int> producerError{0};
 std::thread producer([&]{for(uint64_t f=0;f<=p.period;f+=WIN){while(true){auto st=mb->fill(p,f);if(st==OK)break;if(st!=OVERFLOW){producerError=1;return;}std::this_thread::yield();}}doneProducer=true;});
 unsigned seen=0;for(uint64_t f=0;f<=p.period;f+=BLOCK){for(;;){auto st=mb->consume(1,f,b);if(st==OK)break;if(st!=OVERFLOW){std::cerr<<"unexpected mailbox status\n";std::abort();}std::this_thread::yield();}seen+=b.count;}
 producer.join();C(doneProducer&&producerError==0&&seen==p.events.size());

 // Overflow all-or-nothing, last valid plan not replaced.
 std::vector<Note> same;for(unsigned i=0;i<513;i++)same.push_back(n(i+1,0,960,i%128));
 C(p.build(same,{},120,3)==OVERFLOW&&p.generation==1&&p.events.size()==7);same.pop_back();Plan edge;C(edge.build(same,{},120,1)==OK);
 C(p.build({n(1,0,1,0)}, {},300,3)==BAD);C(p.build({n(1,END,1,0)}, {},120,3)==BAD);C(p.build({n(1,0,960,128)}, {},120,3)==BAD);
 C(p.build({n(1,0,960,0),n(1,960,960,1)}, {},120,3)==BAD);
 // full 1 million pitches, 2048 bars; no clipping or sound generation.
 std::vector<Note> million;million.reserve(1000000);for(uint32_t i=0;i<1000000;i++)million.push_back(n(i+1,7*i,7,i%128,1+i%127));
 million.back().tick=END-8;million.back().len=8;
 auto start=std::chrono::steady_clock::now();Plan large;C(large.build(million,{},120,3)==OK);C(large.events.size()==2000000&&large.period==frame(END,120));
 auto planned=std::chrono::steady_clock::now();Cursor scan;C(scan.attach(large,0)==OK);
 size_t count=0;uint64_t prev=0;unsigned max=0;for(uint64_t f=0;f<=large.period;f+=128){C(scan.read(f,b)==OK);max=std::max(max,b.count);for(unsigned j=0;j<b.count;j++){C(b.e[j].frame>=prev);prev=b.e[j].frame;++count;}}
 C(count==2000000);C(scan.seek(large.events[123456].frame)==OK);C(scan.read(large.events[123456].frame,b)==OK&&b.count>0);
 auto done=std::chrono::steady_clock::now();rusage ru{};getrusage(RUSAGE_SELF,&ru);
 std::cout<<"million pitches="<<million.size()<<" edges="<<count<<" event_bytes="<<sizeof(Event)<<" packet_bytes="<<sizeof(Packet)<<" sparse_windows="<<large.windows.size()<<" max_block_events="<<max<<" capacity_event_bytes="<<large.events.capacity()*sizeof(Event)<<" gate_index_bytes="<<large.gates.capacity()*sizeof(GateSpan)<<" mailbox_bytes="<<sizeof(WindowMailbox)<<" peak_RSS_KiB="<<ru.ru_maxrss<<" plan_ms="<<std::chrono::duration_cast<std::chrono::milliseconds>(planned-start).count()<<" scan_ms="<<std::chrono::duration_cast<std::chrono::milliseconds>(done-planned).count()<<"\n";
 std::cout<<"PASS "<<checks<<" assertions; deterministic control-only, not DSP or Android performance\n";
}
