#if defined(__ARM_NEON__)

#include "vdrawhelper.h"

#if !defined(__ANDROID__)
extern "C" void pixman_composite_src_n_8888_asm_neon(int32_t w, int32_t h,
                                                     uint32_t *dst,
                                                     int32_t   dst_stride,
                                                     uint32_t  src);

extern "C" void pixman_composite_over_n_8888_asm_neon(int32_t w, int32_t h,
                                                      uint32_t *dst,
                                                      int32_t   dst_stride,
                                                      uint32_t  src);
#endif

void memfill32(uint32_t *dest, uint32_t value, int length)
{
#if defined(__ANDROID__)
    for (int i = 0; i < length; ++i) dest[i] = value;
#else
    pixman_composite_src_n_8888_asm_neon(length, 1, dest, length, value);
#endif
}

static void color_SourceOver(uint32_t *dest, int length,
                                      uint32_t color,
                                     uint32_t const_alpha)
{
    if (const_alpha != 255) color = BYTE_MUL(color, const_alpha);
#if defined(__ANDROID__)
    int ialpha = 255 - vAlpha(color);
    for (int i = 0; i < length; ++i) {
        dest[i] = color + BYTE_MUL(dest[i], ialpha);
    }
#else
    pixman_composite_over_n_8888_asm_neon(length, 1, dest, length, color);
#endif
}

void RenderFuncTable::neon()
{
    updateColor(BlendMode::Src , color_SourceOver);
}
#endif
