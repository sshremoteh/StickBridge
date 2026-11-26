# Changelog

## [1.0.0] - 2026-11-25
### Added
- Initial multi-module Android project structure (`app`, `core`, `domain`, `data`, `telegram`, `converter`, `whatsapp`, `presentation`, `native`).
- Direct Telegram Bot API integration with user-supplied token, streaming downloads, rate-limit handling, and magic-byte format detection.
- Native C++ JNI conversion engine (`libwebp`, `rlottie`, `libvpx`, `zlib`) for Static WebP, Animated TGS, and Video WebM (including VP9 alpha `BlockAdditional`).
- WhatsApp `StickerContentProvider`, automatic pack splitting (3–30 stickers), tray icon generation, and `ENABLE_STICKER_PACK` intent support for WhatsApp and WhatsApp Business.
- Full Material 3 Jetpack Compose UI (7 screens) and WorkManager background execution.
