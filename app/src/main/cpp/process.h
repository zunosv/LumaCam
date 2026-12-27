#pragma once
#include <algorithm>
#include <cmath>
#include <vector>
#include <cstring>
using Byte = unsigned char;
inline int gray(const Byte* pixel) {
    return (54*pixel[0]+183*pixel[1]+19*pixel[2]+128)>>8;
}
// RGBA, in place. Only three source rows need to remain unmodified.
inline void enhance(Byte* data,int w,int h,size_t stride,bool night) {
    long long sum=0,count=0;
    for(int y=0;y<h;y+=8) for(int x=0;x<w;x+=8) {
        sum+=gray(data+y*stride+x*4);
        ++count;
    }
    const float darkness=std::clamp((135.f-float(sum)/count)/110.f,0.f,1.f);
    float lift[256];
    for(int i=0;i<256;i++) {
        float t=i/255.f;
        lift[i]=(night?1.25f:.78f)*darkness*i*(1-t)*(1-t);
    }
    std::vector<Byte> rows(12*w);
    auto row=[&](int y){return rows.data()+(y%3)*4*w;};
    memcpy(row(0),data,4*w);
    for(int y=0;y<h;y++) {
        if(y+1<h) memcpy(row(y+1),data+(y+1)*stride,4*w);
        auto center=row(y),up=row(std::max(0,y-1)),down=row(std::min(h-1,y+1));
        for(int x=0;x<w;x++) {
            int k=x*4;
            auto p=center+k;
            auto dest=data+y*stride+k;
            int lum=gray(p);
            int rgb[3]={0,0,0}, weight=0,mean=0;
            for(auto q:{up+k,down+k,center+std::max(0,k-4),center+std::min(4*w-4,k+4)}) {
                int value=gray(q);
                mean+=value;
                int a=std::max(0,(night?32:21)-std::abs(value-lum));
                weight+=a;
                for(int c=0;c<3;c++) rgb[c]+=a*q[c];
            }
            float detail=lum-mean*.25f;
            float sharp=std::clamp(detail*(night?.09f:.23f),-5.f,5.f);
            if(std::abs(detail)<6) sharp=0;
            float blend=(night?.65f:.34f)/(weight+18);
            float light=std::min(lift[lum],float(255-std::max({p[0],p[1],p[2]})));
            for(int c=0;c<3;c++) {
                float clean=p[c]+blend*(rgb[c]-weight*p[c]);
                dest[c]=Byte(std::clamp(clean+light+sharp+.5f,0.f,255.f));
            }
        }
    }
}
