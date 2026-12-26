#include "src/main/cpp/pipeline.hpp"
#include <cassert>
using namespace axiom;
int main(){
 float p[]={0,0,0,1};
 Develop d(p);
 uint8_t b[4],l[]={16,235,81,16},ch[]={128,0};
 Plane y={l,4,2,1},u={ch,1,2,2};
 assert(y.valid(2,2) && !y.valid(3,2) && !u.valid(2,1));
 for(int i=0;i<2;i++){
  d.write(b,yuv(y,u,u,i,0),false);assert(b[0]==255*i && b[1]==b[0] && b[2]==b[0] && b[3]==255);
 }
 float meta[]={64,64,64,64,1088,1,1,1,1,1,0,0,0,1,0,0,0,1};
 for(int c=0;c<4;c++){
  uint16_t a[6]={64,64,0,64,64,0};a[c+(c>>1)]=1088;
  RGB col=bayer({(uint8_t*)a,12,6,2},0,0,c,meta);
  assert(col.r==1 && col.g==0 && col.b==0);
 }
 p[0]=.6f;p[1]=-.6f;
 Develop f(p);assert(f.curves({.2f,.2f,.2f}).r>.2f && f.curves({.8f,.8f,.8f}).g<.8f);
}
