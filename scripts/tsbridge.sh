#!/bin/sh
# tsbridge/ (Go) → app/libs/tsbridge.aar. Needs Go and the Android NDK.
# macOS: brew install go, then install "NDK (Side by side)" from the Android Studio SDK Manager.
set -e
cd "$(dirname "$0")/../tsbridge"
command -v go >/dev/null || { echo "Go is not installed (brew install go)"; exit 1; }
: "${ANDROID_HOME:=$HOME/Library/Android/sdk}"
[ -n "$ANDROID_NDK_HOME" ] || ANDROID_NDK_HOME=$(ls -d "$ANDROID_HOME"/ndk/* 2>/dev/null | sort -V | tail -1)
[ -n "$ANDROID_NDK_HOME" ] || { echo "Android NDK is not installed"; exit 1; }
export ANDROID_HOME ANDROID_NDK_HOME
[ -z "$JAVA_HOME" ] || PATH="$JAVA_HOME/bin:$PATH"
export PATH="$PATH:$(go env GOPATH)/bin"
# keep the working tree clean: go mod tidy rewrites go.mod
cp go.mod go.mod.orig
trap 'mv go.mod.orig go.mod' EXIT
go mod tidy
go install golang.org/x/mobile/cmd/gomobile golang.org/x/mobile/cmd/gobind
mkdir -p ../app/libs
CGO_LDFLAGS="-Wl,-z,max-page-size=16384" gomobile bind -target=android/arm64 -androidapi 26 \
  -ldflags="-s -w -checklinkname=0" -o ../app/libs/tsbridge.aar .
ls -l ../app/libs/tsbridge.aar
