// SPDX-License-Identifier: GPL-3.0-only
#pragma once
#include <algorithm>
#include <array>
#include <atomic>
#include <cstdint>
#include <vector>
#include <limits>
#include <tuple>
namespace core {
constexpr uint32_t END=2048*3840, MAXNOTES=1000000,BLOCK=128,MAXEVENT=512,MAXGATE=4096,WIN=64*BLOCK;
enum Status {OK,BAD,OVERFLOW,STALE};
enum Kind:uint8_t {CONTROL,OFF,ON};
struct Note{uint32_t id,tick,len;uint16_t lane;uint8_t key,vel;};
struct Control{uint32_t tick;uint16_t lane;uint8_t param;int16_t value;};
struct Event{uint64_t frame;uint32_t id;uint16_t lane;uint8_t key,vel;Kind kind;int16_t value;};
struct GateSpan{uint64_t on,off;uint32_t id;uint16_t lane;uint8_t key;};
struct Span{uint64_t base;uint32_t begin,end;};
inline uint64_t frame(uint32_t tick,unsigned bpm){return ((uint64_t(tick)*60*44100/(uint64_t(bpm)*960)+64)/128)*128;}
struct Packet{uint64_t generation=0,frame=0;unsigned count=0;std::array<Event,MAXEVENT> e{};};
struct Plan{
 uint64_t generation=0,period=0;
 std::vector<Event> events;std::vector<Span> windows;std::vector<GateSpan> gates;
 Status build(const std::vector<Note>& notes,const std::vector<Control>& controls,unsigned bpm,uint64_t gen){
  if(!gen||gen<=generation||bpm<30||bpm>300||notes.empty()||notes.size()>MAXNOTES||controls.size()>MAXNOTES)return BAD;
  // Builder is a non-RT operation; previous plan remains intact on refusal.
  std::vector<Event> v;std::vector<GateSpan> g;v.reserve(2*notes.size()+controls.size());g.reserve(notes.size());
  uint32_t last=0;
  for(const auto& n:notes){if(!n.id||!n.len||n.tick>=END||n.len>END-n.tick||n.lane>=128||n.key>127||!n.vel||n.vel>127)return BAD;
   uint64_t on=frame(n.tick,bpm),off=frame(n.tick+n.len,bpm);if(off<=on)return BAD;
   last=std::max(last,n.tick+n.len);g.push_back({on,off,n.id,n.lane,n.key});
   v.push_back({on,n.id,n.lane,n.key,n.vel,ON,0});v.push_back({off,n.id,n.lane,n.key,0,OFF,0});
  }
  std::sort(g.begin(),g.end(),[](auto&a,auto&b){return a.id<b.id;});if(std::adjacent_find(g.begin(),g.end(),[](auto&a,auto&b){return a.id==b.id;})!=g.end())return BAD;
  auto endframe=frame(((last+3839)/3840)*3840,bpm);
  for(unsigned i=0;i<controls.size();i++){const auto& a=controls[i];if(a.tick>END||a.lane>=128||a.param>=35||frame(a.tick,bpm)>=endframe)return BAD;v.push_back({frame(a.tick,bpm),i+1,a.lane,a.param,0,CONTROL,a.value});}
  std::sort(v.begin(),v.end(),[](auto&a,auto&b){return std::tie(a.frame,a.kind,a.lane,a.id,a.key)<std::tie(b.frame,b.kind,b.lane,b.id,b.key);});
  uint64_t f=std::numeric_limits<uint64_t>::max();unsigned per=0;std::vector<Span> w;
  for(uint32_t i=0;i<v.size();i++){auto&e=v[i];if(e.frame!=f){f=e.frame;per=0;}if(++per>MAXEVENT)return OVERFLOW;
   uint64_t base=e.frame/WIN*WIN;if(w.empty()||w.back().base!=base)w.push_back({base,i,i+1});else w.back().end=i+1;}
  events.swap(v);windows.swap(w);gates.swap(g);generation=gen;period=endframe;return OK;
 }
 const GateSpan* find(uint32_t id)const{auto i=std::lower_bound(gates.begin(),gates.end(),id,[](const GateSpan& a,uint32_t b){return a.id<b;});return i!=gates.end()&&i->id==id?&*i:nullptr;}
};
struct Cursor{
 const Plan* p=nullptr;uint32_t pos=0;uint64_t next=0;
 Status seek(uint64_t f){if(!p||f%BLOCK||f>p->period)return BAD;const uint64_t base=f/WIN*WIN;
 auto w=std::lower_bound(p->windows.begin(),p->windows.end(),base,[](const Span&s,uint64_t b){return s.base<b;});
 if(w==p->windows.end())pos=uint32_t(p->events.size());
 else if(w->base!=base)pos=w->begin;
 else pos=uint32_t(std::lower_bound(p->events.begin()+w->begin,p->events.begin()+w->end,f,[](const Event&e,uint64_t t){return e.frame<t;})-p->events.begin());
 next=f;return OK;}
 Status attach(const Plan& plan,uint64_t f){if(!plan.generation||f%BLOCK||f>plan.period)return BAD;p=&plan;return seek(f);}
 Status adopt(const Plan& plan,uint64_t f){if(p&&plan.generation<=p->generation)return STALE;return attach(plan,f);}
 Status read(uint64_t f,Packet& dst){
  if(!p||f%BLOCK||f>p->period)return BAD;
  if(f!=next)return STALE;
  uint32_t stop=pos;while(stop<p->events.size()&&p->events[stop].frame==f)++stop;
  if(stop-pos>MAXEVENT)return OVERFLOW;
  dst.generation=p->generation;dst.frame=f;dst.count=stop-pos;
  for(uint32_t i=pos;i<stop;i++)dst.e[i-pos]=p->events[i];
  pos=stop;next=f+BLOCK;return OK;
 }
};
// Two preallocated producer/consumer slots; release/acquire publication.
// Single producer + single owner. Producer acquires only EMPTY, consumer only READY.
// Both must quiesce before destroying mailbox. No waiting on owner; EMPTY/STALE
// is a fault signal, never substitute silence or replay an old window.
struct WindowMailbox{
 struct Slot{std::atomic<unsigned> ready{0};uint64_t generation=0,base=0;std::array<Packet,WIN/BLOCK> block{};};
 std::array<Slot,2> slots{};
 uint64_t ownerGeneration=0,expected=0;
 Status fill(const Plan& p,uint64_t base){
  if(!p.generation||base%WIN||base>p.period)return BAD;
  auto& s=slots[(base/WIN)%2];if(s.ready.load(std::memory_order_acquire))return OVERFLOW;
  Cursor c;if(c.attach(p,base)!=OK)return BAD;
  for(unsigned i=0;i<WIN/BLOCK;i++){uint64_t f=base+i*BLOCK;
   if(f<=p.period){if(c.read(f,s.block[i])!=OK)return BAD;}
   else{s.block[i].generation=p.generation;s.block[i].frame=f;s.block[i].count=0;}
  }
  s.base=base;s.generation=p.generation;s.ready.store(1,std::memory_order_release);return OK;
 }
 Status consume(uint64_t generation,uint64_t f,Packet& dst){
  if(f%BLOCK||!generation)return BAD;
  if(ownerGeneration&&(ownerGeneration!=generation||expected!=f))return STALE;
  uint64_t base=f/WIN*WIN;
  auto& s=slots[(base/WIN)%2];if(!s.ready.load(std::memory_order_acquire))return OVERFLOW;
  if(s.base!=base||s.generation!=generation)return STALE;
  const Packet& p=s.block[(f-base)/BLOCK];dst.generation=p.generation;dst.frame=p.frame;dst.count=p.count;std::copy_n(p.e.begin(),p.count,dst.e.begin());
  ownerGeneration=generation;expected=f+BLOCK;
  if(f-base==WIN-BLOCK)s.ready.store(0,std::memory_order_release);
  return OK;
 }
 // Only after stopping/draining producer and owner; seek/loop/generation
 // use this gate, not asynchronous overwrite of a ready old packet.
 void reset_quiescent(){for(auto&s:slots)s.ready.store(0,std::memory_order_relaxed);ownerGeneration=expected=0;}
};
// Control-only ledger does not call DSP. Batch applied atomically into preallocated
// scratch and committed only on complete validation. No generation reuse.
struct GateLedger{
 struct Gate{uint32_t id=0;uint16_t lane=0;uint8_t pitch=0;};
 std::array<Gate,MAXGATE> held{},scratch{};unsigned count=0;uint64_t generation=0;
 Status reset(uint64_t gen){if(!gen||gen<=generation)return STALE;generation=gen;count=0;return OK;}
 int refs(unsigned lane,unsigned pitch)const{int n=0;for(unsigned i=0;i<count;i++)n+=held[i].lane==lane&&held[i].pitch==pitch;return n;}
 Status apply(const Packet& p){
  if(p.generation!=generation)return STALE;
  if(p.count>MAXEVENT)return OVERFLOW;
  std::copy_n(held.begin(),count,scratch.begin());unsigned n=count;
  for(unsigned i=0;i<p.count;i++){auto&e=p.e[i];if(e.kind==CONTROL)continue;if(!e.id||e.lane>=128||e.key>127)return BAD;
   unsigned k=0;while(k<n&&scratch[k].id!=e.id)++k;
   if(e.kind==OFF){if(k==n||scratch[k].lane!=e.lane||scratch[k].pitch!=e.key)return BAD;scratch[k]=scratch[--n];}
   else if(e.kind==ON){if(k!=n||!e.vel||e.vel>127)return BAD;if(n==MAXGATE)return OVERFLOW;scratch[n++]={e.id,e.lane,e.key};}else return BAD;
  }
  std::copy_n(scratch.begin(),n,held.begin());count=n;return OK;
 }
 // Revision keeps only unchanged, already sounding, still-valid score gates.
 // Producer owns immutable next plan until owner acknowledges. No past ON replay.
 // Released IDs are emitted atomically; actual physical offs via NoteOwnership.
 Status reconcile(const Plan& next,uint64_t boundary,std::array<Gate,MAXGATE>& released,unsigned& nr){
  if(next.generation<=generation||boundary%BLOCK||boundary>next.period)return STALE;
  unsigned keep=0;nr=0;
  for(unsigned i=0;i<count;i++){const auto h=held[i];const auto* g=next.find(h.id);
   if(g&&g->lane==h.lane&&g->key==h.pitch&&g->on<boundary&&g->off>boundary)scratch[keep++]=h;
   else released[nr++]=h;
  }
  std::copy_n(scratch.begin(),keep,held.begin());count=keep;generation=next.generation;return OK;
 }

};
}
