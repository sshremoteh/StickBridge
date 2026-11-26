# StickBridge — Build, Integration & License Documentation

## Build Instructions

### Prerequisites
- JDK 21 (`JAVA_HOME=/usr/lib/jvm/java-21-openjdk-arm64`)
- Android SDK Platform 34 (`sdk.dir=/opt/android-sdk`)
- Android NDK r29 (`ndkPath=/opt/android-sdk/ndk/android-ndk-r29`)
- Prebuilt `libvpx.a` (`native/build_libvpx.sh`)

### Build Commands
```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-arm64
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew assembleRelease
./gradlew bundleRelease
```

### Output Artifacts
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Release APK: `app/build/outputs/apk/release/app-release.apk`
- Release AAB: `app/build/outputs/bundle/release/app-release.aab`

## Telegram Integration Analysis
- `https://t.me/addstickers/<PackName>` is a web redirect to `tg://addstickers?set=<PackName>` and does not expose sticker metadata or file URLs.
- Telegram's official MTProto (`messages.getStickerSet`) and Bot API (`getStickerSet`, `getFile`) both require authentication. Unauthenticated MTProto sessions receive `AUTH_KEY_UNREGISTERED`.
- StickBridge uses the official Telegram Bot API directly (`https://api.telegram.org`) with a user-supplied `@BotFather` token stored locally in Jetpack DataStore. No bot token or API secret is embedded in the APK, and no backend proxy is used.

## Third-Party Native Libraries & Licenses
- **libwebp** (v1.4.0) — BSD-3-Clause
- **rlottie** (Samsung) — MIT
- **libvpx** (v1.14.1) — BSD-3-Clause
- **zlib** (Android NDK sysroot) — zlib License
