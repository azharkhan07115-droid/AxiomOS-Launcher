#pragma once
#include <algorithm>
#include <cmath>
#include <cstdint>
#include <cstring>
namespace axiom {
using std::clamp;
struct Plane {
    const uint8_t* data;
    long long bytes;
    int row, step;
    bool valid(int w,int h,int size=1) const {
        return data && w>0 && h>0 && step>=size && row>=((w-1LL)*step+size) &&
            (h-1LL)*row+(w-1LL)*step+size<=bytes;
    }
    int sample(int x,int y) const {return data[y*row+x*step];}
};
struct RGB {float r,g,b;};
struct Develop {
    // Linear-light operations for sensor data. Display referred adjustments for processed YUV.
    float shadow, high, warm, sat;
    uint8_t gamma[4097];
    Develop(const float *p):shadow(p[0]),high(p[1]),warm(p[2]),sat(p[3]) {
        for(int i=0;i<=4096;i++){
            float x=i/4096.f;
            gamma[i]=uint8_t(255*(x<.0031308f ? 12.92f*x : 1.055f*std::pow(x,1.f/2.4f)-.055f)+.5f);
        }
    }
    RGB curves(RGB c) const {
        c.r*=1+warm*.18f; c.b*=1-warm*.18f;
        float y=clamp(.2126f*c.r+.7152f*c.g+.0722f*c.b,0.f,1.f);
        // Endpoints stay anchored. Shape the two ends of the curve separately.
        float tone=y+1.4f*y*(1-y)*(shadow*(1-y)+high*y);
        return {tone+(c.r-y)*sat,tone+(c.g-y)*sat,tone+(c.b-y)*sat};
    }
    void write(uint8_t* out,RGB c,bool linear) const{
        c=curves(c);
        auto encode=[&](float x){x=clamp(x,0.f,1.f);return linear ? gamma[int(x*4096+.5f)] : uint8_t(x*255+.5f);};
        out[0]=encode(c.r);out[1]=encode(c.g);out[2]=encode(c.b);out[3]=255;
    }
};
inline RGB yuv(Plane y,Plane u,Plane v,int x,int j) {
    float l=(y.sample(x,j)-16)/219.f;
    float a=(u.sample(x/2,j/2)-128)/224.f,b=(v.sample(x/2,j/2)-128)/224.f;
    return {l+1.402f*b,l-.344136f*a-.714136f*b,l+1.772f*a};
}
// CFA 0..3 represent RGGB, GRBG, GBRG, BGGR. Use one 2x2 cell per output
// pixel to reduce noise and avoid allocating a full-size float image.
inline RGB bayer(const Plane& raw,int x,int y,int cfa,const float* p) {
    float cell[4];
    for(int i=0;i<4;i++){
        uint16_t v;
        std::memcpy(&v,raw.data+(y+(i>>1))*raw.row+(x+(i&1))*raw.step,2);
        int colour=i==cfa?0:(i==(3-cfa)?3:1+(i>>1));
        cell[i]=std::max(0.f,v-p[i])*p[5+colour]/std::max(1.f,p[4]-p[i]);
    }
    float r=cell[cfa],b=cell[3-cfa],g=(cell[0]+cell[1]+cell[2]+cell[3]-r-b)*.5f;
    auto calc=[&](int k){return p[k]*r+p[k+1]*g+p[k+2]*b;};
    return {calc(9),calc(12),calc(15)};
}
}
