#include "webm_demuxer.h"

#include <algorithm>
#include <cstring>
#include <fstream>

namespace stickbridge {

namespace {

// EBML Element IDs
constexpr uint32_t ID_EBML = 0x1A45DFA3;
constexpr uint32_t ID_DOC_TYPE = 0x4282;
constexpr uint32_t ID_SEGMENT = 0x18538067;
constexpr uint32_t ID_INFO = 0x1549A966;
constexpr uint32_t ID_TIMECODE_SCALE = 0x2AD7B1;
constexpr uint32_t ID_DURATION = 0x4489;
constexpr uint32_t ID_TRACKS = 0x1654AE6B;
constexpr uint32_t ID_TRACK_ENTRY = 0xAE;
constexpr uint32_t ID_TRACK_NUMBER = 0xD7;
constexpr uint32_t ID_TRACK_TYPE = 0x83;
constexpr uint32_t ID_CODEC_ID = 0x86;
constexpr uint32_t ID_VIDEO = 0xE0;
constexpr uint32_t ID_PIXEL_WIDTH = 0xB0;
constexpr uint32_t ID_PIXEL_HEIGHT = 0xBA;
constexpr uint32_t ID_ALPHA_MODE = 0x53C0;
constexpr uint32_t ID_CLUSTER = 0x1F43B675;
constexpr uint32_t ID_CLUSTER_TIMECODE = 0xE7;
constexpr uint32_t ID_SIMPLE_BLOCK = 0xA3;
constexpr uint32_t ID_BLOCK_GROUP = 0xA0;
constexpr uint32_t ID_BLOCK = 0xA1;
constexpr uint32_t ID_BLOCK_ADDITIONS = 0x75A1;
constexpr uint32_t ID_BLOCK_MORE = 0xA6;
constexpr uint32_t ID_BLOCK_ADD_ID = 0xEE;
constexpr uint32_t ID_BLOCK_ADDITIONAL = 0xA5;

class ByteReader {
public:
    ByteReader(const uint8_t* data, size_t size) : data_(data), size_(size) {}

    size_t pos() const { return pos_; }
    size_t remaining() const { return size_ - pos_; }
    bool eof() const { return pos_ >= size_; }

    bool readVintId(uint32_t& id) {
        if (pos_ >= size_) return false;
        uint8_t first = data_[pos_];
        int len = 0;
        uint8_t mask = 0x80;
        while (len < 4 && (first & mask) == 0) {
            mask >>= 1;
            ++len;
        }
        if (len >= 4 || pos_ + len + 1 > size_) return false;
        uint32_t val = 0;
        for (int i = 0; i <= len; ++i) {
            val = (val << 8) | data_[pos_ + i];
        }
        pos_ += len + 1;
        id = val;
        return true;
    }

    bool readVintSize(uint64_t& outSize, bool* isUnknown = nullptr) {
        if (pos_ >= size_) return false;
        uint8_t first = data_[pos_];
        int len = 0;
        uint8_t mask = 0x80;
        while (len < 8 && (first & mask) == 0) {
            mask >>= 1;
            ++len;
        }
        if (len >= 8 || pos_ + len + 1 > size_) return false;
        uint64_t val = first & (mask - 1);
        uint64_t allOnes = mask - 1;
        for (int i = 1; i <= len; ++i) {
            val = (val << 8) | data_[pos_ + i];
            allOnes = (allOnes << 8) | 0xFF;
        }
        pos_ += len + 1;
        if (isUnknown) *isUnknown = (val == allOnes);
        outSize = val;
        return true;
    }

    uint64_t readUInt(size_t len) {
        uint64_t val = 0;
        for (size_t i = 0; i < len && pos_ < size_; ++i) {
            val = (val << 8) | data_[pos_++];
        }
        return val;
    }

