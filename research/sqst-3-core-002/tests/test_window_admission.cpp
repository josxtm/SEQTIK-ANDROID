// SPDX-License-Identifier: GPL-3.0-only
#include "../src/window_admission.hpp"
#include <iostream>
#include <cstdlib>
using namespace core;
using namespace core2;
unsigned count=0;
#define C(x) do{if(!(x)){std::cerr<<"FAIL line "<<__LINE__<<"\n";return 1;}count++;}while(0)
int main(){
 std::vector<Note> notes;std::vector<Assignment> map;
 for(unsigned i=0;i<8;i++){notes.push_back({i+1,0,960,(uint16_t)i,(uint8_t)(60+i),90});map.push_back({(uint16_t)i,(uint8_t)(i/4),(uint8_t)(i%4)});}
 Plan p;C(p.build(notes,{},120,1)==OK);
 Admission a;C(a.prepare(p,map,1)==BAD);C(a.prepare(p,map,2)==OK);
 Cursor c;C(c.attach(p,0)==OK);Packet b;Batch batch;
 C(c.read(0,b)==OK&&b.count==8);C(a.route(b,batch)==OK&&batch.count==8);
 for(unsigned i=0;i<8;i++){C(batch.events[i].route.rack==i/4&&batch.events[i].route.part==i%4);}
 Packet wrong=b;wrong.generation=2;C(a.route(wrong,batch)==STALE&&batch.count==8);
 wrong=b;wrong.e[7].lane=127;C(a.route(wrong,batch)==BAD&&batch.count==8);
 auto badmap=map;badmap[7].part=0;C(a.prepare(p,badmap,2)==BAD);
 Plan over;std::vector<Note> dense;for(unsigned i=0;i<9;i++)dense.push_back({i+1,0,960,0,(uint8_t)(60+i),90});
 C(over.build(dense,{},120,2)==OK);C(a.prepare(over,{{0,0,0}},1)==OVERFLOW);
 C(a.route(b,batch)==OK); // failed preflight did not overwrite old mapping
 Plan invalid;C(invalid.build({{1,0,960,0,0,90}}, {},120,3)==OK);C(a.prepare(invalid,{{0,0,0}},1)==BAD);
 Plan unsupported;C(unsupported.build({{1,0,960,0,60,90}},{{0,0,8,1}},120,4)==OK);C(a.prepare(unsupported,{{0,0,0}},1)==BAD);
 Plan next;C(next.build(notes,{},120,5)==OK);C(a.prepare(next,map,2)==OK);C(a.route(b,batch)==STALE);
 C(c.adopt(next,0)==OK);C(c.read(0,b)==OK);C(a.route(b,batch)==OK&&batch.generation==5);
 std::cout<<"PASS "<<count<<" CORE-001 window/context admission assertions; no physical allocation or render\n";
}
