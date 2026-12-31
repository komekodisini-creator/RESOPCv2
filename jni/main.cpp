#include <mod/amlmod.h>
#include <android/log.h>
#include <jni.h>
#include "dex.h"

MYMOD(com.cuy.crop169, Crop169, 2.0, Cuy)

#define LOG(...) __android_log_print(ANDROID_LOG_INFO, "Crop169", __VA_ARGS__)

static JNIEnv* (*GetEnv)() = nullptr;
static int (*ScreenH)() = nullptr;

static bool Gagal(JNIEnv* env)
{
    if (!env->ExceptionCheck()) return false;
    env->ExceptionDescribe();
    env->ExceptionClear();
    return true;
}

// muat kelas Java yang dibungkus di dalam .so
static void Jalankan(JNIEnv* env)
{
    if (env->PushLocalFrame(16) != 0) return;
    do
    {
        jclass clCls = env->FindClass("java/lang/ClassLoader");
        jclass dexCls = env->FindClass("dalvik/system/InMemoryDexClassLoader");
        if (Gagal(env)) break;

        jobject parent = env->CallStaticObjectMethod(clCls,
            env->GetStaticMethodID(clCls, "getSystemClassLoader", "()Ljava/lang/ClassLoader;"));
        jobject buf = env->NewDirectByteBuffer(classes_dex, classes_dex_len);
        jobject loader = env->NewObject(dexCls,
            env->GetMethodID(dexCls, "<init>", "(Ljava/nio/ByteBuffer;Ljava/lang/ClassLoader;)V"),
            buf, parent);
        if (Gagal(env)) break;

        jclass crop = (jclass)env->CallObjectMethod(loader,
            env->GetMethodID(clCls, "loadClass", "(Ljava/lang/String;)Ljava/lang/Class;"),
            env->NewStringUTF("Crop"));
        if (Gagal(env)) break;

        env->CallStaticVoidMethod(crop, env->GetStaticMethodID(crop, "start", "()V"));
        if (!Gagal(env)) LOG("jalan");
    } while (false);
    env->PopLocalFrame(nullptr);
}

// numpang di thread game, sekaligus membatasi lebar layar
DECL_HOOK(int, ScreenW)
{
    static bool sudah = false;
    if (!sudah)
    {
        JNIEnv* env = GetEnv();
        if (env)
        {
            sudah = true;
            Jalankan(env);
        }
    }
    // laporkan lebar 16:9 sejak awal supaya UI client tidak memakai lebar penuh
    int full = ScreenW();
    int target = ScreenH ? ScreenH() * 16 / 9 : 0;
    return (target > 0 && full > target) ? target : full;
}

ON_MOD_LOAD()
{
    void* game = aml->GetLibHandle("libGTASA.so");
    if (!game) return;

    GetEnv = (JNIEnv* (*)())aml->GetSym(game, "_Z24NVThreadGetCurrentJNIEnvv");
    if (!GetEnv || !aml->GetSym(game, "_Z17OS_ScreenGetWidthv"))
    {
        LOG("simbol tidak ketemu");
        return;
    }
    ScreenH = (int (*)())aml->GetSym(game, "_Z18OS_ScreenGetHeightv");
    HOOKSYM(ScreenW, game, "_Z17OS_ScreenGetWidthv");
}
