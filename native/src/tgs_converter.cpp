#include "webp_encoder_helper.h"

#include <algorithm>
#include <array>
#include <cmath>
#include <fstream>
#include <rlottie.h>
#include <vector>
#include <zlib.h>

namespace stickbridge {

static bool decompressGzipFile(const std::string& path, std::string& outJson, size_t maxBytes) {
    std::ifstream in(path, std::ios::binary | std::ios::ate);
    if (!in.is_open()) return false;
    const auto fileSize = in.tellg();
    if (fileSize <= 0 || static_cast<size_t>(fileSize) > maxBytes) return false;

    std::vector<uint8_t> compressed(static_cast<size_t>(fileSize));
    in.seekg(0);
    in.read(reinterpret_cast<char*>(compressed.data()), fileSize);

    z_stream zs{};
    if (inflateInit2(&zs, 16 + MAX_WBITS) != Z_OK) return false;

    zs.next_in = compressed.data();
    zs.avail_in = static_cast<uInt>(compressed.size());

    std::vector<char> buffer(32768);
    outJson.clear();
    int ret = Z_OK;

    do {
        zs.next_out = reinterpret_cast<Bytef*>(buffer.data());
        zs.avail_out = static_cast<uInt>(buffer.size());
        ret = inflate(&zs, 0);
        const size_t have = buffer.size() - zs.avail_out;
        if (outJson.size() + have > maxBytes) {
            inflateEnd(&zs);
            return false;
        }
        outJson.append(buffer.data(), have);
    } while (ret == Z_OK);

    inflateEnd(&zs);
    return ret == Z_STREAM_END && !outJson.empty();
}

static const std::array<uint32_t, 256>& getInvAlphaTable() {
    static const std::array<uint32_t, 256> table = []() {
        std::array<uint32_t, 256> t{};
        t[0] = 0;
        for (int a = 1; a < 256; ++a) {
            t[a] = (255u << 16) / static_cast<uint32_t>(a);
        }
        return t;
    }();
    return table;
}

ConversionResult convertTgsToAnimatedWebp(
    const std::string& inputPath,
    const std::string& outputPath,
    int initialQuality,
    int minQuality,
    int64_t maxBytes,
    int64_t maxDurationMs
) {
    ConversionResult res;
    std::string lottieJson;
    if (!decompressGzipFile(inputPath, lottieJson, 2 * 1024 * 1024)) {
        res.errorMessage = "Invalid or oversized TGS GZIP data";
        return res;
    }

    auto animation = rlottie::Animation::loadFromData(lottieJson, inputPath, "", false);
    if (!animation) {
        res.errorMessage = "Malformed Lottie JSON in TGS";
        return res;
    }

    const size_t totalFrames = animation->totalFrame();
    const double fps = std::max(1.0, animation->frameRate());
    if (totalFrames == 0) {
        res.errorMessage = "TGS animation has 0 frames";
        return res;
    }

    const double rawDurationMs = (static_cast<double>(totalFrames) / fps) * 1000.0;
    const int64_t cappedDurationMs = std::min<int64_t>(
        maxDurationMs,
        std::max<int64_t>(100, static_cast<int64_t>(std::round(rawDurationMs)))
    );

    // 18 FPS is smooth for stickers and 2-3x faster to render & encode than 30/60 FPS
    const double targetFps = std::min(fps, 18.0);
    const size_t renderCount = std::max<size_t>(
        2,
        std::min<size_t>(totalFrames, static_cast<size_t>(std::round((cappedDurationMs / 1000.0) * targetFps)))
    );

    constexpr int kSize = 512;
    const auto& invAlpha = getInvAlphaTable();
    std::vector<uint32_t> argbBuffer(static_cast<size_t>(kSize) * kSize, 0);
    std::vector<RgbaFrame> frames;
    frames.reserve(renderCount);

    for (size_t i = 0; i < renderCount; ++i) {
        const size_t srcFrame = (renderCount == 1)
            ? 0
            : (i * (totalFrames - 1)) / (renderCount - 1);
        std::fill(argbBuffer.begin(), argbBuffer.end(), 0);
        rlottie::Surface surface(argbBuffer.data(), kSize, kSize, kSize * 4);
        animation->renderSync(srcFrame, surface);

        RgbaFrame frame;
        frame.width = kSize;
        frame.height = kSize;
        frame.timestampMs = (static_cast<int64_t>(i) * cappedDurationMs) / static_cast<int64_t>(renderCount);
        frame.rgba.resize(static_cast<size_t>(kSize) * kSize * 4);

        uint8_t* dst = frame.rgba.data();
        for (size_t p = 0; p < static_cast<size_t>(kSize) * kSize; ++p) {
            const uint32_t px = argbBuffer[p];
            const uint8_t a = static_cast<uint8_t>(px >> 24);
            if (a == 0) {
                dst[p * 4 + 0] = 0;
                dst[p * 4 + 1] = 0;
                dst[p * 4 + 2] = 0;
                dst[p * 4 + 3] = 0;
            } else if (a == 255) {
                dst[p * 4 + 0] = static_cast<uint8_t>(px >> 16);
                dst[p * 4 + 1] = static_cast<uint8_t>(px >> 8);
                dst[p * 4 + 2] = static_cast<uint8_t>(px);
                dst[p * 4 + 3] = 255;
            } else {
                const uint32_t inv = invAlpha[a];
                dst[p * 4 + 0] = static_cast<uint8_t>(std::min(255u, (((px >> 16) & 0xFF) * inv) >> 16));
                dst[p * 4 + 1] = static_cast<uint8_t>(std::min(255u, (((px >> 8) & 0xFF) * inv) >> 16));
                dst[p * 4 + 2] = static_cast<uint8_t>(std::min(255u, ((px & 0xFF) * inv) >> 16));
                dst[p * 4 + 3] = a;
            }
        }
        frames.push_back(std::move(frame));
    }

    return encodeAnimatedWebpAdaptive(
        frames,
        cappedDurationMs,
        outputPath,
        initialQuality,
        minQuality,
        maxBytes
    );
}

} // namespace stickbridge
