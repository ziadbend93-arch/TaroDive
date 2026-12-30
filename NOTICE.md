# Notices

PhoneDive's code was written for this project. Two open-source projects shaped its design:

- [Freefall](https://github.com/walidboulanouar/freefall) (MIT): the line-command grammar that runs each line as it streams, instant commands that need no model, and the 0–1000 coordinate grid for DeepSeek.
- [Joyride](https://github.com/fundotinc/joyride) (MIT): an Android accessibility service that drives the phone for a voice agent.
- [Mobile Dive](https://github.com/PallavAg/mobile-dive) & [skydive-ios](https://github.com/JuanQuenga/skydive-ios) (Apache-2.0): the optional Skydive WebRTC provider integration (ChatGPT OAuth PKCE flow, desktop-to-phone action translation, ScreenCaptureKit custom audio device, session guards, the quiet session limit, and pairing on iOS 27 without a code).

Bundled models & SDKs:

- [Silero VAD](https://github.com/snakers4/silero-vad) (MIT): `assets/vad/silero_vad.onnx` finds speech in the microphone audio on the phone.
- [openWakeWord](https://github.com/dscripka/openWakeWord): `assets/wakeword/` holds the "Hey Jarvis" wake word models.
- [WebRTC](https://webrtc.org/) (BSD-3-Clause, via `stasel/WebRTC` on iOS and `io.getstream:stream-webrtc-android` on Android): peer connection transport for the optional Skydive provider.


## Required PhoneDive attribution

TaroDive is a derivative work based on PhoneDive.

Copyright (C) 2026 Omar Altamimi
Official repository: https://github.com/tamtom/phonedive
Author website: https://omartamimi.com

The additional terms under Section 7(b) of the GNU GPLv3 in `LICENSE` apply. Keep this notice, the copyright notice and the official repository URL in source distributions and documentation. Redistributed application builds must retain an About screen crediting Omar Altamimi, linking to the author website, and linking to the original PhoneDive repository. The complete corresponding source of distributed modified versions must be made available under GPLv3.
