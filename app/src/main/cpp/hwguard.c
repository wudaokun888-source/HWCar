/*
 * hwguard：安装包自检的本地实现。
 *
 * 目标哈希、正式包名都以"按 4 字节密钥循环异或"的形式存在二进制里，
 * 运行时展开比较，so 中不出现明文摘要或包名。
 * 函数名用短名并由 JNI_OnLoad 动态注册，符号表里也看不到 Java_ 开头的入口。
 */
#include <jni.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>

/* ---------------- 混淆常量 ---------------- */

static const unsigned char K[4] = {0xA5, 0x3C, 0x71, 0xC9};

/* 发布证书 DER 的 SHA-256 */
static const unsigned char C0[32] = {
    0xA1, 0xE3, 0x66, 0x93, 0xE1, 0xA1, 0x50, 0x1D, 0x87, 0x01, 0xDD, 0xB0, 0x3C, 0x53, 0x1C, 0xFB,
    0xFF, 0xC1, 0x0C, 0x6E, 0xDE, 0xB6, 0x48, 0x98, 0xFB, 0x85, 0x6E, 0xCE, 0x8D, 0xE8, 0x3B, 0x9A,
};

/* 正式包名，ASCII */
static const unsigned char P0[14] = {
    0xC6, 0x53, 0x1C, 0xE7, 0xCD, 0x4B, 0x12, 0xA8, 0xD7, 0x12, 0x1D, 0xA0, 0xCB, 0x57,
};

static void unmask(const unsigned char *src, unsigned char *dst, int n) {
    for (int i = 0; i < n; i++) dst[i] = (unsigned char) (src[i] ^ K[i & 3]);
}

static int diff_any(const unsigned char *a, const unsigned char *b, int n) {
    unsigned char d = 0;
    for (int i = 0; i < n; i++) d = (unsigned char) (d | (a[i] ^ b[i]));
    return d != 0;
}

/* ---------------- SHA-256 ---------------- */

typedef struct {
    uint32_t h[8];
    uint64_t len;
    unsigned char buf[64];
    size_t used;
} sha256_ctx;

static const uint32_t IH[8] = {
    0x6a09e667u, 0xbb67ae85u, 0x3c6ef372u, 0xa54ff53au,
    0x510e527fu, 0x9b05688cu, 0x1f83d9abu, 0x5be0cd19u,
};

static const uint32_t KT[64] = {
    0x428a2f98u, 0x71374491u, 0xb5c0fbcfu, 0xe9b5dba5u, 0x3956c25bu, 0x59f111f1u, 0x923f82a4u, 0xab1c5ed5u,
    0xd807aa98u, 0x12835b01u, 0x243185beu, 0x550c7dc3u, 0x72be5d74u, 0x80deb1feu, 0x9bdc06a7u, 0xc19bf174u,
    0xe49b69c1u, 0xefbe4786u, 0x0fc19dc6u, 0x240ca1ccu, 0x2de92c6fu, 0x4a7484aau, 0x5cb0a9dcu, 0x76f988dau,
    0x983e5152u, 0xa831c66du, 0xb00327c8u, 0xbf597fc7u, 0xc6e00bf3u, 0xd5a79147u, 0x06ca6351u, 0x14292967u,
    0x27b70a85u, 0x2e1b2138u, 0x4d2c6dfcu, 0x53380d13u, 0x650a7354u, 0x766a0abbu, 0x81c2c92eu, 0x92722c85u,
    0xa2bfe8a1u, 0xa81a664bu, 0xc24b8b70u, 0xc76c51a3u, 0xd192e819u, 0xd6990624u, 0xf40e3585u, 0x106aa070u,
    0x19a4c116u, 0x1e376c08u, 0x2748774cu, 0x34b0bcb5u, 0x391c0cb3u, 0x4ed8aa4au, 0x5b9cca4fu, 0x682e6ff3u,
    0x748f82eeu, 0x78a5636fu, 0x84c87814u, 0x8cc70208u, 0x90befffau, 0xa4506cebu, 0xbef9a3f7u, 0xc67178f2u,
};

#define ROR(x, n) (((x) >> (n)) | ((x) << (32 - (n))))

static void block(sha256_ctx *c, const unsigned char *p) {
    uint32_t w[64];
    for (int i = 0; i < 16; i++) {
        w[i] = ((uint32_t) p[i * 4] << 24) | ((uint32_t) p[i * 4 + 1] << 16) |
               ((uint32_t) p[i * 4 + 2] << 8) | (uint32_t) p[i * 4 + 3];
    }
    for (int i = 16; i < 64; i++) {
        uint32_t s0 = ROR(w[i - 15], 7) ^ ROR(w[i - 15], 18) ^ (w[i - 15] >> 3);
        uint32_t s1 = ROR(w[i - 2], 17) ^ ROR(w[i - 2], 19) ^ (w[i - 2] >> 10);
        w[i] = w[i - 16] + s0 + w[i - 7] + s1;
    }
    uint32_t a = c->h[0], b = c->h[1], cc = c->h[2], d = c->h[3];
    uint32_t e = c->h[4], f = c->h[5], g = c->h[6], h = c->h[7];
    for (int i = 0; i < 64; i++) {
        uint32_t s1 = ROR(e, 6) ^ ROR(e, 11) ^ ROR(e, 25);
        uint32_t ch = (e & f) ^ ((~e) & g);
        uint32_t t1 = h + s1 + ch + KT[i] + w[i];
        uint32_t s0 = ROR(a, 2) ^ ROR(a, 13) ^ ROR(a, 22);
        uint32_t mj = (a & b) ^ (a & cc) ^ (b & cc);
        uint32_t t2 = s0 + mj;
        h = g; g = f; f = e; e = d + t1;
        d = cc; cc = b; b = a; a = t1 + t2;
    }
    c->h[0] += a; c->h[1] += b; c->h[2] += cc; c->h[3] += d;
    c->h[4] += e; c->h[5] += f; c->h[6] += g; c->h[7] += h;
}

