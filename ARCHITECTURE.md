# StickBridge Architecture

## Overview
StickBridge is a 100% local, serverless Android application that converts public Telegram sticker packs (Static WebP, Animated TGS, Video WebM VP9) into WhatsApp-compatible sticker packs (Static WebP and Animated WebP) and imports them via the official WhatsApp ContentProvider contract.

## Module Structure
- `:domain` (pure Kotlin JVM): Domain models (`StickerPack`, `Sticker`, `StickerFormat`, `ConversionJob`, `WhatsAppPack`, `AppSettings`), repository interfaces, and business rules.
- `:core` (Android library): Coroutine dispatchers, `AppResult`, internal storage path manager, security validators (path traversal, decompression bomb limits), and logging.
- `:data` (Android library): Room database (`StickBridgeDatabase`, `StickerPackEntity`, `StickerEntity`, `ConversionEntity`), DataStore preferences (`SettingsDataStore`), and repository implementations.
- `:telegram` (Android library): Telegram URL parser, direct Ktor Bot API client (`https://api.telegram.org`, user-supplied Bot Token stored locally — zero embedded secrets), streaming file downloader with bounded concurrency and 429 rate-limit backoff, and magic-byte `FormatDetector`.
- `:converter` (Android library + JNI): Native C++ media pipeline (`native/`) using `libwebp`, `rlottie`, `libvpx`, and `zlib` behind `NativeMediaBridge` + adaptive compression orchestrator.
- `:whatsapp` (Android library): `StickerContentProvider` implementing the official `WhatsApp/stickers` contract, automatic 3–30 pack splitter with static/animated separation, 96x96 tray icon generator, and `ENABLE_STICKER_PACK` intent launcher for WhatsApp and WhatsApp Business.
- `:presentation` (Android library): Jetpack Compose Material 3 UI with Dynamic Color, Light/Dark/System themes, Navigation Compose, and 7 screens (Home, Import, Sticker Preview, Conversion, WhatsApp Pack Preview, History, Settings).
- `:app` (Android application): `StickBridgeApplication`, `MainActivity`, Hilt DI wiring, and WorkManager background workers (`ImportPackWorker`, `ConvertPackWorker`).
