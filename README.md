# Rkey

Rkey is an Android keyboard based on the open-source FlorisBoard project. It adds optional Gemini writing help and private, on-device reply memory to a customizable keyboard.

## Features

- Customizable keyboard layouts, themes, emoji, and clipboard tools.
- Optional local reply memory with keyword search. Memory is off by default. When enabled, supported message text can be saved on the device when a message is sent or an input session ends. Password and email fields are skipped. You can search or clear saved memory in Rkey AI & Memory settings.
- Optional Gemini tools to improve grammar and clarity or draft a reply. Rkey encrypts the API key with Android Keystore. Text is sent to Google only when you choose an AI action; suggestions are shown for review.

## Build without Android Studio

Install JDK 21 and the Android SDK command-line tools, then install the required SDK packages:

```powershell
sdkmanager "platforms;android-37.0" "build-tools;37.0.0"
```

From the project directory, create a debug APK:

```powershell
.\build-rkey.ps1
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

For a signed release APK, set `RKEY_RELEASE_KEYSTORE_FILE`, `RKEY_RELEASE_STORE_PASSWORD`, `RKEY_RELEASE_KEY_ALIAS`, and `RKEY_RELEASE_KEY_PASSWORD`, then run:

```powershell
.\build-rkey.ps1 -Variant release
```

Keep the signing keystore outside the repository. Without those variables, the release APK is unsigned.

Rkey is based on FlorisBoard and includes its Apache License 2.0 notices.
