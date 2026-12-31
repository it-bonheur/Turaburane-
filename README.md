# Turaburane

A social photo and video sharing app for Android featuring feeds, stories, explore discovery, reels, direct messages, voice & video calls, **Murabure**, and profiles.

> **Notice:** Turaburane is **closed-source / proprietary software**. This repository is used for distributing official Android APK releases only — source code is not published here.

---

## Latest Release

| Field | Value |
| --- | --- |
| **Version** | `1.22` (build `23`) |
| **File** | `Turaburane.apk` |
| **Size** | `26 MB` |
| **Android Requirement** | Android 7.0 (API 24) or newer |
| **Architecture** | `arm64-v8a`, `armeabi-v7a` |
| **SHA-256** | `a5ece079a606bb22626affd1261e0fe92ab5738ae2ae68c5fad97ff8b5ad4978` |

Download the latest APK from the **Releases** tab of this repository.

---

## Features

- **Updates Feed & Stories** — Dynamic feed sorting with pull-to-refresh, single-line stories, auto-play with synchronized mute/unmute, and automatic pause when scrolling away or leaving the app.
- **Reels & Playlists** — Vertical short-video experience, custom playlists on your profile, background **play-as-audio** mode with media notification controls, buffering indicators, and Picture-in-Picture (PiP) / floating window support.
- **Music on Posts & Reels** — Fast-loading music previews with options to add, change, or remove tracks when editing posts.
- **Re-ups** — Share posts you love to your followers with dedicated re-up notifications and activity filtering.
- **Chats & Calling** — Direct messaging with long-press thread actions, missed call cards with one-tap **Call back**, and dual-video calling with a draggable, tap-to-swap preview window.
- **Murabure** — Community spaces seamlessly integrated into the main navigation.
- **Profiles & Verification** — Manage personal details, password & security (including **Private account**), active sessions, account deletion, and verification badges.
- **Deep Links** — Open shared `turaburane.vercel.app` links directly in the app for `/post/[id]`, `/reel/[id]`, and `/profile/[username]`.
- **Adaptive Layout** — Tailored experience for phones, foldables, and tablets with a clean left-aligned sidebar on large screens.
- **Background Notifications & Calls** — Lightweight background sync delivers incoming messages, re-ups, and calls as device notifications.

---

## What's New in v1.22

- Pull-to-refresh on **Updates** now re-sorts dynamically to surface new and suggested posts.
- Video and audio auto-pause when leaving a post or reel; tapping a reel on Updates opens it directly in Reels.
- Re-ups now trigger both in-app and device notifications, with a dedicated **Re-ups** filter in Notifications.
- Chat message alerts stay as Android device notifications and are kept out of the in-app Notifications menu.
- Renamed **Groups** to **Murabure** and streamlined the large-screen sidebar and medium-screen rail.
- Added **Delete account** inside **Manage account** (with automatic data cleanup), moved **Private account** exclusively into **Password & security**, and removed the HD upload toggle (uploads are always HD).
- Added loading spinners and a full notification media player (Play/Pause, Mute/Unmute, Close) for Reels audio playback, plus overlay permission fallback for floating PiP.
- Added **Call back** buttons on missed call messages and dual User A / User B views in video calls.
- Added background sync service for reliable incoming notifications and calls.

---

## How to Install

1. Open the **Releases** tab of this repository on your Android device.
2. Download **`Turaburane.apk`** (26 MB).
3. Tap the downloaded APK file. If prompted, allow your browser or file manager to **Install unknown apps**.
4. Tap **Install**, then open **Turaburane** and sign in with your Google account.

### Verify Download Integrity (Optional)

Before installing, you can verify the APK checksum matches the SHA-256 hash listed above:

```bash
sha256sum Turaburane.apk
```

---

## License

Copyright © Turaburane. All rights reserved.  
Redistribution, modification, reverse engineering, or publication of source code without explicit permission is prohibited.
