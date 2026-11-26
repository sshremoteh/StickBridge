#include "webp_encoder_helper.h"

#include <fstream>
#include <vector>
#include <webp/decode.h>
#include <webp/demux.h>

namespace stickbridge {

ConversionResult convertStaticWebp(
    const std::string& inputPath,
    const std::string& outputPath,
    int initialQuality,
    int minQuality,
    int64_t maxBytes
) {
    ConversionResult res;
    std::ifstream in(inputPath, std::ios::binary | std::ios::ate);
    if (!in.is_open()) {
        res.errorMessage = "Cannot open input WebP file";
        return res;
    }
    const auto fileSize = in.tellg();
    if (fileSize <= 12 || fileSize > 20 * 1024 * 1024) {
        res.errorMessage = "Invalid or oversized WebP file";
        return res;
    }
    std::vector<uint8_t> raw(static_cast<size_t>(fileSize));
    in.seekg(0);
    in.read(reinterpret_cast<char*>(raw.data()), fileSize);

    WebPBitstreamFeatures features;
    if (WebPGetFeatures(raw.data(), raw.size(), &features) != VP8_STATUS_OK) {
        res.errorMessage = "Corrupted or invalid WebP bitstream";
        return res;
    }

    int srcW = 0, srcH = 0;
    uint8_t* decoded = nullptr;

    if (features.has_animation) {
        WebPData data{raw.data(), raw.size()};
        WebPDemuxer* demux = WebPDemux(&data);
        if (!demux) {
            res.errorMessage = "Failed to demux animated WebP";
            return res;
        }
        WebPIterator iter;
        if (WebPDemuxGetFrame(demux, 1, &iter)) {
            decoded = WebPDecodeRGBA(iter.fragment.bytes, iter.fragment.size, &srcW, &srcH);
            WebPDemuxReleaseIterator(&iter);
        }
        WebPDemuxDelete(demux);
    } else {
        decoded = WebPDecodeRGBA(raw.data(), raw.size(), &srcW, &srcH);
    }

    if (!decoded || srcW <= 0 || srcH <= 0) {
        if (decoded) WebPFree(decoded);
        res.errorMessage = "Failed to decode WebP pixels";
        return res;
    }

    auto normalized = resizeAspectFit(decoded, srcW, srcH, 512);
    WebPFree(decoded);

    return encodeStaticWebpAdaptive(
        normalized.data(),
        512,
        512,
        outputPath,
        initialQuality,
        minQuality,
        maxBytes
    );
}

} // namespace stickbridge
