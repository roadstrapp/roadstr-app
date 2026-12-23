#!/usr/bin/env bash
# ─────────────────────────────────────────────────────────────────────────────
# Roadstr — Release Build Script
# Produces signed, optimised APKs for the official distribution channels.
# ─────────────────────────────────────────────────────────────────────────────
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

# ── Colours ───────────────────────────────────────────────────────────────────
RED='\033[0;31m'; GREEN='\033[0;32m'; YELLOW='\033[1;33m'; NC='\033[0m'
info()    { echo -e "${GREEN}→${NC} $*"; }
warning() { echo -e "${YELLOW}⚠${NC}  $*"; }
error()   { echo -e "${RED}✗${NC}  $*"; exit 1; }

# ── Prerequisites ─────────────────────────────────────────────────────────────
info "Checking prerequisites..."
command -v flutter >/dev/null 2>&1 || error "flutter not found in PATH"
command -v apksigner >/dev/null 2>&1 || error "apksigner not found — install Android SDK Build Tools"
command -v keytool >/dev/null 2>&1 || error "keytool not found — install a JDK"
command -v aapt >/dev/null 2>&1 || error "aapt not found — install Android SDK Build Tools"
command -v sha256sum >/dev/null 2>&1 || error "sha256sum not found"
command -v python3 >/dev/null 2>&1 || error "python3 not found"

