<div align="center">

<img src="docs/logo.png" width="140" alt="TaroDive logo">

# TaroDive

**Control your Android phone by voice or text**

</div>

## Features

- Voice or typed commands, in English and Arabic
- Choice of providers: Gemini Live, OpenAI Realtime, OpenRouter, ChatGPT, DeepSeek, Gemini, Claude, Skydive and FreeLLMAPI
- Asks for confirmation before sensitive actions
- Floating pill that shows the assistant's state over any app
- White glass design, with a dark mode that follows your phone
- Home screen widget

## Requirements

- Android 11 or later
- An account or API key for your chosen provider, which may be paid. Claude needs a local bridge. FreeLLMAPI can connect to a local OpenAI-compatible server (default `http://localhost:3001/v1`) and defaults to model `auto`.

## Install

**[Download TaroDive.apk](https://github.com/ziadbend93-arch/TaroDive/releases/latest/download/TaroDive.apk)** or see the [latest release](https://github.com/ziadbend93-arch/TaroDive/releases/latest).

1. Download `TaroDive.apk` on your phone.
2. Open the file and allow installing from this source.
3. If an older test build is installed and the update fails, uninstall it first. This erases its settings and API keys.
4. Turn on the TaroDive Accessibility service.
5. Choose a provider and enter its details.

## Privacy

The Accessibility service lets the app read your screen and tap for you. During a session, your screen content and voice may be sent to the provider you choose. Don't use it on screens that show passwords or banking details.

## Source code

The Android project is in [`TaroDive-Android`](TaroDive-Android). Third-party notices are in [`NOTICE.md`](NOTICE.md).

## Credits

TaroDive is a derivative work based on PhoneDive.

Copyright (C) 2026 Omar Altamimi. Original author: [Omar Altamimi](https://omartamimi.com). Original repository: [PhoneDive](https://github.com/tamtom/phonedive).

PhoneDive attribution and the original in-app About credit are preserved under the additional terms in `LICENSE`.

PhoneDive's design was shaped by [Freefall](https://github.com/walidboulanouar/freefall), [Joyride](https://github.com/fundotinc/joyride), [Mobile Dive](https://github.com/PallavAg/mobile-dive) and [skydive-ios](https://github.com/JuanQuenga/skydive-ios).

Bundled components: [Silero VAD](https://github.com/snakers4/silero-vad), [openWakeWord](https://github.com/dscripka/openWakeWord) and [WebRTC](https://webrtc.org/).

## Windows Desktop preview

An early Windows desktop workspace is under development in [TaroDive-Desktop](TaroDive-Desktop/README.md). It uses a separately installed, pinned Freefall v0.6.0 Windows engine. The Android app remains unchanged. The Windows preview is not yet a complete desktop port and still needs testing on a real Windows PC.
