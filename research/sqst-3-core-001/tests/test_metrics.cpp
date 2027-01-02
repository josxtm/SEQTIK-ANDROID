// SPDX-License-Identifier: GPL-3.0-only
#include "../src/metrics.hpp"
#include <iostream>
#include <cstdlib>
using namespace core;
int main(){unsigned checks=0;
#define C(x) do{if(!(x)){std::cerr<<"FAIL line "<<__LINE__<<"\n";return 1;}checks++;}while(0)
 Metrics m;C(!m.snapshot().valid);
 for(unsigned i=1;i<=100;i++)m.record(i*100000, (i%4), i==100?128:0);
 auto s=m.snapshot();C(s.valid);C(s.p50==5000000);C(s.p95==9500000);C(s.p99==9900000);C(s.max==10000000);C(s.misses==71);C(s.missing==128);C(s.low==0&&s.high==3);
 for(unsigned i=0;i<4096;i++)m.record(2902494,2,0);
 s=m.snapshot();C(s.retained==4096);C(s.misses==71&&s.total==4196);C(s.p99==2902494&&s.max==10000000);
 m.record(2902495,1,1);s=m.snapshot();C(s.misses==72&&s.missing==129);std::cout<<"PASS "<<checks<<" metrics controls; synthetic timestamps, no device measurement\n";
}