static void sha256(const unsigned char *data, size_t len, unsigned char out[32]) {
    sha256_ctx c;
    memcpy(c.h, IH, sizeof(IH));
    c.len = 0;
    c.used = 0;
    size_t off = 0;
    while (off < len) {
        size_t n = len - off;
        if (n > 64) n = 64;
        memcpy(c.buf + c.used, data + off, n);
        c.used += n;
        off += n;
        if (c.used == 64) {
            block(&c, c.buf);
            c.len += 64;
            c.used = 0;
        }
    }
    uint64_t bits = (uint64_t) len * 8;
    unsigned char pad[72];
    size_t padn = (c.used < 56) ? (56 - c.used) : (120 - c.used);
    memset(pad, 0, sizeof(pad));
    pad[0] = 0x80;
    for (int i = 0; i < 8; i++) pad[padn + i] = (unsigned char) ((bits >> (56 - i * 8)) & 0xFF);
    size_t total = padn + 8;
    for (size_t i = 0; i < total; i++) {
        c.buf[c.used++] = pad[i];
        if (c.used == 64) {
            block(&c, c.buf);
            c.used = 0;
        }
    }
    for (int i = 0; i < 8; i++) {
        out[i * 4] = (unsigned char) (c.h[i] >> 24);
        out[i * 4 + 1] = (unsigned char) (c.h[i] >> 16);
        out[i * 4 + 2] = (unsigned char) (c.h[i] >> 8);
        out[i * 4 + 3] = (unsigned char) (c.h[i]);
    }
}

/* ---------------- 校验入口 ---------------- */

/*
 * 进程是否被别的进程跟踪（调试器、hook 框架、注入器）。
 * 不走 ptrace(PTRACE_TRACEME)：Android 上 SELinux 普通应用调用一律返回 EPERM，
 * 用返回值判断会把自己也算成"被跟踪"。改为读内核给出的 TracerPid。
 */
static int traced_by_other(void) {
    int tracer = 0;
    FILE *f = fopen("/proc/self/status", "r");
    if (f == NULL) return 0;
    char line[256];
    while (fgets(line, (int) sizeof(line), f) != NULL) {
        if (strncmp(line, "TracerPid:", 10) == 0) {
            tracer = atoi(line + 10);
            break;
        }
    }
    fclose(f);
    return tracer != 0;
}

/*
 * 返回位掩码：
 *   bit0 证书摘要与发布证书一致
 *   bit1 包名一致
 *   bit2 进程处于被跟踪状态（调试器 / hook 框架）
 */
static jint check(JNIEnv *env, jobject thiz, jbyteArray der, jstring pkg) {
    (void) thiz;
    jint bits = 0;

    if (der != NULL) {
        jsize n = (*env)->GetArrayLength(env, der);
        if (n > 0 && n <= 65536) {
            unsigned char *raw = (unsigned char *) (*env)->GetByteArrayElements(env, der, NULL);
            if (raw != NULL) {
                unsigned char got[32];
                unsigned char want[32];
                sha256(raw, (size_t) n, got);
                unmask(C0, want, 32);
                if (!diff_any(got, want, 32)) bits |= 1;
                memset(got, 0, sizeof(got));
                memset(want, 0, sizeof(want));
                (*env)->ReleaseByteArrayElements(env, der, (jbyte *) raw, JNI_ABORT);
            }
        }
    }

    if (pkg != NULL) {
        unsigned char want[sizeof(P0)];
        unmask(P0, want, (int) sizeof(P0));
        const char *s = (*env)->GetStringUTFChars(env, pkg, NULL);
        if (s != NULL) {
            if (strlen(s) == sizeof(P0) && !diff_any((const unsigned char *) s, want, (int) sizeof(P0))) {
                bits |= 2;
            }
            (*env)->ReleaseStringUTFChars(env, pkg, s);
        }
        memset(want, 0, sizeof(want));
    }

    if (traced_by_other()) bits |= 4;

    return bits;
}

static const JNINativeMethod METHODS[] = {
    {"a", "([BLjava/lang/String;)I", (void *) check},
};

JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *vm, void *reserved) {
    (void) reserved;
    JNIEnv *env = NULL;
    if ((*vm)->GetEnv(vm, (void **) &env, JNI_VERSION_1_6) != JNI_OK) return JNI_ERR;
    jclass cls = (*env)->FindClass(env, "io/github/gcbond/openhc/security/NativeGuard");
    if (cls == NULL) return JNI_ERR;
    if ((*env)->RegisterNatives(env, cls, METHODS, 1) != JNI_OK) return JNI_ERR;
    return JNI_VERSION_1_6;
}
