<div align="center">

<img src="docs/logo.png" width="140" alt="TaroDive logo">

# TaroDive

**Control your Android phone by voice or text**

</div>

## Features

- 🎙️ Voice or typed commands, in English and Arabic
- 🤖 Choice of providers: Gemini Live, OpenAI Realtime, OpenRouter, ChatGPT, DeepSeek, Gemini, Claude and Skydive
- ✅ Asks for confirmation before sensitive actions
- 🔵 Floating pill that shows the assistant's state over any app
- 🌗 White glass design, with a dark mode that follows your phone
- 🧩 Home screen widget

## Requirements

- Android 11 or newer
- An account or API key for your chosen provider, which may be paid. Claude needs a local bridge.

## Install (test build)

1. Open the [build page](../../actions/workflows/build-apk.yml) and pick the latest successful run on `white-glass-cleanup`.
2. Download `TaroDive-debug-apk` under **Artifacts** and unzip it.
3. Install the `.apk` file.
4. Turn on the TaroDive Accessibility service.
5. Choose a provider and enter its details.

## Privacy

The Accessibility service lets the app read your screen and tap for you. During a session, your screen content and voice may be sent to the provider you choose. Don't use it on screens that show passwords or banking details.

## Source code

The latest code is on the [`white-glass-cleanup`](../../tree/white-glass-cleanup/TaroDive-Android) branch.

## Credits

TaroDive is based on [PhoneDive](https://github.com/tamtom/phonedive), whose design was shaped by [Freefall](https://github.com/walidboulanouar/freefall), [Joyride](https://github.com/fundotinc/joyride), [Mobile Dive](https://github.com/PallavAg/mobile-dive) and [skydive-ios](https://github.com/JuanQuenga/skydive-ios).

Bundled components: [Silero VAD](https://github.com/snakers4/silero-vad), [openWakeWord](https://github.com/dscripka/openWakeWord) and [WebRTC](https://webrtc.org/).
