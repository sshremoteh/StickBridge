#pragma once

#include <cstdint>
#include <string>
#include <vector>

namespace stickbridge {

struct WebmPacket {
    int64_t timestampMs = 0;
    std::vector<uint8_t> colorData;
    std::vector<uint8_t> alphaData; // Optional VP9 alpha plane from Matroska BlockAdditional (ID=1)
};

struct WebmVideoTrack {
    uint64_t trackNumber = 1;
    int width = 0;
    int height = 0;
    bool hasAlphaMode = false;
    std::string codecId;
    int64_t durationMs = 0;
    std::vector<WebmPacket> packets;
};

bool demuxWebmVp9(const std::string& filePath, WebmVideoTrack& outTrack, std::string& outError);

} // namespace stickbridge
