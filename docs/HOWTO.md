# How to build, run on the PICO emulator, and connect Claude Code

Written for a **Fedora Atomic** host (Silverblue, Kinoite, Sway Atomic) with Sway on Wayland.
Commands were checked against PICO's own docs and the official
[PICO-Intelligent-Plugins](https://github.com/Pico-Developer/PICO-Intelligent-Plugins)
repository on 2026-12-23. They have not been run end to end on Fedora yet.

## Read this first: the emulator and Linux

PICO describes the emulator as running on **Windows or macOS** ("Emulate PICO OS 6 on your
Windows or MacOS and test apps without a headset", PICO developer site). Linux is not listed,
and the emulator tooling in PICO CLI only documents Windows and macOS startup paths.

What that means here:

| Step | On Fedora Atomic |
|---|---|
| Build the APK | Works (Gradle and the Android SDK run on Linux) |
| Install and run on a **PICO headset** over adb | Works (adb is cross-platform) |
| Run on the **PICO emulator** | Not documented for Linux. Use a Windows or Mac machine for that step, or try `pico-cli emulator doctor` on Linux to see what it reports |
| Claude Code + PICO CLI plugin | Works (Claude Code and PICO CLI both support Linux) |

The hackathon requires the APK to run on the emulator, so plan for at least one test run on a
Windows or Mac machine before submitting. A Windows VM on Fedora would need nested
virtualization plus 3D acceleration inside the VM; that is untested and probably slow.

## 1. Set up a build environment on Fedora Atomic

The base system is read-only, so put the toolchain in a toolbox container (shipped with Fedora
Atomic). Everything below runs inside it, and your home directory is shared with it.

```bash
toolbox create pico
toolbox enter pico

# Inside the toolbox
sudo dnf install -y java-21-openjdk-devel nodejs npm unzip git android-tools
java -version    # expect 21
```

JDK 21 suits both the Android Gradle Plugin used here (8.8) and PICO CLI (which wants 21+).
If your Fedora release has no `java-21-openjdk-devel`, install Eclipse Temurin 21 from
https://adoptium.net instead: the Gradle version in this project (8.10.2) does not run on JDK 25.

### Android SDK (command-line tools)

```bash
export ANDROID_HOME="$HOME/Android/Sdk"
mkdir -p "$ANDROID_HOME/cmdline-tools"
# Download "Command line tools only" for Linux from
# https://developer.android.com/studio#command-line-tools-only, then:
unzip ~/Downloads/commandlinetools-linux-*_latest.zip -d "$ANDROID_HOME/cmdline-tools"
mv "$ANDROID_HOME/cmdline-tools/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest"
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"

sdkmanager --licenses
sdkmanager "platforms;android-35" "build-tools;35.0.0" "platform-tools"
```

Add the two `export` lines to `~/.bashrc` if you want them in every toolbox shell.

### Optional: Android Studio on Sway

The command line is enough for this project. If you want the IDE, the Flathub build
(`flatpak install flathub com.google.AndroidStudio`) avoids layering packages. Java GUI apps can
show blank or grey windows on Sway; if that happens, start it with:

```bash
_JAVA_AWT_WM_NONREPARENTING=1 flatpak run com.google.AndroidStudio
```

## 2. Build the test app

```bash
git clone https://github.com/alexandre-k/spatial-math-lens
cd spatial-math-lens
git checkout spike/spatial-sdk-graph-test
echo "sdk.dir=$ANDROID_HOME" > local.properties

./gradlew :app:testDebugUnitTest   # geometry tests, no SDK download needed
./gradlew :app:assembleDebug       # downloads the PICO Spatial SDK from artifact.bytedance.com
```

The APK lands in `app/build/outputs/apk/debug/app-debug.apk`. The first build needs access to
`https://artifact.bytedance.com/repository/Volcengine` (PICO's Maven repository).

## 3. Install PICO CLI

PICO CLI is PICO's official command-line tool. It runs the emulator and devices, and it
installs PICO's plugin for Claude Code. It needs Node.js 20+.

On Fedora Atomic, give npm a global folder in your home directory first, because `/usr` is
read-only:

```bash
npm config set prefix "$HOME/.local"
export PATH="$HOME/.local/bin:$PATH"

npm install -g @picoxr/pico-cli --registry=https://registry.npmjs.org/
pico-cli --version
```

## 4. Run the app on the PICO emulator (Windows or macOS machine)

Install PICO CLI on that machine the same way (Node.js 20+, same `npm install` line), copy the
APK over, then:

```bash
pico-cli emulator doctor --format json          # checks emulator prerequisites
pico-cli emulator start --format json -y        # downloads the emulator bundle if missing, then boots it
pico-cli emulator status --format json          # wait until adbOnline is true

pico-cli app install app-debug.apk
pico-cli app launch com.spatialmathlens.spike --activity .platform.LaunchActivity
pico-cli app logcat --package com.spatialmathlens.spike --lines 200 --level W
```

The control panel opens first, then the 3D graph. The README's "How to judge it" table says what
to look for. To stop the emulator: `pico-cli emulator stop`.

Plain adb works too once the emulator is online:

```bash
adb devices
adb install -r app-debug.apk
adb shell am start -n com.spatialmathlens.spike/.platform.LaunchActivity
adb logcat -s SpikeGraph
```

## 5. Run on a PICO headset from Fedora

Turn on developer mode and USB debugging on the headset, then either:

- **Wi-Fi (no udev setup):** on the headset, turn on wireless debugging and note the pairing
  code and port, then on Fedora run `adb pair <ip>:<pair-port>` and `adb connect <ip>:<port>`.
- **USB:** the host needs Android udev rules so adb can open the device. On Fedora Atomic that
  means layering a package on the host with `rpm-ostree install` and rebooting (check
  `dnf search android` for the package that ships the rules on your release), so Wi-Fi is the
  lighter option.

Then use the same `pico-cli app install` / `adb install` commands as in step 4.

## 6. Connect Claude Code to PICO's agent tools

PICO publishes an official plugin for Claude Code through PICO CLI. It is a set of skills plus
three MCP servers that PICO CLI runs locally:

| MCP server | What it gives Claude Code |
|---|---|
| `pico-dev-knowledge` | Search over PICO's SDK documentation for the SDK version the project uses. This is the most useful one here: it lets Claude check exact Spatial SDK 6.3.4 APIs while fixing compile errors |
| `pico-spatial-editor` | A gateway to PICO's Spatial Editor workflows (authoring 3D scenes, code generation, Gradle builds) |
| `unity-mcp` | Unity editor tools; not needed for this Kotlin project |

Emulator and device control (start, install, launch, logcat, screenshots) come through skills
that run `pico-cli` commands, not through an MCP server.

### Install Claude Code (if needed)

```bash
curl -fsSL https://claude.ai/install.sh | bash
claude --version
```

### Set up the PICO plugin

```bash
# Once per user. "row" = rest of world, which covers Japan.
pico-cli setup --agent-tool claude-code --region row --yes

# Once per project, from the repository root
cd ~/spatial-math-lens
pico-cli project configure --platform spatial --project "$PWD" --agent-tool claude-code --yes

# Read-only check; exit code 0 = all good, 4 = usable with warnings, 3 = errors
pico-cli doctor --project "$PWD" --agent-tool claude-code --platform spatial --format json
```

`project configure` writes PICO's skills and an `AGENTS.md` into the repository. Decide whether
to commit them or add them to `.gitignore`.

Then start Claude Code in the repository and approve the PICO plugin and its MCP servers when
asked:

```bash
claude
```

Inside Claude Code, `/mcp` lists the connected servers (you should see `pico-dev-knowledge` and
`pico-spatial-editor`) and `/plugin` shows the installed PICO plugin. A good smoke test from
PICO's README: "Which PICO Spatial skills are available, and when should I use each one?"

A useful first task for this branch:

```text
Build this project with ./gradlew :app:assembleDebug and fix the compile errors.
Use pico-dev-knowledge to check every Spatial SDK 6.3.4 API you change.
```

### Notes

- PICO CLI's MCP package has anonymous usage telemetry on by default, according to a
  [vr.org article](https://vr.org/articles/pico-cli-agentic-plugins-unity-mcp-ten-coding-assistants-2026)
  that names `pico-cli telemetry disable` to turn it off. Check `pico-cli --help` to confirm.
- To update later: `pico-cli update --check`, `pico-cli update`, then `pico-cli plugin update`.
- Run PICO CLI and Claude Code from the same place (both in the toolbox, or both on the host),
  so the plugin's MCP servers can find `pico-cli` on `PATH`.

## Sources

- PICO-Intelligent-Plugins README and plugin READMEs:
  https://github.com/Pico-Developer/PICO-Intelligent-Plugins
- PICO CLI installation guide for agents:
  https://github.com/Pico-Developer/PICO-Intelligent-Plugins/blob/main/docs/pico-cli-installation-guide.md
- Emulator commands: `pico-emulator-usage` skill in the same repository
  (`pico-general-agentic-tools/skills/pico-emulator-usage/references/command-map.md`)
- PICO developer site product listing (emulator on Windows or macOS):
  https://developer.picoxr.com/llms.txt
