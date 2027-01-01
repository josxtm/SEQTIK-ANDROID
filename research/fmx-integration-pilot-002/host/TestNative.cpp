#include "context.hpp"
#include <iostream>
#include <fstream>
#include <numeric>
#include <cstdlib>
#include "presets-test.hpp"
extern "C" void* flow_open(const uint8_t*,size_t){return nullptr;}
extern "C" int flow_event(void*,int,int,float){return -1;}
extern "C" int flow_defaults(const uint8_t*,size_t,float*){return -1;}
extern "C" int flow_render(void*,float*,size_t){return -1;}
extern "C" void flow_close(void*){}
int tests=0;
void ok(bool x,const char* m){if(!x){std::cerr<<"FAIL "<<m<<"\n";exit(2);}std::cout<<"PASS "<<++tests<<" "<<m<<"\n";}
lab::Bytes load(const char* p){std::ifstream f(p,std::ios::binary);return {std::istreambuf_iterator<char>(f),{}};}
double energy(const float* p,size_t n){double s=0;for(size_t i=0;i<n;i++){if(!std::isfinite(p[i]))exit(3);s+=p[i]*p[i];}return s;}
int main(int argc,char** argv){
 if(argc!=3)return 1;auto sy=load(argv[1]),dr=load(argv[2]);pilot::Bank b;
 auto a=b.open(6,sy),d=b.open(7,dr);ok(a>0&&d>0&&a!=d,"two independent handles");
 ok(b.open(6,sy)==0&&b.open(7,dr)==0,"one context per engine");
 ok(b.open(6,dr)==0,"cross-size reject");
 auto s=b.get(a),t=b.get(d);ok(t->track.count==35&&s->track.count==30,"ABI parameter counts");
 ok(t->track.memory&&wasm_memory_get_max_page_count(t->track.memory)==17&&wasm_memory_get_cur_page_count(t->track.memory)==17&&!wasm_memory_enlarge(t->track.memory,1),"DRUM cap exact 17");
 ok(t->command(1,0,-180)==0&&t->command(6,0,0)==0&&t->prerollFrames==1024,"explicit -18dB preroll before on");
 std::array<float,256> x{},y{};ok(s->render(x.data())&&t->render(y.data())&&energy(x.data(),256)==0&&energy(y.data(),256)==0,"both idle silence");
 ok(s->command(2,60,100)==0,"SYNTH note");
 ok(t->render(y.data())&&energy(y.data(),256)==0,"SYNTH cannot trigger DRUM");
 ok(s->render(x.data())&&energy(x.data(),256)>0,"SYNTH rendered with other context open");
 for(int k:drumabi::notes){ok(t->command(2,k,100)==0&&t->command(3,k,0)==0,"one-shot down/up same DAW block");ok(t->render(y.data())&&energy(y.data(),256)>0,"one-shot not lost");}
 for(int i=0;i<35;i++){auto p=drumabi::bounds[i];ok(t->command(1,i,int(p.def*p.scale))==0,"all 35 parameters");}
 ok(t->command(1,0,-180)==0&&t->command(4,0,0)==0,"reset and preroll");
 uint64_t before=t->fullscale;
 for(int k=0;k<8;k++){for(int p:drumabi::notes)ok(t->command(2,p,127)==0&&t->command(3,p,0)==0,"8 distinct routes");ok(t->render(y.data()),"rapid all routes boundary");}
 ok(t->fullscale==before,"no full-scale in -18dB rapid stress");
 ok(b.close(a)==0&&b.get(a)==nullptr&&t->render(y.data()),"close SYNTH does not close DRUM");
 auto anew=b.open(6,sy);ok(anew>a&&b.get(a)==nullptr,"no stale handle reuse");
 ok(b.close(d)==0&&b.get(d)==nullptr&&b.get(anew)!=nullptr,"close DRUM preserves SYNTH");
 ok(b.close(anew)==0,"close last");
 auto handle=b.open(7,dr);t=b.get(handle);ok(handle>0&&t->command(1,0,-180)==0&&t->command(6,0,0)==0,"restart independent");
 // Fixed 256 process vs variable 139/140 path: compare direct native output
 // by calculating aggregate difference in memory, no audio output/file.
 pilot::Context ref(7),variable(7);ref.binary=dr;variable.binary=dr;ok(ref.open()&&variable.open(),"comparison contexts");
 for(auto q:{&ref,&variable}){ok(q->command(1,0,-180)==0&&q->prepare()&&q->command(2,36,100)==0&&q->command(2,46,90)==0,"parameter preroll and identical stimulus");}
 std::vector<float> z1,z2;int remaining=4096;while(remaining){int n=std::min(remaining,256);ok(ref.process(n),"fixed block");z1.insert(z1.end(),ref.block.begin(),ref.block.begin()+n*2);remaining-=n;}
 remaining=4096;int chunk=139;while(remaining){int n=std::min(remaining,chunk);ok(variable.process(n),"fractional block");z2.insert(z2.end(),variable.block.begin(),variable.block.begin()+n*2);remaining-=n;chunk=chunk==139?140:139;}
 double max=0,err=0,sum=0;for(size_t i=0;i<z1.size();i++){double q=z1[i]-z2[i];max=std::max(max,std::abs(q));err+=q*q;sum+=z1[i]*z1[i];}
 std::cout<<"chunk max_abs="<<max<<" rms="<<sqrt(err/sum)<<" values="<<z1.size()<<"\n";ok(max<=1e-5&&sqrt(err/sum)<=1e-5,"variable process vs original 256 numeric");
 for(int kit=0;kit<5;kit++)for(int db:{-120,-180}){
  uint64_t id=b.open(6,sy);ok(id>0,"SYNTH context available during kit stress");auto partner=b.get(id);
  for(int j=0;j<35;j++)ok(t->command(1,j,j==0?db:kits[kit][j])==0,"kit value admitted");
  ok(t->command(4,0,0)==0,"kit restart pre-roll");auto initial=t->fullscale;
  ok(partner->command(2,60,90)==0,"SYNTH concurrent trigger");
  for(int z=0;z<80;z++){
   if(z==0||z==8||z==16||z==24){for(int k:drumabi::notes)if(t->command(2,k,127)||t->command(3,k,0))exit(4);}
   if(!t->render(y.data())||!partner->render(x.data()))exit(5);
   if(z==32){if(partner->command(3,60,0))exit(6);}
  }
  std::cout<<"profile kit="<<kit<<" db="<<db<<" fullscale="<<t->fullscale-initial<<"\n";
  ok(t->fullscale==initial,"kit stress no fullscale");ok(b.close(id)==0,"independent partner closed");
 }
 ok(t->command(2,36,100)==0&&t->command(2,36,100)!=0,"same-pitch same-block collision explicit failure");
 ok(t->command(4,0,0)==0,"panic reset after failure");ok(b.close(handle)==0,"fault context closes");
 std::cout<<"TOTAL "<<tests<<"\n";
}
