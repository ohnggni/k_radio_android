#!/bin/sh
# tsbridge/ (Go) → app/libs/tsbridge.aar. Needs Go and the Android NDK (ANDROID_NDK_HOME).
set -e
cd "$(dirname "$0")/../tsbridge"
export PATH="$PATH:$(go env GOPATH)/bin"
go mod tidy
go install golang.org/x/mobile/cmd/gomobile golang.org/x/mobile/cmd/gobind
mkdir -p ../app/libs
CGO_LDFLAGS="-Wl,-z,max-page-size=16384" gomobile bind -target=android/arm64 -androidapi 26 \
  -ldflags="-s -w -checklinkname=0" -o ../app/libs/tsbridge.aar .
ls -l ../app/libs/tsbridge.aar