    double readFloat(size_t len) {
        if (len == 4 && pos_ + 4 <= size_) {
            uint32_t u = static_cast<uint32_t>(readUInt(4));
            float f = 0;
            std::memcpy(&f, &u, 4);
            return static_cast<double>(f);
        }
        if (len == 8 && pos_ + 8 <= size_) {
            uint64_t u = readUInt(8);
            double d = 0;
            std::memcpy(&d, &u, 8);
            return d;
        }
        pos_ = std::min(size_, pos_ + len);
        return 0.0;
    }

    std::string readString(size_t len) {
        const size_t avail = std::min(len, remaining());
        std::string s(reinterpret_cast<const char*>(data_ + pos_), avail);
        pos_ += avail;
        while (!s.empty() && s.back() == '\0') s.pop_back();
        return s;
    }

    const uint8_t* ptr() const { return data_ + pos_; }
    void skip(size_t len) { pos_ = std::min(size_, pos_ + len); }

private:
    const uint8_t* data_;
    size_t size_;
    size_t pos_ = 0;
};

void parseBlockHeader(const uint8_t* data, size_t size, uint64_t& trackNum, int16_t& relTime, size_t& payloadOffset) {
    ByteReader r(data, size);
    uint64_t tn = 0;
    r.readVintSize(tn);
    trackNum = tn;
    if (r.remaining() >= 3) {
        const uint8_t* p = r.ptr();
        relTime = static_cast<int16_t>((static_cast<uint16_t>(p[0]) << 8) | p[1]);
        r.skip(3); // 2 bytes timecode + 1 byte flags
    }
    payloadOffset = r.pos();
}

} // namespace

bool demuxWebmVp9(const std::string& filePath, WebmVideoTrack& outTrack, std::string& outError) {
    std::ifstream in(filePath, std::ios::binary | std::ios::ate);
    if (!in.is_open()) {
        outError = "Cannot open WebM file";
        return false;
    }
    const auto fileSize = in.tellg();
    if (fileSize <= 12 || fileSize > 32 * 1024 * 1024) {
        outError = "Invalid or oversized WebM file";
        return false;
    }
    std::vector<uint8_t> buffer(static_cast<size_t>(fileSize));
    in.seekg(0);
    in.read(reinterpret_cast<char*>(buffer.data()), fileSize);

    ByteReader root(buffer.data(), buffer.size());
    uint32_t id = 0;
    uint64_t size = 0;
    bool unknownSize = false;

    if (!root.readVintId(id) || id != ID_EBML || !root.readVintSize(size)) {
        outError = "Not a valid EBML/WebM file";
        return false;
    }

    const size_t ebmlEnd = std::min(buffer.size(), root.pos() + static_cast<size_t>(size));
    std::string docType;
    while (root.pos() < ebmlEnd) {
        uint32_t subId = 0;
        uint64_t subSize = 0;
        if (!root.readVintId(subId) || !root.readVintSize(subSize)) break;
        if (subId == ID_DOC_TYPE) {
            docType = root.readString(static_cast<size_t>(subSize));
        } else {
            root.skip(static_cast<size_t>(subSize));
        }
    }
    if (docType != "webm") {
        outError = "Unsupported EBML DocType: " + docType;
        return false;
    }

    uint64_t timecodeScaleNs = 1000000ULL;
    double rawDuration = 0.0;
    bool foundVideoTrack = false;

    while (!root.eof()) {
        if (!root.readVintId(id) || !root.readVintSize(size, &unknownSize)) break;
        const size_t segEnd = unknownSize ? buffer.size() : std::min(buffer.size(), root.pos() + static_cast<size_t>(size));
        if (id != ID_SEGMENT) {
            root.skip(static_cast<size_t>(size));
            continue;
        }

        while (root.pos() < segEnd) {
            uint32_t segChildId = 0;
            uint64_t segChildSize = 0;
            bool childUnknown = false;
            if (!root.readVintId(segChildId) || !root.readVintSize(segChildSize, &childUnknown)) break;
            const size_t childEnd = childUnknown ? segEnd : std::min(segEnd, root.pos() + static_cast<size_t>(segChildSize));

            if (segChildId == ID_INFO) {
                while (root.pos() < childEnd) {
                    uint32_t infoId = 0;
                    uint64_t infoSize = 0;
                    if (!root.readVintId(infoId) || !root.readVintSize(infoSize)) break;
                    if (infoId == ID_TIMECODE_SCALE) {
                        timecodeScaleNs = root.readUInt(static_cast<size_t>(infoSize));
                    } else if (infoId == ID_DURATION) {
                        rawDuration = root.readFloat(static_cast<size_t>(infoSize));
                    } else {
                        root.skip(static_cast<size_t>(infoSize));
                    }
                }
            } else if (segChildId == ID_TRACKS) {
                while (root.pos() < childEnd) {
                    uint32_t trId = 0;
                    uint64_t trSize = 0;
                    if (!root.readVintId(trId) || !root.readVintSize(trSize)) break;
                    const size_t trEnd = std::min(childEnd, root.pos() + static_cast<size_t>(trSize));
                    if (trId == ID_TRACK_ENTRY) {
                        uint64_t trackNum = 0;
                        uint64_t trackType = 0;
                        std::string codec;
                        int w = 0, h = 0;
                        bool alpha = false;
                        while (root.pos() < trEnd) {
                            uint32_t fId = 0;
                            uint64_t fSize = 0;
                            if (!root.readVintId(fId) || !root.readVintSize(fSize)) break;
                            const size_t fEnd = std::min(trEnd, root.pos() + static_cast<size_t>(fSize));
                            if (fId == ID_TRACK_NUMBER) trackNum = root.readUInt(static_cast<size_t>(fSize));
                            else if (fId == ID_TRACK_TYPE) trackType = root.readUInt(static_cast<size_t>(fSize));
                            else if (fId == ID_CODEC_ID) codec = root.readString(static_cast<size_t>(fSize));
                            else if (fId == ID_VIDEO) {
                                while (root.pos() < fEnd) {
                                    uint32_t vId = 0;
                                    uint64_t vSize = 0;
                                    if (!root.readVintId(vId) || !root.readVintSize(vSize)) break;
                                    if (vId == ID_PIXEL_WIDTH) w = static_cast<int>(root.readUInt(static_cast<size_t>(vSize)));
                                    else if (vId == ID_PIXEL_HEIGHT) h = static_cast<int>(root.readUInt(static_cast<size_t>(vSize)));
                                    else if (vId == ID_ALPHA_MODE) alpha = root.readUInt(static_cast<size_t>(vSize)) == 1;
                                    else root.skip(static_cast<size_t>(vSize));
                                }
                            } else {
                                root.skip(static_cast<size_t>(fSize));
                            }
                        }
                        if (trackType == 1 && codec == "V_VP9" && !foundVideoTrack) {
                            outTrack.trackNumber = trackNum;
                            outTrack.codecId = codec;
                            outTrack.width = w;
                            outTrack.height = h;
                            outTrack.hasAlphaMode = alpha;
                            foundVideoTrack = true;
                        }
                    } else {
                        root.skip(static_cast<size_t>(trSize));
                    }
                }
            } else if (segChildId == ID_CLUSTER) {
                uint64_t clusterTime = 0;
                while (root.pos() < childEnd) {
                    uint32_t clId = 0;
                    uint64_t clSize = 0;
                    if (!root.readVintId(clId) || !root.readVintSize(clSize)) break;
                    const size_t clEnd = std::min(childEnd, root.pos() + static_cast<size_t>(clSize));

                    if (clId == ID_CLUSTER_TIMECODE) {
                        clusterTime = root.readUInt(static_cast<size_t>(clSize));
                    } else if (clId == ID_SIMPLE_BLOCK && foundVideoTrack) {
                        uint64_t tn = 0;
                        int16_t rel = 0;
                        size_t offset = 0;
                        parseBlockHeader(root.ptr(), clEnd - root.pos(), tn, rel, offset);
                        if (tn == outTrack.trackNumber && offset < clEnd - root.pos()) {
                            WebmPacket pkt;
                            const int64_t tc = static_cast<int64_t>(clusterTime) + rel;
                            pkt.timestampMs = (tc * static_cast<int64_t>(timecodeScaleNs)) / 1000000LL;
                            const uint8_t* payload = root.ptr() + offset;
                            const size_t payloadLen = (clEnd - root.pos()) - offset;
                            pkt.colorData.assign(payload, payload + payloadLen);
                            outTrack.packets.push_back(std::move(pkt));
                        }
                        root.skip(clEnd - root.pos());
                    } else if (clId == ID_BLOCK_GROUP && foundVideoTrack) {
                        WebmPacket pkt;
                        bool hasVideoBlock = false;
                        while (root.pos() < clEnd) {
                            uint32_t bgId = 0;
                            uint64_t bgSize = 0;
                            if (!root.readVintId(bgId) || !root.readVintSize(bgSize)) break;
                            const size_t bgEnd = std::min(clEnd, root.pos() + static_cast<size_t>(bgSize));
                            if (bgId == ID_BLOCK) {
                                uint64_t tn = 0;
                                int16_t rel = 0;
                                size_t offset = 0;
                                parseBlockHeader(root.ptr(), bgEnd - root.pos(), tn, rel, offset);
                                if (tn == outTrack.trackNumber && offset < bgEnd - root.pos()) {
                                    hasVideoBlock = true;
                                    const int64_t tc = static_cast<int64_t>(clusterTime) + rel;
                                    pkt.timestampMs = (tc * static_cast<int64_t>(timecodeScaleNs)) / 1000000LL;
                                    const uint8_t* payload = root.ptr() + offset;
                                    const size_t payloadLen = (bgEnd - root.pos()) - offset;
                                    pkt.colorData.assign(payload, payload + payloadLen);
                                }
                                root.skip(bgEnd - root.pos());
                            } else if (bgId == ID_BLOCK_ADDITIONS) {
                                while (root.pos() < bgEnd) {
                                    uint32_t baId = 0;
                                    uint64_t baSize = 0;
                                    if (!root.readVintId(baId) || !root.readVintSize(baSize)) break;
                                    const size_t baEnd = std::min(bgEnd, root.pos() + static_cast<size_t>(baSize));
                                    if (baId == ID_BLOCK_MORE) {
                                        uint64_t addId = 1;
                                        while (root.pos() < baEnd) {
                                            uint32_t bmId = 0;
                                            uint64_t bmSize = 0;
                                            if (!root.readVintId(bmId) || !root.readVintSize(bmSize)) break;
                                            const size_t bmEnd = std::min(baEnd, root.pos() + static_cast<size_t>(bmSize));
                                            if (bmId == ID_BLOCK_ADD_ID) {
                                                addId = root.readUInt(static_cast<size_t>(bmSize));
                                            } else if (bmId == ID_BLOCK_ADDITIONAL && addId == 1) {
                                                pkt.alphaData.assign(root.ptr(), root.ptr() + (bmEnd - root.pos()));
                                                root.skip(bmEnd - root.pos());
                                            } else {
                                                root.skip(bmEnd - root.pos());
                                            }
                                        }
                                    } else {
                                        root.skip(baEnd - root.pos());
                                    }
                                }
                            } else {
                                root.skip(bgEnd - root.pos());
                            }
                        }
                        if (hasVideoBlock) {
                            outTrack.packets.push_back(std::move(pkt));
                        }
                    } else {
                        root.skip(clEnd - root.pos());
                    }
                }
            } else {
                root.skip(childEnd - root.pos());
            }
        }
    }

    if (!foundVideoTrack || outTrack.packets.empty()) {
        outError = "No VP9 video track or frames found in WebM";
        return false;
    }

    if (rawDuration > 0.0) {
        outTrack.durationMs = static_cast<int64_t>((rawDuration * timecodeScaleNs) / 1000000.0);
    } else {
        outTrack.durationMs = outTrack.packets.back().timestampMs + 33;
    }
    return true;
}

} // namespace stickbridge
