// SPDX-License-Identifier: GPL-3.0-only
#pragma once
#include "window.hpp" // CORE-001 exact, no modification
#include <array>
namespace core2 {
constexpr unsigned MAX_RACKS=16, PARTS=4, GATES=8;
struct Route {uint8_t rack=255,part=255;};
struct Assignment {uint16_t lane;uint8_t rack,part;};
struct Routed {core::Event event;Route route;};
struct Batch {uint64_t generation=0,frame=0;unsigned count=0;std::array<Routed,core::MAXEVENT> events{};};
class Admission {
 std::array<Route,128> routes{};
 unsigned racks=0;uint64_t generation=0,period=0;
 public:
 // Non-real-time, entire plan is preflighted before publication. This is
 // logical gate admission only, not measured voices (stock may steal voices,
 // one-shot or unison). No engine parameter range is invented.
 core::Status prepare(const core::Plan& p,const std::vector<Assignment>& a,unsigned target){
  if(!p.generation||p.generation<=generation||!target||target>MAX_RACKS||a.empty()||a.size()>target*PARTS)return core::BAD;
  std::array<Route,128> next{};std::array<bool,MAX_RACKS*PARTS> slots{};
  for(auto x:a){
   if(x.lane>=128||x.rack>=target||x.part>=PARTS||next[x.lane].rack!=255||slots[x.rack*PARTS+x.part])return core::BAD;
   next[x.lane]={x.rack,x.part};slots[x.rack*PARTS+x.part]=true;
  }
  std::array<uint32_t,MAX_RACKS*PARTS*128> held{};
  std::array<unsigned,MAX_RACKS> count{};
  for(const auto&e:p.events){
   if(e.lane>=128||next[e.lane].rack==255||e.frame>p.period)return core::BAD;
   auto r=next[e.lane];if(e.kind==core::CONTROL){
    if(e.key>=8)return core::BAD; // only existing CORE-002 E0..E7 setter; provider validates value
    continue;
   }
   if(e.key<1||e.key>127||!e.id)return core::BAD;
   auto& g=held[(r.rack*PARTS+r.part)*128+e.key];
   if(e.kind==core::ON){if(g||count[r.rack]>=GATES)return core::OVERFLOW;g=e.id;++count[r.rack];}
   else if(e.kind==core::OFF){if(g!=e.id||!count[r.rack])return core::BAD;g=0;--count[r.rack];}
   else return core::BAD;
  }
  for(unsigned n:count)if(n)return core::BAD;
  routes=next;racks=target;generation=p.generation;period=p.period;return core::OK;
 }
 // Owner side: groups remain ordered, stage everything into fixed output
 // only after validation. If actual backend rejects during dispatch, existing
 // NoteOwnership/panic must stop transaction; do not silently drop events.
 core::Status route(const core::Packet& p,Batch& b)const{
  if(p.generation!=generation||!generation)return core::STALE;
  if(p.frame%core::BLOCK||p.frame>period||p.count>core::MAXEVENT)return core::BAD;
  for(unsigned i=0;i<p.count;i++){
   const auto&e=p.e[i];if(e.frame!=p.frame||e.lane>=128||routes[e.lane].rack>=racks||routes[e.lane].part>=PARTS)return core::BAD;
   if(e.kind==core::CONTROL?(e.key>=8):(e.key<1||e.key>127||!e.id))return core::BAD;
  }
  b.generation=p.generation;b.frame=p.frame;b.count=p.count;
  for(unsigned i=0;i<p.count;i++)b.events[i]={p.e[i],routes[p.e[i].lane]};
  return core::OK;
 }
};
}
