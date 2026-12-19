#!/bin/sh
# Rebuild the bundled helper on macOS with the Command Line Tools and JDK 17.
set -eu
cd "$(dirname "$0")"
JAVA_HOME=${JAVA_HOME:-$(/usr/libexec/java_home -v 17)}
out=../resources/native/macos-arm64
mkdir -p "$out"
xcrun clang -arch arm64 -mmacosx-version-min=11.0 -dynamiclib -fobjc-arc -Os \
    -Wno-deprecated-declarations -I"$JAVA_HOME/include" -I"$JAVA_HOME/include/darwin" \
    -framework Cocoa -install_name @rpath/libinxvs_retina.dylib \
    -o "$out/libinxvs_retina.dylib" retina.m
