# TaroDive Desktop (Windows preview)

This is the first Windows desktop workspace for TaroDive. It is intentionally
separate from `TaroDive-Android`: the Android app and its build remain
unchanged.

## Current scope

- A lightweight Tauri 2 desktop shell.
- FreeLLMAPI-compatible provider settings, defaulting to
  `http://localhost:3001/v1` and model `auto`.
- The API token is held only in the UI/process memory for a run; this preview
  does not write it to a config file or local storage.
- A pinned Freefall Windows engine dependency at v0.6.0
  (`fa158a33c32015ba89e0bc81e23e38678ca09824`).
- Typed task commands are always available; a microphone is not required.
  Press Ctrl+Enter to submit the text task.
- Two screen scopes: one selected app, or the primary display.
- Three modes: `Review` (dry-run), `Guide` (guidance without actions), and
  `Act inside selected app` (Background mode). Full-desktop scope is supported
  for Review and Guide; actions require a selected app.
- The selected-app scope is passed to Freefall with `--private APP`. The
  full-desktop scope omits `--private` and may include other visible windows
  on the primary display, so the consent notice calls this out.
- Background can open only a small upstream-supported set of apps (for example
  Notepad and Calculator); other apps must already be running.
- A Stop button terminates the client process.

## Important limitations

This is an early integration shell, not a finished desktop port of every
Android TaroDive feature. Voice, long-term memory, routines, cross-device
sync, screen streaming UI, and a bundled one-click engine installer are not
implemented yet.

Freefall v0.6.0 describes its Windows client as a preview. Its headless
Windows client does not support Drive mode; this project therefore exposes
dry-run, Guide, and per-application Background mode. Full-screen capture is
available for dry-run and Guide. Background mode keeps the agent bound to one
selected app. The upstream Windows client refuses Drive mode today, so TaroDive
does not claim unrestricted desktop-wide clicking or typing. Test it on a
non-sensitive app first.

The Freefall Windows engine must currently be installed separately using the
complete official MSI. TaroDive checks for both the client executable and its
bundled Python runtime; copying only `freefall-windows.exe` is not sufficient.
The shell looks for:

- `C:\Program Files\Freefall\bin\freefall-windows.exe`
- `freefall-windows.exe` beside the TaroDive executable
- `engine\bin\freefall-windows.exe` in the TaroDive resource directory
- an explicit path entered in the app

The standard Freefall MSI installs the engine and its bundled Python brain in
`C:\Program Files\Freefall`. Do not copy only the EXE: it needs the
sibling `brain\python` runtime installed by that package.

## Windows installer packages

CI produces both the NSIS setup executable (`.exe`) and a Windows Installer
package (`.msi`). The MSI is included as an alternative installer for systems
where the NSIS setup does not launch or complete correctly. Both packages
install the same TaroDive Desktop application; the separate Freefall engine
MSI is still required.

## Build the desktop shell

Requirements: Windows 11, Node.js 22.12+, Rust 1.92+, and the Microsoft C++ build
tools required by Tauri. Building the MSI also requires the Windows VBScript
optional feature to be enabled.

```powershell
cd TaroDive-Desktop
npm install
npm run tauri dev
```

To build the Tauri Windows setup installers:

```powershell
npm run icons
npm run tauri build
```

For the engine, install the official Freefall v0.6.0 Windows MSI or build it
from the pinned submodule. The source build script is
`vendor/freefall/clients/windows/packaging/build-msi.ps1`; it expects the
matching Python 3.13 host runtime and downloads/builds the pinned dependencies.

## FreeLLMAPI

The desktop shell passes the following variables to the Freefall process:

- `FREEFALL_PROVIDER=openai-compatible:auto` (or the model chosen in Settings)
- `FREEFALL_OPENAI_COMPATIBLE_BASE_URL=http://localhost:3001/v1`
- `OPENAI_COMPATIBLE_API_KEY` when a token is supplied
- `FREEFALL_DECIDER=local`

Other provider-key variables are removed from the child process environment,
so this integration does not silently select another provider. Freefall itself
validates non-loopback cleartext URLs; use HTTPS for a remote endpoint.

Before every run, TaroDive shows a disclosure naming the target app, model,
and endpoint. The screen and accessibility information from that app are sent
to the configured endpoint only after the user confirms. Freefall also keeps
a local session log containing the task text, model replies and action events
under the TaroDive app-data folder.

## License and attribution

TaroDive remains a derivative work of PhoneDive. Preserve the repository's
GPLv3 license and PhoneDive attribution requirements.

The Windows automation engine is included as a Git submodule pinned to
Freefall v0.6.0. Freefall is MIT licensed; its original copyright and LICENSE
remain in the submodule. TaroDive Desktop is not an official Freefall product.

Initialize the engine source with:

```powershell
git submodule update --init --recursive
```
