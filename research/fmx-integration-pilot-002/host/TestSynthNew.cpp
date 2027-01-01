#include "context.hpp"
#include <iostream>
#include <fstream>
extern "C" void* flow_open(const uint8_t*,size_t){return nullptr;}
extern "C" int flow_event(void*,int,int,float){return -1;}
extern "C" int flow_defaults(const uint8_t*,size_t,float*){return -1;}
extern "C" int flow_render(void*,float*,size_t){return -1;}
extern "C" void flow_close(void*){}
int main(int argc,char** argv){if(argc!=2)return 1;std::ifstream f(argv[1],std::ios::binary);pilot::Context c(6);c.binary.assign(std::istreambuf_iterator<char>(f),{});if(!c.open())return 2;uint64_t hash=1469598103934665603ULL;float out[256];for(int i=0;i<384;i++){if(i==0){for(int k:{48,55,60,67})if(c.command(2,k,90))return 3;}if(i==80)c.command(1,10,18000);if(i==160)for(int k:{48,55,60,67})c.command(3,k,0);if(i==200)c.command(2,64,100);if(i==300)c.command(3,64,0);if(!c.render(out))return 4;for(float v:out){uint32_t x;memcpy(&x,&v,4);hash=(hash^x)*1099511628211ULL;}}std::cout<<hash<<" 98304 values\n";}
