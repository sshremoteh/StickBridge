#pragma once

#include <cstdint>
#include <string>
#include <vector>

namespace stickbridge {

struct ConversionResult {
    bool success = false;
    int width = 0;
    int height = 0;
    int64_t durationMs = 0;
    int64_t sizeBytes = 0;
    std::string errorMessage;
};

struct RgbaFrame {
    std::vector<uint8_t> rgba; // width * height * 4
    int width = 512;
    int height = 512;
    int64_t timestampMs = 0;
};

// Resizes srcRgba (srcW x srcH) into a 512x512 RGBA canvas with aspect-fit centering and transparent padding.
std::vector<uint8_t> resizeAspectFit(
    const uint8_t* srcRgba,
    int srcW,
    int srcH,
    int targetSize = 512
);

// Encodes a single 512x512 RGBA frame to static WebP, adaptively reducing quality to fit maxBytes.
ConversionResult encodeStaticWebpAdaptive(
    const uint8_t* rgba,
    int width,
    int height,
    const std::string& outputPath,
    int initialQuality,
    int minQuality,
    int64_t maxBytes
);

// Encodes a sequence of 512x512 RGBA frames to animated WebP, adaptively optimizing quality/fps to fit maxBytes.
ConversionResult encodeAnimatedWebpAdaptive(
    const std::vector<RgbaFrame>& frames,
    int64_t totalDurationMs,
    const std::string& outputPath,
    int initialQuality,
    int minQuality,
    int64_t maxBytes
);

// Generates a 96x96 WebP tray icon from an input WebP (static or animated first frame).
bool generateTrayIconFromWebp(
    const std::string& inputWebpPath,
    const std::string& outputPath,
    int targetSize,
    int64_t maxBytes
);

} // namespace stickbridge
