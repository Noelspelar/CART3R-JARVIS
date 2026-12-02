# CART3R.JARVIS

A voice-driven JARVIS-style desktop assistant with a blue Iron Man holographic HUD.

| | |
|---|---|
| Language | Java 21 |
| Build | Gradle (Kotlin DSL), wrapper included |
| IDE | IntelliJ IDEA |
| UI | JavaFX: hex-grid backdrop, animated arc reactor, voice waveform, live CPU and memory meters, comm log |
| Wake word | "Hey JARVIS" |
| Speech in | Vosk, fully offline |
| Speech out | Windows built-in synthesizer |
| Conversation | Anthropic Messages API, with memory of the last 20 turns |
| PC control | Allow-listed actions only, each needing your approval |
| Windows build | `gradlew packageExe` (portable `.exe`) or `gradlew packageInstaller` (setup `.exe`) |

## Setup

1. Install JDK 21 (for example Temurin 21). Gradle can also fetch it for you the first time.
2. Download a speech model from https://alphacephei.com/vosk/models. The small English one,
   `vosk-model-small-en-us-0.15`, is enough. Unzip it so the folder
   `models/vosk-model-small-en-us-0.15` sits in the project root, or point the
   `JARVIS_VOSK_MODEL` environment variable at another model folder.
3. Set your API key: `setx ANTHROPIC_API_KEY "your-key"`, then restart IntelliJ or the terminal.

Optional environment variables:

| Variable | Default | Purpose |
|---|---|---|
| `JARVIS_MODEL` | `claude-sonnet-5-5` | Which Claude model answers |
| `JARVIS_ADDRESS` | `sir` | How JARVIS addresses you |
| `JARVIS_VOSK_MODEL` | `models/vosk-model-small-en-us-0.15` | Speech model folder |

With no speech model, typing still works. With no API key, PC actions still work but
conversation is unavailable.

## Run in IntelliJ IDEA

1. File > Open, choose the project folder (the one with `build.gradle.kts`), Open as Project.
2. Trust the project and wait for the Gradle sync to finish.
3. File > Project Structure > Project: set the SDK to JDK 21.
4. Settings > Build Tools > Gradle: set "Gradle JVM" to JDK 21 and keep "Distribution: wrapper".
5. Open the Gradle tool window and run `Tasks > application > run`.

Set `ANTHROPIC_API_KEY` in your system environment, or in the run configuration under
Environment variables.

From a terminal: `.\gradlew.bat run` (Windows) or `./gradlew run`. Tests: `.\gradlew.bat test`.

## Build the Windows executable

See [BUILD-WINDOWS.md](BUILD-WINDOWS.md) for local instructions and the included GitHub Actions workflow that builds and uploads the Windows application.


`jpackage` only builds for the operating system it runs on, so do this on Windows with JDK 21.

```powershell
# Portable app with its own Java runtime, no installer
.\gradlew.bat packageExe
# -> build\dist\CART3R.JARVIS\CART3R.JARVIS.exe

# Optional: a setup installer. Install the WiX Toolset 3.x first and make sure it's on PATH.
.\gradlew.bat packageInstaller
# -> build\dist\CART3R.JARVIS-1.0.0.exe
```

If a `models` folder exists in the project root, `packageExe` copies it next to the exe.
Otherwise, copy it into `build\dist\CART3R.JARVIS\` yourself, or set `JARVIS_VOSK_MODEL`.
The exe reads `ANTHROPIC_API_KEY` from your Windows environment variables.

To get a single runnable jar instead: `.\gradlew.bat shadowJar` then
`java -jar build\libs\cart3r-jarvis.jar`.

## Using it

Say "Hey JARVIS" followed by a request, or say just "Hey JARVIS", wait for LISTENING, and speak.
You can type in the comm log at any time.

- "open notepad", "open calculator", "open example dot com": asks for approval first
- "what time is it", "system status": answered straight away
- anything else: sent to the online AI, which replies in text and voice

HUD controls: MIC ON/OFF mutes the microphone, CLEAR LOG empties the log.

## How PC control stays safe

- `IntentRouter` is the only thing that turns words into actions, and it only knows a fixed list:
  Notepad, Calculator, Paint, File Explorer, Task Manager, `https` websites, the time, and system status.
- Neither your speech nor the AI can supply a command line. Apps launch from hard-coded executable
  names with no shell involved. Website names ending in `.exe`, `.bat`, `.ps1` and similar are rejected.
- Everything except the time and system status shows an APPROVE / DENY prompt on the HUD.
  No answer within 20 seconds counts as DENY.
- The AI is told it cannot control the PC, and its replies are only ever shown and spoken.

To allow another app, add one line to the `APPS` map in `IntentRouter.java`.

## Project layout

```
build.gradle.kts, settings.gradle.kts, gradle.properties, gradlew(.bat), gradle/wrapper/
src/main/java/com/cart3r/jarvis/
  Main.java                  launcher (needed so JavaFX starts from a fat jar)
  JarvisApp.java             wiring: HUD, voice, AI, approvals
  ui/HudView.java            holographic HUD
  voice/                     WakeWord, SpeechListener (Vosk), Speaker (Windows TTS)
  ai/                        AiClient, AnthropicClient, ChatMessage
  control/                   IntentRouter, PcAction, ApprovalGate, SystemActionExecutor
  core/                      Assistant (action or AI), Greeting
  system/SystemStats.java    CPU and memory telemetry
  config/Config.java         environment-based settings
src/test/java/...            JUnit 5 tests
```

## Troubleshooting

- "JavaFX runtime components are missing": launch through `Main`, not `JarvisApp` directly. The Gradle
  `run` task already does.
- Voice shows OFFLINE: the Vosk model folder wasn't found. Check the path in the comm log message.
- Conversation says it couldn't reach the AI service: check `ANTHROPIC_API_KEY` and your connection.
- `packageInstaller` fails: the WiX Toolset isn't installed or isn't on PATH. `packageExe` needs no WiX.
