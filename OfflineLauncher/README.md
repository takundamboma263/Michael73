# OfflineLauncher (Android)

Open common apps offline by voice or buttons: Phone, WhatsApp, Camera, YouTube, Contacts, TikTok.

## Build

- Java 17+ required
- Android SDK (API 34 recommended)

```
./gradlew assembleDebug
```

## Install

```
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Permissions
- Microphone for voice commands
- Battery optimization exemption is requested at first launch (optional)

## Voice commands
- "call", "phone"
- "whatsapp"
- "camera"
- "youtube"
- "contacts"
- "tiktok" / "tik tok"