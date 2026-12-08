# TermMCP — Automatic

Android app (Kotlin + Jetpack Compose, Material 3) that combines an official
**Browser MCP** (in-app WebView), a sandboxed **Linux terminal workspace**,
custom **MCP servers**, and multi-provider AI automation in one place.

The user signs in personally on the official WhatsApp Web / Telegram Web /
Instagram pages inside the app's browser; the AI agent then inspects the
visible, already-logged-in page and performs automation steps through MCP
tools. No credentials are collected or stored by the app — login sessions
stay in the WebView cookie store, and user API keys are encrypted on-device
with Android Keystore.

## Features

- **Agent tab** — describe a task in plain language (Hindi, Hinglish, or
  English). The Auto-Pilot agent chains MCP tool calls (navigate, inspect
  session, read DOM, click, type, terminal commands…) for up to 8 steps.
  Saved workflows can be re-run with one tap.
- **Browser tab** — WhatsApp Web, Telegram Web and Instagram switches with
  cookie-presence indicators, Desktop/Mobile User-Agent toggle, address bar,
  back/forward/reload, load-error banner with retry, and an MCP inspector
  (session status + DOM snapshot).
- **Terminal tab** — optional on-device Linux workspace (Ubuntu 24.04,
  Debian 12, or Alpine 3.21 profiles) with a POSIX-style shell surface:
  `ls`, `cd`, `cat`, `echo > file`, `grep`, `curl` (HTTPS public hosts only),
  `mcp list/tools/call`, `ai "<command>"`, `neofetch`, `df`, `free`, …
- **MCP & AI Hub**
  - Built-in Browser MCP and Linux Terminal MCP toggles.
  - Add custom HTTPS MCP servers (JSON-RPC 2.0, Streamable HTTP / SSE);
    tools are discovered via `tools/list` and become available to the agent.
  - AI providers: Gemini via Firebase AI Logic (no key needed when a real
    `google-services.json` is configured), plus bring-your-own-key for
    xAI Grok, OpenAI/Codex and Anthropic Claude. Keys are stored only in
    encrypted on-device storage.
  - Execution logs with success/failure marking.

## Security notes

- Login happens only on official sites inside the in-app WebView; the app
  never asks for passwords.
- Non-HTTP(S) navigation schemes are blocked in the WebView.
- Custom MCP endpoints must be HTTPS; loopback/private/metadata hosts are
  refused (SSRF guard, fail-closed).
- Encrypted API keys (`termmcp_encrypted_keys.xml`) and the Linux workspace
  are excluded from cloud backup.
- No API keys are bundled in the APK. Keys, keystores and
  `google-services.json` are git-ignored and supplied via CI secrets.

## Build locally

Prerequisites: JDK 17, Android SDK platform 36.1 + build-tools 36.0.0.

```bash
chmod +x gradlew
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Optional local release signing (without it, release falls back to debug
signing so the APK stays installable):

```bash
export KEYSTORE_PATH=/absolute/path/to/release.keystore
export STORE_PASSWORD=...   # keystore password
export KEY_PASSWORD=...     # key password (alias defaults to "upload", override with KEY_ALIAS)
./gradlew assembleRelease
```

Firebase is optional for building: without `app/google-services.json` the
build succeeds with a warning, and Firebase AI features report a friendly
"not configured" error instead of crashing. Copy your real
`google-services.json` into `app/` to enable Firebase AI Logic + App Check.

Run the unit tests:

```bash
./gradlew testDebugUnitTest
```

## GitHub Actions (APK artifact)

`.github/workflows/android.yml` runs on every push to `main` and on manual
dispatch: JDK 17 → Android SDK → Gradle cache → debug keystore generation →
unit tests → `assembleDebug` → APK uploaded as the
**`termmcp-debug-apk`** artifact on the run's summary page.

Optional repository secrets (Settings → Secrets and variables → Actions):

| Secret | Purpose |
| --- | --- |
| `GOOGLE_SERVICES_JSON_B64` | base64-encoded `google-services.json`. If unset, CI builds with a safe placeholder config. |
| `KEYSTORE_BASE64` | base64-encoded release keystore (`.jks`). If set, an additional signed release APK is built and uploaded as `termmcp-release-apk`. |
| `KEYSTORE_PASSWORD` | release keystore password |
| `KEY_PASSWORD` | release key password |
| `KEY_ALIAS` | key alias (default `upload`) |

Encode a file for a secret with: `base64 -w0 path/to/file`.

## Project layout

```
app/src/main/java/com/example/
  MainActivity.kt          entry point, App Check init, edge-to-edge UI
  data/                    Room DB, DataStore preferences, encrypted key store
  engine/                  AiAutomationEngine, BrowserMcpController,
                           CustomMcpClient, LinuxEnvironmentManager,
                           LinuxTerminalEngine
  model/                   domain models (providers, platforms, distros)
  ui/                      TermMcpApp navigation, screens, Liquid Glass
                           components, Material 3 theme (dark/light)
  viewmodel/               WorkbenchViewModel (agent orchestrator)
```
