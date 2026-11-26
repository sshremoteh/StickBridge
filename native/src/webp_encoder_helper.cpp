#include "webp_encoder_helper.h"

#include <algorithm>
#include <cmath>
#include <cstring>
#include <fstream>
#include <webp/decode.h>
#include <webp/demux.h>
#include <webp/encode.h>
#include <webp/mux.h>

namespace stickbridge {

static bool writeBytesToFile(const std::string& path, const uint8_t* data, size_t size) {
    std::ofstream out(path, std::ios::binary | std::ios::trunc);
    if (!out.is_open()) return false;
    out.write(reinterpret_cast<const char*>(data), static_cast<std::streamsize>(size));
    return out.good();
}

std::vector<uint8_t> resizeAspectFit(
    const uint8_t* srcRgba,
    int srcW,
    int srcH,
    int targetSize
) {
    const size_t outBytes = static_cast<size_t>(targetSize) * targetSize * 4;
    if (!srcRgba || srcW <= 0 || srcH <= 0 || targetSize <= 0) {
        return std::vector<uint8_t>(outBytes, 0);
    }

    // Fast path: already exact target dimensions (most Telegram stickers are 512x512)
    if (srcW == targetSize && srcH == targetSize) {
        return std::vector<uint8_t>(srcRgba, srcRgba + outBytes);
    }

    std::vector<uint8_t> dst(outBytes, 0);

    const double scale = std::min(
        static_cast<double>(targetSize) / static_cast<double>(srcW),
        static_cast<double>(targetSize) / static_cast<double>(srcH)
    );
    const int dstW = std::max(1, static_cast<int>(std::round(srcW * scale)));
    const int dstH = std::max(1, static_cast<int>(std::round(srcH * scale)));
    const int offsetX = (targetSize - dstW) / 2;
    const int offsetY = (targetSize - dstH) / 2;

    // 16.16 fixed-point bilinear resampling
    const int64_t stepX = (static_cast<int64_t>(srcW) << 16) / dstW;
    const int64_t stepY = (static_cast<int64_t>(srcH) << 16) / dstH;

    for (int y = 0; y < dstH; ++y) {
        const int64_t fyFull = y * stepY;
        const int y0 = std::min(static_cast<int>(fyFull >> 16), srcH - 1);
        const int y1 = std::min(y0 + 1, srcH - 1);
        const int wy = static_cast<int>((fyFull & 0xFFFF) >> 8); // 0..255
        const int iwy = 256 - wy;

        const uint8_t* row0 = srcRgba + static_cast<size_t>(y0) * srcW * 4;
        const uint8_t* row1 = srcRgba + static_cast<size_t>(y1) * srcW * 4;
        uint8_t* outRow = dst.data() + (static_cast<size_t>(offsetY + y) * targetSize + offsetX) * 4;

        for (int x = 0; x < dstW; ++x) {
            const int64_t fxFull = x * stepX;
            const int x0 = std::min(static_cast<int>(fxFull >> 16), srcW - 1);
            const int x1 = std::min(x0 + 1, srcW - 1);
            const int wx = static_cast<int>((fxFull & 0xFFFF) >> 8); // 0..255
            const int iwx = 256 - wx;

            const uint8_t* p00 = row0 + x0 * 4;
            const uint8_t* p10 = row0 + x1 * 4;
            const uint8_t* p01 = row1 + x0 * 4;
            const uint8_t* p11 = row1 + x1 * 4;

            const int w00 = (iwx * iwy) >> 8;
            const int w10 = (wx * iwy) >> 8;
            const int w01 = (iwx * wy) >> 8;
            const int w11 = (wx * wy) >> 8;

            const int a = (p00[3] * w00 + p10[3] * w10 + p01[3] * w01 + p11[3] * w11) >> 8;
            uint8_t* outPx = outRow + x * 4;
            if (a == 0) {
                outPx[0] = outPx[1] = outPx[2] = outPx[3] = 0;
            } else {
                const int r = (p00[0] * w00 + p10[0] * w10 + p01[0] * w01 + p11[0] * w11) >> 8;
                const int g = (p00[1] * w00 + p10[1] * w10 + p01[1] * w01 + p11[1] * w11) >> 8;
                const int b = (p00[2] * w00 + p10[2] * w10 + p01[2] * w01 + p11[2] * w11) >> 8;
                outPx[0] = static_cast<uint8_t>(std::min(255, r));
                outPx[1] = static_cast<uint8_t>(std::min(255, g));
                outPx[2] = static_cast<uint8_t>(std::min(255, b));
                outPx[3] = static_cast<uint8_t>(std::min(255, a));
            }
        }
    }

    return dst;
}

static bool encodeStaticOnce(
    const uint8_t* rgba,
    int width,
    int height,
    int quality,
    std::vector<uint8_t>& outBytes
) {
    WebPConfig config;
    if (!WebPConfigPreset(&config, WEBP_PRESET_ICON, static_cast<float>(quality))) {
        return false;
    }
    config.lossless = 0;
    config.alpha_quality = std::max(quality, 60);
    config.method = 3;
    config.thread_level = 1;
    if (!WebPValidateConfig(&config)) return false;

    WebPPicture pic;
    if (!WebPPictureInit(&pic)) return false;
    pic.use_argb = 1;
    pic.width = width;
    pic.height = height;

    if (!WebPPictureImportRGBA(&pic, rgba, width * 4)) {
        WebPPictureFree(&pic);
        return false;
    }

    WebPMemoryWriter writer;
    WebPMemoryWriterInit(&writer);
    pic.writer = WebPMemoryWrite;
    pic.custom_ptr = &writer;

    const int ok = WebPEncode(&config, &pic);
    if (ok) {
        outBytes.assign(writer.mem, writer.mem + writer.size);
    }
    WebPMemoryWriterClear(&writer);
    WebPPictureFree(&pic);
    return ok != 0;
}

ConversionResult encodeStaticWebpAdaptive(
    const uint8_t* rgba,
    int width,
    int height,
    const std::string& outputPath,
    int initialQuality,
    int minQuality,
    int64_t maxBytes
) {
    ConversionResult res;
    res.width = width;
    res.height = height;

    std::vector<uint8_t> encoded;
    int q = initialQuality;
    while (q >= minQuality) {
        encoded.clear();
        if (encodeStaticOnce(rgba, width, height, q, encoded) &&
            static_cast<int64_t>(encoded.size()) <= maxBytes) {
            if (!writeBytesToFile(outputPath, encoded.data(), encoded.size())) {
                res.errorMessage = "Failed to write output WebP file";
                return res;
            }
            res.success = true;
            res.sizeBytes = static_cast<int64_t>(encoded.size());
            return res;
        }
        q -= 15;
    }

    encoded.clear();
    if (encodeStaticOnce(rgba, width, height, std::max(10, minQuality - 10), encoded) &&
        static_cast<int64_t>(encoded.size()) <= maxBytes) {
        if (!writeBytesToFile(outputPath, encoded.data(), encoded.size())) {
            res.errorMessage = "Failed to write output WebP file";
            return res;
        }
        res.success = true;
        res.sizeBytes = static_cast<int64_t>(encoded.size());
        return res;
    }

    res.errorMessage = "Could not compress static WebP under " + std::to_string(maxBytes) + " bytes";
    return res;
}

static bool encodeAnimOnce(
    const std::vector<const RgbaFrame*>& frames,
    int64_t totalDurationMs,
    int quality,
    int method,
    std::vector<uint8_t>& outBytes
) {
    if (frames.empty()) return false;
    const int width = frames[0]->width;
    const int height = frames[0]->height;

    WebPAnimEncoderOptions encOpts;
    if (!WebPAnimEncoderOptionsInit(&encOpts)) return false;
    encOpts.anim_params.loop_count = 0;
    encOpts.minimize_size = 0; // Much faster than minimize_size=1, still compact with lossy WebP
    encOpts.allow_mixed = 0;

    WebPAnimEncoder* enc = WebPAnimEncoderNew(width, height, &encOpts);
    if (!enc) return false;

    WebPConfig config;
    if (!WebPConfigPreset(&config, WEBP_PRESET_DEFAULT, static_cast<float>(quality))) {
        WebPAnimEncoderDelete(enc);
        return false;
    }
    config.lossless = 0;
    config.alpha_quality = std::max(quality, 45);
    config.method = method;
    config.thread_level = 1;

    bool ok = true;
    int lastTs = -1;
    for (size_t i = 0; i < frames.size(); ++i) {
        const RgbaFrame* f = frames[i];
        WebPPicture pic;
        if (!WebPPictureInit(&pic)) {
            ok = false;
            break;
        }
        pic.use_argb = 1;
        pic.width = f->width;
        pic.height = f->height;
        if (!WebPPictureImportRGBA(&pic, f->rgba.data(), f->width * 4)) {
            WebPPictureFree(&pic);
            ok = false;
            break;
        }
        int ts = static_cast<int>(f->timestampMs);
        if (ts <= lastTs) ts = lastTs + 16;
        lastTs = ts;

        if (!WebPAnimEncoderAdd(enc, &pic, ts, &config)) {
            WebPPictureFree(&pic);
            ok = false;
            break;
        }
        WebPPictureFree(&pic);
    }

    if (ok) {
        int endTs = static_cast<int>(std::max<int64_t>(totalDurationMs, lastTs + 33));
        if (!WebPAnimEncoderAdd(enc, nullptr, endTs, nullptr)) {
            ok = false;
        }
    }

    WebPData webpData;
    WebPDataInit(&webpData);
    if (ok && WebPAnimEncoderAssemble(enc, &webpData)) {
        outBytes.assign(webpData.bytes, webpData.bytes + webpData.size);
    } else {
        ok = false;
    }

    WebPDataClear(&webpData);
    WebPAnimEncoderDelete(enc);
    return ok;
}

static std::vector<const RgbaFrame*> subsampleFrames(
    const std::vector<RgbaFrame>& allFrames,
    size_t step
) {
    std::vector<const RgbaFrame*> out;
    out.reserve((allFrames.size() + step - 1) / step);
    for (size_t i = 0; i < allFrames.size(); i += step) {
        out.push_back(&allFrames[i]);
    }
    return out;
}

ConversionResult encodeAnimatedWebpAdaptive(
    const std::vector<RgbaFrame>& frames,
    int64_t totalDurationMs,
    const std::string& outputPath,
    int initialQuality,
    int minQuality,
    int64_t maxBytes
) {
    ConversionResult res;
    if (frames.empty()) {
        res.errorMessage = "No animation frames to encode";
        return res;
    }

    res.width = frames[0].width;
    res.height = frames[0].height;
    res.durationMs = totalDurationMs;

    std::vector<uint8_t> encoded;
    auto fullPtrs = subsampleFrames(frames, 1);

    // Fast Pass 1: method=1, quality capped at 75 for animated stickers
    const int firstQ = std::min(initialQuality, 75);
    if (encodeAnimOnce(fullPtrs, totalDurationMs, firstQ, 1, encoded)) {
        const int64_t sz = static_cast<int64_t>(encoded.size());
        if (sz <= maxBytes) {
            if (!writeBytesToFile(outputPath, encoded.data(), encoded.size())) {
                res.errorMessage = "Failed to write animated WebP";
                return res;
            }
            res.success = true;
            res.sizeBytes = sz;
            return res;
        }

        // Fast Pass 2: if moderately over budget, lower quality directly; if far over, skip straight to subsampling
        if (sz <= maxBytes * 15 / 10) {
            encoded.clear();
            const int midQ = std::max(minQuality, firstQ - 30);
            if (encodeAnimOnce(fullPtrs, totalDurationMs, midQ, 2, encoded) &&
                static_cast<int64_t>(encoded.size()) <= maxBytes) {
                if (!writeBytesToFile(outputPath, encoded.data(), encoded.size())) {
                    res.errorMessage = "Failed to write animated WebP";
                    return res;
                }
                res.success = true;
                res.sizeBytes = static_cast<int64_t>(encoded.size());
                return res;
            }
        }
    }

    // Pass 3+: Subsample frames (every 2nd, 3rd, 4th) with fast method=2
    for (size_t step : {size_t(2), size_t(3), size_t(4)}) {
        if (frames.size() / step < 2) break;
        auto subPtrs = subsampleFrames(frames, step);
        for (int q : {std::max(minQuality, 40), 20}) {
            encoded.clear();
            if (encodeAnimOnce(subPtrs, totalDurationMs, q, 2, encoded) &&
                static_cast<int64_t>(encoded.size()) <= maxBytes) {
                if (!writeBytesToFile(outputPath, encoded.data(), encoded.size())) {
                    res.errorMessage = "Failed to write animated WebP";
                    return res;
                }
                res.success = true;
                res.sizeBytes = static_cast<int64_t>(encoded.size());
                return res;
            }
        }
    }

    res.errorMessage = "Could not compress animated WebP under " + std::to_string(maxBytes) + " bytes";
    return res;
}

bool generateTrayIconFromWebp(
    const std::string& inputWebpPath,
    const std::string& outputPath,
    int targetSize,
    int64_t maxBytes
) {
    std::ifstream in(inputWebpPath, std::ios::binary | std::ios::ate);
    if (!in.is_open()) return false;
    const auto size = in.tellg();
    if (size <= 0) return false;
    std::vector<uint8_t> raw(static_cast<size_t>(size));
    in.seekg(0);
    in.read(reinterpret_cast<char*>(raw.data()), size);

    WebPData webpData{raw.data(), raw.size()};
    WebPDemuxer* demux = WebPDemux(&webpData);
    if (!demux) return false;

    WebPIterator iter;
    bool decoded = false;
    int w = 0, h = 0;
    std::vector<uint8_t> rgba;

    if (WebPDemuxGetFrame(demux, 1, &iter)) {
        uint8_t* px = WebPDecodeRGBA(iter.fragment.bytes, iter.fragment.size, &w, &h);
        if (px) {
            rgba.assign(px, px + static_cast<size_t>(w) * h * 4);
            WebPFree(px);
            decoded = true;
        }
        WebPDemuxReleaseIterator(&iter);
    }
    WebPDemuxDelete(demux);

    if (!decoded) return false;
    auto resized = resizeAspectFit(rgba.data(), w, h, targetSize);
    auto res = encodeStaticWebpAdaptive(resized.data(), targetSize, targetSize, outputPath, 85, 30, maxBytes);
    return res.success;
}

} // namespace stickbridge
