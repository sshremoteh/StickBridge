#include "webp_encoder_helper.h"
#include "webm_demuxer.h"

#include <algorithm>
#include <vpx/vp8dx.h>
#include <vpx/vpx_decoder.h>

namespace stickbridge {

namespace {

inline uint8_t clampByte(int v) {
    return static_cast<uint8_t>(v < 0 ? 0 : (v > 255 ? 255 : v));
}

void i420ToRgba(
    const vpx_image_t* colorImg,
    const vpx_image_t* alphaImg,
    std::vector<uint8_t>& outRgba
) {
    const int w = static_cast<int>(colorImg->d_w);
    const int h = static_cast<int>(colorImg->d_h);
    outRgba.resize(static_cast<size_t>(w) * h * 4);

    const uint8_t* yPlane = colorImg->planes[VPX_PLANE_Y];
    const uint8_t* uPlane = colorImg->planes[VPX_PLANE_U];
    const uint8_t* vPlane = colorImg->planes[VPX_PLANE_V];
    const int yStride = colorImg->stride[VPX_PLANE_Y];
    const int uStride = colorImg->stride[VPX_PLANE_U];
    const int vStride = colorImg->stride[VPX_PLANE_V];

    const uint8_t* aPlane = alphaImg ? alphaImg->planes[VPX_PLANE_Y] : nullptr;
    const int aStride = alphaImg ? alphaImg->stride[VPX_PLANE_Y] : 0;
    const bool alphaDimsMatch = alphaImg &&
        static_cast<int>(alphaImg->d_w) == w &&
        static_cast<int>(alphaImg->d_h) == h;

    for (int y = 0; y < h; ++y) {
        const uint8_t* yRow = yPlane + y * yStride;
        const uint8_t* uRow = uPlane + (y >> 1) * uStride;
        const uint8_t* vRow = vPlane + (y >> 1) * vStride;
        const uint8_t* aRow = (aPlane && alphaDimsMatch) ? (aPlane + y * aStride) : nullptr;
        uint8_t* dstRow = outRgba.data() + static_cast<size_t>(y) * w * 4;

        for (int x = 0; x < w; ++x) {
            const int Y = static_cast<int>(yRow[x]) - 16;
            const int U = static_cast<int>(uRow[x >> 1]) - 128;
            const int V = static_cast<int>(vRow[x >> 1]) - 128;

            const int c = 298 * Y;
            const int r = (c + 409 * V + 128) >> 8;
            const int g = (c - 100 * U - 208 * V + 128) >> 8;
            const int b = (c + 516 * U + 128) >> 8;

            dstRow[x * 4 + 0] = clampByte(r);
            dstRow[x * 4 + 1] = clampByte(g);
            dstRow[x * 4 + 2] = clampByte(b);
            dstRow[x * 4 + 3] = aRow ? aRow[x] : 255;
        }
    }
}

} // namespace

ConversionResult convertWebmToAnimatedWebp(
    const std::string& inputPath,
    const std::string& outputPath,
    int initialQuality,
    int minQuality,
    int64_t maxBytes,
    int64_t maxDurationMs
) {
    ConversionResult res;
    WebmVideoTrack track;
    std::string demuxErr;
    if (!demuxWebmVp9(inputPath, track, demuxErr)) {
        res.errorMessage = demuxErr;
        return res;
    }

    vpx_codec_ctx_t colorCodec{};
    vpx_codec_ctx_t alphaCodec{};
    vpx_codec_dec_cfg_t cfg{4, 0, 0};

    if (vpx_codec_dec_init(&colorCodec, vpx_codec_vp9_dx(), &cfg, 0) != VPX_CODEC_OK) {
        res.errorMessage = "Failed to initialize libvpx VP9 color decoder";
        return res;
    }

    bool alphaDecoderReady = false;
    const bool hasAnyAlpha = std::any_of(
        track.packets.begin(),
        track.packets.end(),
        [](const WebmPacket& p) { return !p.alphaData.empty(); }
    );
    if (hasAnyAlpha) {
        if (vpx_codec_dec_init(&alphaCodec, vpx_codec_vp9_dx(), &cfg, 0) == VPX_CODEC_OK) {
            alphaDecoderReady = true;
        }
    }

    // Cap kept frames at ~18 FPS (55 ms interval) to keep encoding fast and within 500 KB
    constexpr int64_t kMinFrameIntervalMs = 55;
    int64_t lastKeptTs = -kMinFrameIntervalMs;

    std::vector<RgbaFrame> frames;
    frames.reserve(std::min<size_t>(track.packets.size(), 90));
    std::vector<uint8_t> rawRgba;

    for (size_t idx = 0; idx < track.packets.size(); ++idx) {
        const auto& pkt = track.packets[idx];
        if (pkt.timestampMs > maxDurationMs) {
            break;
        }

        // Always decode VP9 packets to keep reference frames intact
        if (vpx_codec_decode(
                &colorCodec,
                pkt.colorData.data(),
                static_cast<unsigned int>(pkt.colorData.size()),
                nullptr,
                0
            ) != VPX_CODEC_OK) {
            continue;
        }

        vpx_codec_iter_t colorIter = nullptr;
        vpx_image_t* colorImg = vpx_codec_get_frame(&colorCodec, &colorIter);

        vpx_image_t* alphaImg = nullptr;
        if (alphaDecoderReady && !pkt.alphaData.empty()) {
            if (vpx_codec_decode(
                    &alphaCodec,
                    pkt.alphaData.data(),
                    static_cast<unsigned int>(pkt.alphaData.size()),
                    nullptr,
                    0
                ) == VPX_CODEC_OK) {
                vpx_codec_iter_t alphaIter = nullptr;
                alphaImg = vpx_codec_get_frame(&alphaCodec, &alphaIter);
            }
        }

        if (!colorImg) continue;

        const bool isFirst = frames.empty();
        if (!isFirst && (pkt.timestampMs - lastKeptTs) < kMinFrameIntervalMs) {
            continue;
        }
        lastKeptTs = std::max<int64_t>(0, pkt.timestampMs);

        i420ToRgba(colorImg, alphaImg, rawRgba);
        RgbaFrame frame;
        frame.width = 512;
        frame.height = 512;
        frame.timestampMs = lastKeptTs;
        frame.rgba = resizeAspectFit(
            rawRgba.data(),
            static_cast<int>(colorImg->d_w),
            static_cast<int>(colorImg->d_h),
            512
        );
        frames.push_back(std::move(frame));
    }

    vpx_codec_destroy(&colorCodec);
    if (alphaDecoderReady) {
        vpx_codec_destroy(&alphaCodec);
    }

    if (frames.empty()) {
        res.errorMessage = "No decodable VP9 frames in WebM";
        return res;
    }

    const int64_t totalDuration = std::min<int64_t>(
        maxDurationMs,
        std::max<int64_t>(100, track.durationMs)
    );

    return encodeAnimatedWebpAdaptive(
        frames,
        totalDuration,
        outputPath,
        initialQuality,
        minQuality,
        maxBytes
    );
}

} // namespace stickbridge
