#!/bin/bash
# Build :media:image's prebuilt libstb.a, one per Linux and Windows target, from the vendored stb.
#
#   libstb.a, stb and native/bridge/stb_bridge.c, for cinterop -> src/nativeInterop/cinterop/stb/libs/<target>/
#
#   native/build-natives.sh                   every target: linuxX64, linuxArm64, mingwX64
#   native/build-natives.sh linuxX64          only those named
#
# Apple targets decode and encode with ImageIO, so nothing is built for them. The libraries are committed so consumers
# need no C toolchain, and must be rebuilt and committed together with any change to the vendored headers or the
# bridge. They are built with Kotlin/Native's own clang against the sysroots it links with, so the library needs no
# newer glibc or MinGW runtime than the Kotlin code beside it; Gradle downloads those toolchains into ~/.konan the first
# time it builds one of these targets.
set -euo pipefail
DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
MODULE="$(dirname "$DIR")"
BUILD="$MODULE/build/native"
CINTEROP="$MODULE/src/nativeInterop/cinterop/stb"
KONAN_DEPS="${KONAN_DATA_DIR:-$HOME/.konan}/dependencies"
TARGETS=("${@:-linuxX64 linuxArm64 mingwX64}")
TARGETS=(${TARGETS[*]})

echo "=== media-image native build: ${TARGETS[*]} ==="
sed -n 's/^upstream_commit *= *//p' "$DIR/PROVENANCE" | sed 's/^/stb: /'

llvm=$(ls -d "$KONAN_DEPS"/llvm-*-essentials-*/bin 2>/dev/null | sort -V | tail -1)
[ -n "$llvm" ] || { echo "ERROR: Kotlin/Native's clang is not in $KONAN_DEPS; build a native target with Gradle once" >&2; exit 1; }

rm -rf "$BUILD"
for target in "${TARGETS[@]}"; do
    case "$target" in
        linuxX64)   triple=x86_64-unknown-linux-gnu;  sysroot=$(ls -d "$KONAN_DEPS"/x86_64-unknown-linux-gnu-gcc-*/x86_64-unknown-linux-gnu/sysroot 2>/dev/null | sort -V | tail -1) ;;
        linuxArm64) triple=aarch64-unknown-linux-gnu; sysroot=$(ls -d "$KONAN_DEPS"/aarch64-unknown-linux-gnu-gcc-*/aarch64-unknown-linux-gnu/sysroot 2>/dev/null | sort -V | tail -1) ;;
        mingwX64)   triple=x86_64-w64-mingw32;        sysroot=$(ls -d "$KONAN_DEPS"/msys2-mingw-w64-x86_64-* 2>/dev/null | sort -V | tail -1) ;;
        *) echo "unknown target $target" >&2; exit 1 ;;
    esac
    [ -n "$sysroot" ] || { echo "ERROR: Kotlin/Native's sysroot for $target is not in $KONAN_DEPS; build the target with Gradle once" >&2; exit 1; }
    echo "--- $target"
    mkdir -p "$BUILD/$target"
    # -fPIC so the library also links into a shared library a consumer builds; no SIMD flags beyond the target's
    # baseline, so the library runs on every machine the target does. NDEBUG drops stb's asserts, as in any release
    # build, and the prefix map writes source paths relative to the module, so the committed library holds no path
    # from the machine that built it.
    "$llvm/clang" --target="$triple" --sysroot="$sysroot" -O2 -fPIC -std=c11 -DNDEBUG \
        -ffile-prefix-map="$MODULE/"= \
        -I"$DIR/stb" -I"$DIR/bridge" -c "$DIR/bridge/stb_bridge.c" -o "$BUILD/$target/stb_bridge.o"
    install -d "$CINTEROP/libs/$target"
    rm -f "$CINTEROP/libs/$target/libstb.a"
    "$llvm/llvm-ar" rcs "$CINTEROP/libs/$target/libstb.a" "$BUILD/$target/stb_bridge.o"
done

# cinterop parses the bridge's header but links the libraries above; both must come from the same source, so the
# header is copied rather than kept by hand.
install -d "$CINTEROP/headers"
install -m 644 "$DIR/bridge/stb_bridge.h" "$CINTEROP/headers/"
echo "Built libstb.a for ${TARGETS[*]}. Commit native/, PROVENANCE and src/nativeInterop/cinterop/stb together."
