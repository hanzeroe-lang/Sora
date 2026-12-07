<p align="center">
  <img src="Banner.png" alt="Sora '26 — your music, beautifully organised" width="100%">
</p>

# 🎧 Sora

<p align="center">
  <strong>A polished Android music player built for beautiful artwork, smart playback, and lyrics that actually keep up.</strong>
</p>

<p align="center">
  <a href="https://github.com/hanzeroe-lang/Sora/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/hanzeroe-lang/Sora?label=release&color=FA243C"></a>
  <img alt="Platform" src="https://img.shields.io/badge/platform-Android-3DDC84">
  <img alt="License" src="https://img.shields.io/badge/license-GPL--3.0-lightgrey">
  <img alt="Built with" src="https://img.shields.io/badge/built%20with-Kotlin%20%2B%20Compose-7856FF">
</p>

> **Sora** is the continuation of the Kisetsu Pro project. Same engine, new name, sharper look.

---

## 📑 Contents

- [✨ Why Sora](#-why-sora)
- [🎵 Playback & audio](#-playback--audio)
- [📝 Lyrics](#-lyrics)
- [🎨 Interface & customisation](#-interface--customisation)
- [📚 Library & discovery](#-library--discovery)
- [🔌 Sources & integrations](#-sources--integrations)
- [📲 Install & updates](#-install--updates)
- [🔧 Build from source](#-build-from-source)
- [📦 Release naming](#-release-naming)
- [📖 Documentation](#-documentation)
- [🙏 Credits & license](#-credits--license)

---

## ✨ Why Sora

- 🎨 **Artwork-first design** — full-screen cover art by default, with fading edges that melt into the page.
- 🪟 **Glass, not plastic** — liquid-glass navigation, frosted menus, progressive blur, and refined motion.
- 🧠 **Actually smart mixing** — on-device audio analysis plans transitions instead of guessing.
- 📝 **Lyrics everywhere** — synced lines, translations, karaoke animation, and shareable lyric cards.
- ⚡ **Fast iteration** — signed releases straight from GitHub, with in-app updates.

---

## 🎵 Playback & audio

- 🔀 **Automix / Smart Mix** — analyses BPM, envelope and phrase structure, then plans loops, tempo ramps, bass swaps and filter sweeps between tracks.
- 🎚️ **Crossfade & gapless playback** — choose your overlap, or let Automix pick it from the music.
- 🎛️ **Equalizer & sound shaping** — in-app EQ plus loudness normalisation, with Android's system EQ applied afterwards if you use both.
- 🔊 **Bit-perfect USB DAC output** — sends the track to the DAC unchanged, bypassing EQ, normalisation, crossfade, Automix, playback speed and app volume. Direct DAC volume control on any Android version.
- 🌐 **Quality ceilings** — independent streaming caps for Wi‑Fi and mobile data, plus a temporary overall cap when you need it.
- 📥 **Downloads & offline playback** — keep tracks on the device and play them without a connection.
- 📁 **Local files** — play music already on your phone, including from shared folders.
- ⏱️ **Sleep timer with fade-out, playback speed, queue & radio flows** — the everyday controls, all in one player.
- 🏷️ **Best Part** — jump straight to the moment that matters.
- 📊 **Stats for nerds** — see what the player is actually decoding.
- 🎧 **Listen Together** — sync a listening session with friends through a party code.

---

## 📝 Lyrics

- 🎤 **Synced lyrics** with an active-line focus that follows the song.
- 🌍 **Translation & romanisation** — see lyrics in another language or script, with timing projected across lines.
- ✨ **Karaoke-style animated lyrics** with configurable blur on unfocused lines.
- 🖼️ **Share lyrics as an image or video**, with optional Sora branding and your own style choices.
- 📝 **Multiple lyric providers** with a configurable source order and manual offset.
- 🔎 **Lyrics preview** on the player and mini player, toggleable in Settings.

---

## 🎨 Interface & customisation

- 🖼️ **Full-screen artwork** for playlists and albums, on by default.
- ❤️ **Liked Songs** with its own heart artwork and full-bleed cover fade.
- 🫧 **Liquid glass navigation bar** with a floating, foldable pill and a docked mini player.
- 🎛️ **Fine-grained look controls**:
  - ⚪ **Pure white player glyphs** — all player icons and controls in solid white, ignoring artwork tint.
  - 🍎 **iOS 18 action buttons** — grey circular backings, smaller glyphs, star likes and a vertical three-dot menu.
  - 🌫️ **Reduce dynamic blur** and **reduce animation** for a flatter, calmer UI.
  - 🎨 **Player themes**, custom fonts, an app-icon picker, and a reset-UI-settings shortcut.
- 🌐 **18+ interface languages**, with translated strings maintained across every locale.
- 🧩 **Home-screen widgets** in 2×2, 4×2 and 4×1 sizes.
- 📐 **Flat slider playheads** — no knob, just a clean edge while you scrub or set volume.
- 🌙 **True light/dark theming** with a mini player that switches its ink with the theme.
- 🎉 **Wrapped / Sora Replay** — a year-in-review story built from your listening history.
- 📱 **Landscape player** with the same controls and artwork treatment.
- ⌚ **Wear OS companion** support in the codebase for watch control and installation.

---

## 📚 Library & discovery

- 🏠 **Home** with a personal greeting, recent listening, moods and genres.
- 🔍 **Search** with suggestions, recent searches and source-aware results.
- 🎶 **Library** with playlists, albums, artists, Liked Music and downloaded tracks.
- 📻 **Queue, radio and next-up flows** that stay out of the way.
- 🏆 **Replay stats** and on-device listening counts.
- 🗂️ **Playlist management** — create, reorder and organise your music.

---

## 🔌 Sources & integrations

- ▶️ **YouTube / YouTube Music** with multi-account and Brand-profile switching, plus a configurable source priority — higher-quality sources can replace a recording.
- 🧩 **Addon servers** — point Sora at your own or a shared addon manifest for search and streaming.
- ☁️ **WebDAV / SMB** — connect a Nextcloud music folder, NAS or Windows share.
- 🅰️ **Last.fm / ListenBrainz scrobbling** (connections are saved; the scrobbling UI is paused for this release).
- 🎨 **Spotify Canvas** — animated artwork where available, with controls to manage data use.
- 📼 **Cast** support for external speakers and TVs.
- 🎮 **Discord sign-in & rich presence**, with configurable activity/status.
- ☁️ **Google Drive backup** using your own account.
- 🤝 **Listen Together** with an official or self-hosted party server.
- 🧠 **On-device ONNX models** for beat/music analysis, downloaded from this repo's releases.

---

## 📲 Install & updates

Grab the latest signed APK from **[GitHub Releases](https://github.com/hanzeroe-lang/Sora/releases/latest)**:

| Asset | What it is |
| --- | --- |
| `kisetsu-<version>-universal.apk` | Works on all supported Android devices |
| `kisetsu-<version>-arm64-v8a.apk` | Smaller, 64-bit-only build |
| `model_beat_this_final0_q8.onnx` | Beat-analysis model |
| `model_vocals_umxhq_int8.onnx` | Vocal-analysis model |

🔄 **In-app updates** check `https://api.github.com/repos/hanzeroe-lang/Sora/releases/latest`. Install once from this repo and future releases arrive through the app.

> ℹ️ The models are attached to each release rather than bundled into the APK, so downloads stay smaller.

---

## 🔧 Build from source

### Requirements

- ☕ JDK 21
- 🧱 Android SDK + Android Studio
- 🧵 Gradle wrapper (included)

### Release build (mobile only)

```powershell
$env:JAVA_HOME="C:\Program Files\Microsoft\jdk-21.0.13.21-hotspot"
$env:Path="$env:JAVA_HOME\bin;$env:Path"
.\gradlew.bat :app:assembleProdRelease "-Pkisetsu.bundleWear=false" --no-daemon
```

APKs land in `app/build/outputs/apk/prod/release/`.

💡 `-Pkisetsu.bundleWear=false` skips the watch-app bundle for a phone-only build.

### Flavours

| Flavour | Application ID | App name |
| --- | --- | --- |
| `prod` | `com.kisetsu.pro` | Sora |
| `dev` | `com.kisetsu.pro.dev` | Sora Dev |

---

## 📦 Release naming

- 🏷️ Tag: `kisetsu-v<version>`
- 📱 APKs: `kisetsu-<version>-universal.apk`, `kisetsu-<version>-arm64-v8a.apk`
- 🧠 Models: `model_beat_this_final0_q8.onnx`, `model_vocals_umxhq_int8.onnx`

---

## 📖 Documentation

- 📄 [Additional notes](ADDITIONAL.md)
- 🤝 [Contributing](CONTRIBUTING.md)
- 🧾 [Maintainers](MAINTAINERS.md)
- 📜 [Code of conduct](CODE_OF_CONDUCT.md)
- 📖 [Lyrics translation pipeline](docs/LYRICS_TRANSLATION.md)
- 🖥️ [Backend / Listen Together server](backend/README.md)

---

## 🙏 Credits & license

Sora builds on the open-source music app ecosystem, including **BitChord** and **Metrolist**, and on the wider Android/Compose community. Please respect upstream licences and attribution when redistributing.

Licensed under **GPL-3.0** — see [LICENSE](LICENSE).

<p align="center">Made for people who actually look at their album art. 🎶</p>
