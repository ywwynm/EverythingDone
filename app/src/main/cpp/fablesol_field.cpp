#include <jni.h>
#include <array>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <algorithm>
#include <limits>

namespace {
// 与 Kotlin 软限幅完全同式；构建禁用 fast-math 和 FMA 融合。
double softLimit(double value) {
    const double ratio = value / 10.0;
    const double ratio2 = ratio * ratio;
    const double ratio6 = ratio2 * ratio2 * ratio2;
    if (ratio6 == 0.0) return value;
    if (ratio6 <= 1e-3) {
        return value * (1.0 - ratio6 * (1.0 / 6.0) +
            ratio6 * ratio6 * (7.0 / 72.0) -
            ratio6 * ratio6 * ratio6 * (91.0 / 1296.0));
    }
    const double x = 1.0 + ratio6;
    int64_t bits;
    std::memcpy(&bits, &x, sizeof(bits));
    bits = bits / 3 + INT64_C(0x2A9F76253119D328);
    double y;
    std::memcpy(&y, &bits, sizeof(y));
    for (int i = 0; i < 3; ++i) {
        const double cube = y * y * y;
        y *= (cube + 2.0 * x) / (2.0 * cube + x);
    }
    return value / std::sqrt(y);
}
}

// 每个并行行块一次 JNI，直接缓冲不锁住 Java 堆；输出按 row / eta,X,Z / column 排列。
extern "C" JNIEXPORT jint JNICALL
Java_com_ywwynm_everythingdone_views_recording_fablesol_FableSolFieldNative_sample(
        JNIEnv* env, jobject, jobject coefficients, jobject output,
        jint modes, jint packets, jint points, jint rows, jint startRow, jint endRow, jint lo, jint hi,
        jdouble lag, jdouble depth, jdouble gridSpacing) {
    const auto* c = static_cast<const double*>(env->GetDirectBufferAddress(coefficients));
    auto* out = static_cast<double*>(env->GetDirectBufferAddress(output));
    if (!c || !out || modes < 0 || modes > 9 || packets < 0 || packets > 24 ||
        points <= 0 || points > 216 || rows <= 0 || rows > 97 ||
        startRow < 0 || endRow < startRow || endRow > rows ||
        lo < 0 || hi < lo || hi >= points || gridSpacing <= 0.0 ||
        env->GetDirectBufferCapacity(coefficients) < (modes * 8LL + packets * (points + 10LL) + points + rows) * 8 ||
        env->GetDirectBufferCapacity(output) < rows * points * 24LL) {
        env->ThrowNew(env->FindClass("java/lang/IllegalArgumentException"), "Invalid field buffers");
        return 0;
    }
    const int packetStride = points + 10;
    const int packetBase = modes * 8;
    const double* keep = c + packetBase + packets * packetStride;
    const double* zValues = keep + points;
    int repaired = 0;
    for (int r = startRow; r < endRow; ++r) {
        std::array<double, 33> cosines{}, sines{};
        std::array<double, 24> envelopes{};
        const double z = zValues[r];
        for (int j = 0; j < modes; ++j) {
            const double* mode = c + j * 8;
            const double phase = mode[5] + mode[6] * z + mode[7];
            cosines[j] = std::cos(phase);
            sines[j] = std::sin(phase);
        }
        for (int j = 0; j < packets; ++j) {
            const double* packet = c + packetBase + j * packetStride;
            const double dz = (z - packet[8]) / packet[9];
            envelopes[j] = std::exp(-0.5 * dz * dz);
            const double phase = packet[5] + packet[6] * z + packet[7];
            cosines[modes + j] = std::cos(phase);
            sines[modes + j] = std::sin(phase);
        }
        double* eta = out + r * points * 3;
        double* orbitX = eta + points;
        double* orbitZ = orbitX + points;
        const double lift = lag * (z - 0.5 * depth);
        for (int x = lo; x <= hi; ++x) {
            double etaSum = 0.0, orbitXSum = 0.0, orbitZSum = 0.0;
            for (int j = 0; j < modes; ++j) {
                const double phCos = cosines[j], phSin = sines[j];
                const double* mode = c + j * 8;
                etaSum += mode[0] * phCos;
                orbitXSum += phSin * mode[1];
                orbitZSum += phSin * mode[2];
                cosines[j] = phCos * mode[3] - phSin * mode[4];
                sines[j] = phSin * mode[3] + phCos * mode[4];
            }
            for (int j = 0; j < packets; ++j) {
                const int slot = modes + j;
                const double phCos = cosines[slot], phSin = sines[slot];
                const double* packet = c + packetBase + j * packetStride;
                const double local = packet[0] * packet[10 + x] * envelopes[j];
                etaSum += local * phCos;
                const double tang = local * phSin;
                orbitXSum += tang * packet[1];
                orbitZSum += tang * packet[2];
                cosines[slot] = phCos * packet[3] - phSin * packet[4];
                sines[slot] = phSin * packet[3] + phCos * packet[4];
            }
            eta[x] = etaSum * keep[x] + lift;
            orbitX[x] = softLimit(orbitXSum * keep[x]);
            orbitZ[x] = softLimit(orbitZSum * keep[x]);
        }
        double minimumRawStep = std::numeric_limits<double>::max();
        for (int x = lo; x < hi; ++x) {
            const double rawStep = gridSpacing + orbitX[x + 1] - orbitX[x];
            if (rawStep < minimumRawStep) minimumRawStep = rawStep;
        }
        const double floor = 0.16 * gridSpacing;
        double scale = 1.0;
        if (minimumRawStep < floor && gridSpacing - minimumRawStep > 0.0) {
            scale = std::clamp((gridSpacing - floor) / (gridSpacing - minimumRawStep), 0.0, 1.0);
        }
        if (scale < 1.0) {
            for (int x = lo; x <= hi; ++x) orbitX[x] *= scale;
            ++repaired;
        }
    }
    return repaired;
}