# ── Staging directory ─────────────────────────────────────────────────────────
# libapp.so records the path the Dart code was compiled from. So that a release
# does not depend on where the checkout lives, a checkout in a personal directory
# is copied to a staging directory, built there, and the results are brought back.
LOGIN="$(id -un)"
is_personal_path() {
    case "$1/" in
        "${HOME%/}"/* | */"$LOGIN"/*) return 0 ;;
        *) return 1 ;;
    esac
}

if is_personal_path "$(pwd -P)"; then
    STAGE="${ROADSTR_BUILD_DIR:-/tmp/roadstr-build}"
    [[ "$STAGE" = /* ]] || error "ROADSTR_BUILD_DIR must be an absolute path: $STAGE"
    if is_personal_path "$STAGE"; then error "ROADSTR_BUILD_DIR is a personal directory too: $STAGE"; fi
    command -v git >/dev/null 2>&1 || error "git not found"
    # Only a directory this script made is ever removed.
    if [ -e "$STAGE" ]; then
        [ -O "$STAGE" ] && [ -f "$STAGE/.roadstr-build" ] \
            || error "$STAGE exists and was not made by this script"
        rm -rf -- "$STAGE"
    fi
    mkdir -m 700 "$STAGE" || error "Could not create $STAGE"
    touch "$STAGE/.roadstr-build"
    trap 'rm -rf -- "$STAGE"' EXIT
    mkdir "$STAGE/roadstr"

    # The tracked files as they are in the working tree.
    git ls-files -z \
        | while IFS= read -r -d '' path; do
            if [ -f "$path" ] || [ -L "$path" ]; then printf '%s\0' "$path"; fi
        done \
        | tar --null --no-recursion -T - -cf - \
        | tar -xf - -C "$STAGE/roadstr"
    untracked="$(git ls-files --others --exclude-standard)"
    if [ -n "$untracked" ]; then
        warning "Untracked files are not part of this build:"
        printf '%s\n' "$untracked" | sed 's/^/     /'
    fi

    # Signing material is linked, never copied.
    if [ -f android/key.properties ]; then
        ln -s "$SCRIPT_DIR/android/key.properties" "$STAGE/roadstr/android/key.properties"
        store="$(sed -n 's/^storeFile=//p' android/key.properties | tr -d '[:space:]')"
        if [ -n "$store" ] && [[ "$store" != /* ]]; then
            for base in . android android/app; do
                if [ -f "$base/$store" ]; then
                    mkdir -p "$(dirname "$STAGE/roadstr/$base/$store")"
                    ln -sf "$SCRIPT_DIR/$base/$store" "$STAGE/roadstr/$base/$store"
                fi
            done
        fi
    fi

    info "Building from the staging copy $STAGE/roadstr"
    "$STAGE/roadstr/build_release.sh"

    built="$STAGE/roadstr/build"
    version="$(sed -n 's/^version:[[:space:]]*\([^+[:space:]]*\).*/\1/p' pubspec.yaml)"
    symbols="build/release-symbols/$version"
    mkdir -p build/app/outputs/flutter-apk build/debug-symbols "$symbols"
    cp "$built"/app/outputs/flutter-apk/*.apk build/app/outputs/flutter-apk/
    cp "$built/release-manifest.tsv" build/
    cp "$built"/debug-symbols/* build/debug-symbols/
    cp "$built"/debug-symbols/* "$built/app/outputs/mapping/release/mapping.txt" \
        "$built/release-manifest.tsv" "$symbols/"
    info "APKs copied back to $SCRIPT_DIR/build/app/outputs/flutter-apk"
    info "Symbols and R8 mapping kept in $SCRIPT_DIR/$symbols"
    exit 0
fi

# Reject identity, version, hardening, ABI and store-metadata drift before
# touching credentials or spending time on a release build. A candidate must
# advance beyond the currently shipped versionCode (2050).
tools/kotlin_rewrite/audit_android_release.sh --source-only --require-upgrade

# ── Keystore setup ────────────────────────────────────────────────────────────
KEY_PROPS="android/key.properties"
if [ -f "$KEY_PROPS" ]; then
    STORE_FILE=$(grep "^storeFile=" "$KEY_PROPS" | cut -d= -f2- | tr -d '[:space:]')
    STORE_PASSWORD=$(grep "^storePassword=" "$KEY_PROPS" | cut -d= -f2- | tr -d '[:space:]')
    KEY_ALIAS=$(grep "^keyAlias=" "$KEY_PROPS" | cut -d= -f2- | tr -d '[:space:]')

    if [[ "$STORE_FILE" = /* ]]; then
        RESOLVED_STORE_FILE="$STORE_FILE"
    elif [ -f "$SCRIPT_DIR/$STORE_FILE" ]; then
        RESOLVED_STORE_FILE="$SCRIPT_DIR/$STORE_FILE"
    elif [ -f "$SCRIPT_DIR/android/$STORE_FILE" ]; then
        RESOLVED_STORE_FILE="$SCRIPT_DIR/android/$STORE_FILE"
    else
        error "key.properties points to a missing keystore: $STORE_FILE"
    fi

    EXPECTED_CERT_SHA256=$(
        # Through the environment: an argument is visible to every local process.
        ROADSTR_STORE_PASSWORD="$STORE_PASSWORD" keytool -list -v \
            -keystore "$RESOLVED_STORE_FILE" \
            -storepass:env ROADSTR_STORE_PASSWORD \
            -alias "$KEY_ALIAS" 2>/dev/null \
            | awk '/SHA256:/ {gsub(":", "", $2); print toupper($2); exit}'
    )
    [ -n "$EXPECTED_CERT_SHA256" ] || error "Could not read release certificate fingerprint from $RESOLVED_STORE_FILE"

    info "Keystore found at $RESOLVED_STORE_FILE — will sign with release key."
    info "Expected release certificate SHA-256: $EXPECTED_CERT_SHA256"
else
    warning "android/key.properties not found."
    warning "A public release must use the official release key."
    echo ""
    echo "  To set up release signing:"
    echo "  1. Copy android/key.properties.template → android/key.properties"
    echo "  2. Fill in your keystore path and passwords"
    echo "  3. Re-run this script"
    echo ""
    error "Release keystore unavailable; refusing to continue."
fi

# ── Version ───────────────────────────────────────────────────────────────────
VERSION=$(grep '^version:' pubspec.yaml | awk '{print $2}')
VERSION_NAME="${VERSION%+*}"
echo ""
info "Building signed Roadstr v${VERSION_NAME}"
echo ""

# ── Clean ─────────────────────────────────────────────────────────────────────
info "flutter clean..."
flutter clean 2>/dev/null

# ── Dependencies ──────────────────────────────────────────────────────────────
info "flutter pub get..."
flutter pub get 2>/dev/null

# ── Build ─────────────────────────────────────────────────────────────────────
info "Building APKs (arm64-v8a · armeabi-v7a · x86_64 · universal)..."
flutter build apk --release \
    --obfuscate \
    --split-debug-info="build/debug-symbols"

# `--split-per-abi` is deliberately absent: Flutter otherwise adds ABI-specific
# offsets to versionCode, which violates the F-Droid/store identity contract.
# The Gradle ABI block still emits the three splits plus the universal APK.
ARTIFACT_DIR="build/app/outputs/flutter-apk"
RELEASE_MANIFEST="build/release-manifest.tsv"
mkdir -p "$(dirname "$RELEASE_MANIFEST")"
tools/kotlin_rewrite/audit_android_release.sh \
    --artifacts "$ARTIFACT_DIR" \
    --mode official \
    --expected-cert-sha256 "$EXPECTED_CERT_SHA256" \
    --output "$RELEASE_MANIFEST" \
    --require-upgrade

# A published APK must not depend on the directories of the machine that built it.
info "Checking that the artifacts are free of local paths..."
python3 -I tools/check_build_paths.py \
    "$ARTIFACT_DIR/app-release.apk" \
    "$ARTIFACT_DIR/app-arm64-v8a-release.apk" \
    "$ARTIFACT_DIR/app-armeabi-v7a-release.apk" \
    "$ARTIFACT_DIR/app-x86_64-release.apk" \
    || error "An artifact contains a local path: do not publish these APKs."

echo ""
echo "─────────────────────────────────────────────────────────────────────────"
echo -e "${GREEN}✓ Build complete${NC}"
echo "─────────────────────────────────────────────────────────────────────────"
for apk in \
    "$ARTIFACT_DIR/app-release.apk" \
    "$ARTIFACT_DIR/app-arm64-v8a-release.apk" \
    "$ARTIFACT_DIR/app-armeabi-v7a-release.apk" \
    "$ARTIFACT_DIR/app-x86_64-release.apk"; do
    ls -lh "$apk"
done
info "Audited manifest: $RELEASE_MANIFEST"

# ── SHA-256 ───────────────────────────────────────────────────────────────────
echo ""
info "Audited SHA-256 checksums:"
awk -F '\t' '$1 == "artifact" && $2 != "variant" { print $4 "  " $3 }' "$RELEASE_MANIFEST"

echo ""
echo "─────────────────────────────────────────────────────────────────────────"
echo "NEXT STEPS"
echo "─────────────────────────────────────────────────────────────────────────"
echo ""
echo "1. TEST on a real device:"
echo "   adb install build/app/outputs/flutter-apk/app-arm64-v8a-release.apk"
echo ""
echo "2. GITHUB RELEASE:"
echo "   git tag v${VERSION_NAME} && git push origin v${VERSION_NAME}"
echo "   gh release create v${VERSION_NAME} \\"
echo "     build/app/outputs/flutter-apk/app-arm64-v8a-release.apk \\"
echo "     build/app/outputs/flutter-apk/app-armeabi-v7a-release.apk \\"
echo "     build/app/outputs/flutter-apk/app-x86_64-release.apk \\"
echo "     build/app/outputs/flutter-apk/app-release.apk \\"
echo "     --title 'Roadstr v${VERSION_NAME}'"
echo ""
echo "3. ZAPSTORE:"
echo "   Don't type the nsec directly into 'export' — it lands in your shell"
echo "   history and stays readable to anything else running as you for as"
echo "   long as the shell lives. Read it from a file zsp doesn't need to see"
echo "   printed back, e.g.:"
echo "   export SIGN_WITH=\$(cat ~/.config/zapstore/nsec)"
echo "   zsp publish --wizard"
echo ""
echo "4. F-DROID: submit metadata/app.roadstr.yml via MR to gitlab.com/fdroid/fdroiddata"
echo "─────────────────────────────────────────────────────────────────────────"
