# Build CART3R.JARVIS Windows EXE

This project uses `jpackage` to create a **portable Windows application folder** containing
`CART3R.JARVIS.exe` and its bundled Java runtime. It is not a single-file executable.

## Build locally on Windows

1. Install a 64-bit JDK 21 (Temurin 21 recommended).
2. Open PowerShell in this project folder.
3. Run:

   ```powershell
   .\gradlew.bat clean test packageExe
   ```

4. The app is created in `build\dist\CART3R.JARVIS\`. Run
   `CART3R.JARVIS.exe` from that folder; keep the adjacent `app` and `runtime` folders.

## Build using GitHub Actions

1. Push this project to a GitHub repository on the `main` or `master` branch.
2. Open the repository's **Actions** tab and select **Build CART3R.JARVIS for Windows**.
3. Select **Run workflow** (or let a push trigger it).
4. When it finishes, download the `CART3R.JARVIS-Windows-x64` artifact from the run's
   **Artifacts** section and extract it. The executable is inside the extracted folder.

## Runtime configuration

- Set `ANTHROPIC_API_KEY` in the Windows user's environment to enable Claude conversations.
- To enable offline speech recognition, place a Vosk model under `models\\` before building;
  the Gradle `packageExe` task copies that directory into the packaged app. Without a model,
  typed interaction remains available.
- The EXE is a launcher, not a standalone file: do not move it away from its adjacent runtime
  and application files.
