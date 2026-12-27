#include "app/src/main/cpp/process.h"
#include <cassert>
#include <iostream>
int main(){
    for(bool night:{false,true}){
        Byte single[]={0,0,0,255};
        enhance(single,1,1,4,night);
        assert(single[0]==0 && single[3]==255);
        Byte padded[]={55,55,55,255,255,255,255,255,19,19,19,19};
        enhance(padded,2,1,12,night);
        assert(padded[0]>55 && padded[0]==padded[2] && padded[4]==255 && padded[8]==19);
        std::vector<Byte> image(100*100*4,255);
        for(int i=0;i<10000;i++)
            for(int c=0;c<3;c++) image[i*4+c]=150+((i+i/100)%2)*4;
        enhance(image.data(),100,100,400,night);
        assert(std::abs(image[404]-image[408])<4);
        assert(image[407]==255);
    }
    std::cout<<"OK\n";
}
