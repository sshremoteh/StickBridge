# StickBridge — Development Task Tracker

## Milestones

- [x] **Milestone 1 — Foundation**: Multi-module Gradle project (`app`, `core`, `domain`, `data`, `telegram`, `converter`, `whatsapp`, `presentation`, `native`), Kotlin 2.0.21, Jetpack Compose, Material 3, Hilt, Room, DataStore, Navigation, NDK r29/CMake setup.
- [x] **Milestone 2 — Telegram Integration**: URL parser, Telegram Bot API direct Ktor client (user-supplied `@BotFather` token, zero embedded secrets), streaming downloader with bounded concurrency & 429 retry, magic-byte `FormatDetector` (WebP, TGS, WebM VP9).
- [x] **Milestone 3 — Static Conversion**: Native `libwebp` decode/encode, 512x512 aspect-fit canvas normalization, premultiplied alpha preservation, adaptive <= 100 KB compression.
- [x] **Milestone 4 — TGS Conversion**: GZIP decompression + 2 MB bomb guard, Lottie JSON validation, `rlottie` frame rendering, `libwebp` `WebPAnimEncoder`, adaptive <= 500 KB compression.
- [x] **Milestone 5 — WebM Conversion**: Custom EBML/Matroska demuxer + `libvpx` VP9 decoding (including `BlockAdditional` alpha plane), timestamp preservation, 512x512 normalization, Animated WebP encoding.
- [x] **Milestone 6 — WhatsApp Integration**: `StickerContentProvider`, 96x96 tray icon generator, automatic 3–30 pack splitting, static/animated separation, `ENABLE_STICKER_PACK` intent (WhatsApp & WhatsApp Business).
- [x] **Milestone 7 — UI Completion & Background Work**: All 7 Compose screens (Home, Import, Sticker Preview, Conversion, WhatsApp Pack Preview, History, Settings) + WorkManager `ConvertPackWorker`.
- [x] **Milestone 8 — Optimization**: Bounded semaphore concurrency, streaming disk downloads, premultiplied alpha resampling, native memory cleanup.
- [x] **Milestone 9 — Release & Docs**: Unit tests (`:domain:test`, `:telegram:testDebugUnitTest`), Debug APK, Release APK, Release AAB, `ARCHITECTURE.md`, `CHANGELOG.md`, `docs/BUILD_AND_TELEGRAM.md`.
