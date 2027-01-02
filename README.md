<div align="center">

<img src="docs/1798890641674.jpg" width="100%" alt="TaroDive promotional banner">

<img src="docs/logo.png" width="150" alt="TaroDive logo">

# TaroDive

### Your Android AI Agent. Voice, Text, and On-Screen Interaction.

An open-source Android assistant that lets you interact with your phone using natural language. Give it a voice or text instruction, and let it help you carry out tasks across your apps.

[**Download Latest Release**](https://github.com/ziadbend93-arch/TaroDive/releases/latest) · [Source Code](https://github.com/ziadbend93-arch/TaroDive) · [Report an Issue](https://github.com/ziadbend93-arch/TaroDive/issues)

</div>

---

## What is TaroDive?

TaroDive is an AI-powered Android agent designed to make phone interaction more natural.

Instead of navigating every screen manually, you can describe what you want to do in plain language. TaroDive uses your selected AI provider and Android's Accessibility capabilities to interact with the device.

It supports both voice and text input, giving you flexibility in how you control your phone.

## Features

### Natural Interaction
- **Voice Commands** — Give instructions using your voice.
- **Text Commands** — Type instructions when speaking isn't convenient.
- **Multilingual Interaction** — Supports English and Arabic.
- **Multiple AI Providers** — Choose the provider that fits your setup.

### Android Interaction
- **Accessibility Integration** — Allows the agent to interact with supported Android interfaces.
- **Floating Assistant** — A floating pill displays the assistant's current state over other apps.
- **Sensitive Action Confirmation** — Requests confirmation before sensitive actions.
- **Home Screen Widget** — Access TaroDive from your home screen.

### Interface
- **Glass-Inspired Design** — A clean white glass visual style.
- **Dark Mode** — Follows your device's appearance settings.

## AI Provider Support

TaroDive supports multiple AI backends:

| Provider | Integration |
|---|---|
| Gemini Live | Supported |
| OpenAI Realtime | Supported |
| OpenRouter | Supported |
| ChatGPT | Supported |
| DeepSeek | Supported |
| Gemini | Supported |
| Claude | Supported through a local bridge |
| Skydive | Supported |
| FreeLLMAPI | Supported |

Provider availability and requirements depend on the selected integration. Some providers may require an account, API key, or paid usage.

### FreeLLMAPI

TaroDive supports connecting to a local FreeLLMAPI-compatible server.

Default endpoint:

`http://localhost:3001/v1`

Default model:

`auto`

This allows users to configure FreeLLMAPI as their model provider.

## Installation

**Requirements**
- Android 11 or newer.
- A supported AI provider and its required configuration.
- Accessibility permission for on-screen interaction.

**Install the application**

1. Open the [latest release](https://github.com/ziadbend93-arch/TaroDive/releases/latest).
2. Download `TaroDive.apk`.
3. Install the APK on your Android device.
4. Enable TaroDive's Accessibility service.
5. Select and configure your preferred AI provider.

If an update fails because of an older test installation, uninstalling the previous build may be necessary. This will erase its local settings and API keys.

## Privacy and Permissions

TaroDive uses Android Accessibility capabilities to observe and interact with supported interfaces.

Depending on your selected provider and the active task, screen content and voice input may be transmitted to that provider for processing.

**Important:** Avoid using the assistant on screens containing passwords, payment information, or other sensitive data.

Only configure providers you trust, and review their privacy policies and data-handling practices.

## Project Structure

```text
TaroDive/
├── TaroDive-Android/   # Android application
├── docs/              # Project assets
├── NOTICE.md          # Third-party notices
└── README.md
```

## Credits and Acknowledgements

TaroDive's design and development were informed by ideas and projects from:

- [Freefall](https://github.com/walidboulanouar/freefall)
- [Joyride](https://github.com/fundotinc/joyride)
- [Mobile Dive](https://github.com/PallavAg/mobile-dive)
- [Skydive iOS](https://github.com/JuanQuenga/skydive-ios)

Bundled components include:

- [Silero VAD](https://github.com/snakers4/silero-vad)
- [openWakeWord](https://github.com/dscripka/openWakeWord)
- [WebRTC](https://webrtc.org/)

See [`NOTICE.md`](NOTICE.md) for third-party notices.

## Contributing

Contributions, bug reports, and suggestions are welcome.

If you find a problem or have an idea for improving TaroDive, open an issue in the [GitHub repository](https://github.com/ziadbend93-arch/TaroDive/issues).

## License

See the repository's license file for the applicable license and terms.

---

<div align="center">

**TaroDive — Make your phone work through natural interaction.**

</div>
