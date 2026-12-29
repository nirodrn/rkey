# Rkey

Rkey is an Android keyboard based on the open-source FlorisBoard project. It combines everyday keyboard input with optional, privacy-focused writing assistance and local reply memory.

## Features

- Android keyboard with customizable layouts, themes, emoji, and clipboard tools.
- Optional local reply memory with keyword search. Learning is off by default. When enabled, Rkey stores text from supported fields on this device when you send a message or leave an input session, skipping password, email, and fields that opt out. Saved memory can be searched or cleared from Rkey AI & Memory settings.
- Gemini writing tools for grammar and clarity fixes and reply drafts. The API key is encrypted with Android Keystore. Text is sent to Google only when the user taps an AI action, and suggestions are shown for review.

## Build from PowerShell

Android Studio is not required. Install JDK 21 and Android SDK command-line tools, then install Android SDK Platform 37.0 and Build Tools 37.0.0:

```powershell
sdkmanager "platforms;android-37.0" "build-tools;37.0.0"
```

Build the debug APK:

```powershell
.\build-rkey.ps1
```

The APK is created at `app/build/outputs/apk/debug/app-debug.apk`. Release builds need a signing key and signing configuration before distribution.

To create a signed release from PowerShell, set these environment variables in the current session and run `.\build-rkey.ps1 -Variant release`: `RKEY_RELEASE_KEYSTORE_FILE`, `RKEY_RELEASE_STORE_PASSWORD`, `RKEY_RELEASE_KEY_ALIAS`, and `RKEY_RELEASE_KEY_PASSWORD`. Keep the keystore outside the repository. The script verifies the signed APK before reporting its path. With these variables unset, the release build is unsigned.

Rkey is based on FlorisBoard and includes its Apache License 2.0 notices.
