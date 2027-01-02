// SPDX-License-Identifier: GPL-3.0-only
#pragma once
#include <array>
#include <algorithm>
#include <cstdint>
namespace core {
struct Metrics {
 static constexpr unsigned N=4096;
 std::array<uint64_t,N> ns{};
 uint64_t seen=0,misses=0,maxNs=0,missedFrames=0,queueLow=0,queueHigh=0;
 bool overflow=false;
 // Single writer; consumer snapshots only after STOP or via a separately
 // published immutable copy on the telemetry thread. No allocation/locks.
 void record(uint64_t durationNs,unsigned depth,unsigned missingFrames){
  if(seen==UINT64_MAX||UINT64_MAX-missedFrames<missingFrames){overflow=true;return;}
  if(!seen)queueLow=queueHigh=depth;
  queueLow=std::min<uint64_t>(queueLow,depth);queueHigh=std::max<uint64_t>(queueHigh,depth);
  ns[seen%N]=durationNs;++seen;maxNs=std::max(maxNs,durationNs);missedFrames+=missingFrames;
  // exact threshold: duration > 128*1e9/44100; integer ns
  if(durationNs>128000000000ULL/44100)++misses;
 }
 struct Summary {uint64_t total,retained,misses,p50,p95,p99,max,missing,low,high;bool valid,overflow;};
 Summary snapshot()const{
  unsigned n=unsigned(std::min<uint64_t>(seen,N));if(!n)return {0,0,0,0,0,0,0,0,0,0,false,overflow};
  auto a=ns;std::sort(a.begin(),a.begin()+n);
  auto pct=[&](unsigned p){return a[(p*n+99)/100-1];};
  return {seen,n,misses,pct(50),pct(95),pct(99),maxNs,missedFrames,queueLow,queueHigh,true,overflow};
 }
};
}
