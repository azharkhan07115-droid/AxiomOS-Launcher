#include "pipeline.hpp"
#include <android/bitmap.h>
#include <jni.h>
using namespace axiom;
extern "C" JNIEXPORT jboolean JNICALL
Java_com_axiomos_cam_CameraActivity_develop(JNIEnv *e,jclass,jobject bitmap,jobject y,jobject u,jobject v,
    jint w,jint h,jint yr,jint ys,jint ur,jint us,jint vr,jint vs,jint angle,jint cfa,jfloatArray settings){
    bool raw=cfa>=0;
    if(w<=0||h<=0||w>16384||h>16384||w%2||h%2||cfa>3||!settings||
       e->GetArrayLength(settings)!=22||angle<0||angle>270||angle%90)return false;
    auto plane=[&](jobject o,int row,int step)->Plane {
        return o ? Plane{static_cast<uint8_t*>(e->GetDirectBufferAddress(o)),e->GetDirectBufferCapacity(o),row,step}:Plane{};
    };
    Plane a=plane(y,yr,ys),b=plane(u,ur,us),c=plane(v,vr,vs);
    if(!a.valid(w,h,raw?2:1)||(!raw&&(!b.valid(w/2,h/2)||!c.valid(w/2,h/2))))return false;
    float p[22]; e->GetFloatArrayRegion(settings,0,22,p);
    for(float f:p)if(!std::isfinite(f)||std::abs(f)>1000000)return false;
    AndroidBitmapInfo info{};
    if(AndroidBitmap_getInfo(e,bitmap,&info)!=0||info.format!=ANDROID_BITMAP_FORMAT_RGBA_8888)return false;
    int width=w/(raw?2:1),height=h/(raw?2:1);
    if(int(info.width)!=(angle%180?height:width)||int(info.height)!=(angle%180?width:height))return false;
    void* pixels=nullptr;
    Develop d(p);
    if(AndroidBitmap_lockPixels(e,bitmap,&pixels)!=0)return false;
    for(int z=0;z<height;z+=32)for(int t=0;t<width;t+=32)
    for(int j=z;j<std::min(height,z+32);++j)for(int i=t;i<std::min(width,t+32);++i){
        int x=i,r=j;
        if(angle==90){ x=height-1-j;r=i;}
        else if(angle==180){x=width-1-i;r=height-1-j;}
        else if(angle==270){x=j;r=width-1-i;}
        RGB color=raw?bayer(a,2*i,2*j,cfa,p+4):yuv(a,b,c,i,j);
        d.write(static_cast<uint8_t*>(pixels)+r*info.stride+x*4,color,raw);
    }
    AndroidBitmap_unlockPixels(e,bitmap);
    return true;
}
