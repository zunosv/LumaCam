#include <jni.h>
#include <android/bitmap.h>
#include "process.h"
extern "C" JNIEXPORT jboolean JNICALL
Java_sv_zuno_luma_MainActivity_process(JNIEnv* env,jclass,jobject bitmap,jboolean night) {
    AndroidBitmapInfo info{};
    void* pixels=nullptr;
    if(AndroidBitmap_getInfo(env,bitmap,&info)!=0 || info.format!=ANDROID_BITMAP_FORMAT_RGBA_8888 ||
       AndroidBitmap_lockPixels(env,bitmap,&pixels)!=0) return JNI_FALSE;
    bool ok=true;
    try { enhance(static_cast<Byte*>(pixels),info.width,info.height,info.stride,night); }
    catch(...) { ok=false; }
    AndroidBitmap_unlockPixels(env,bitmap);
    return ok;
}
