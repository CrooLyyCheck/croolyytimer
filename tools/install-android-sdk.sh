#!/usr/bin/env bash
# Installs the Android SDK packages needed by the build into $ANDROID_HOME (Linux x86-64).
set -euo pipefail

: "${ANDROID_HOME:?Set ANDROID_HOME to the target directory}"
tools_zip=commandlinetools-linux-13114758_latest.zip
tools_sha256=7ec965280a073311c339e571cd5de778b9975026cfcbe79f2b1cdcb1e15317ee

sdkmanager="$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager"
if [[ ! -x "$sdkmanager" ]]; then
    work=$(mktemp -d)
    trap 'rm -rf "$work"' EXIT
    curl -fsSL --retry 3 -o "$work/tools.zip" "https://dl.google.com/android/repository/$tools_zip"
    echo "$tools_sha256  $work/tools.zip" | sha256sum -c -
    # jar is part of the JDK, so the runner image does not need unzip.
    (cd "$work" && jar xf tools.zip)
    mkdir -p "$ANDROID_HOME/cmdline-tools"
    mv "$work/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest"
    chmod +x "$ANDROID_HOME/cmdline-tools/latest/bin/"*
fi

set +o pipefail # yes exits with SIGPIPE once every licence is accepted
yes | "$sdkmanager" --licenses > /dev/null
set -o pipefail
"$sdkmanager" "platform-tools" "platforms;android-37.0" "build-tools;36.0.0"
