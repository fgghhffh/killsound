#!/usr/bin/env bash
# 一键打出签名 APK。两种用法：
#  1) 本机装好 Android SDK（命令行工具 + build-tools;34 + platform;33）：
#        export ANDROID_SDK_ROOT=$HOME/Android/Sdk
#        ./build_apk.sh
#  2) 本机没 SDK：直接把它推到 GitHub，会自动用 Actions 构建（见 .github/workflows/build.yml）
set -e
cd "$(dirname "$0")"
: "${ANDROID_SDK_ROOT:?请先设置 ANDROID_SDK_ROOT 指向 Android SDK 目录}"
export ANDROID_HOME="$ANDROID_SDK_ROOT"

GRADLE=gradle
if ! command -v gradle >/dev/null; then
  [ -x ./gradlew ] || gradle wrapper --gradle-version 7.6.4
  GRADLE=./gradlew
fi

KEYSTORE=ks.keystore
if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair -v -keystore $KEYSTORE -storepass 123456 -keypass 123456 \
    -alias killsound -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=KillSound, OU=App, O=Me, L=SZ, S=GD, C=CN"
fi
cat > gradle.properties <<EOF
android.useAndroidX=true
storeFile=$PWD/$KEYSTORE
storePassword=123456
keyAlias=killsound
keyPassword=123456
EOF

"$GRADLE" assembleRelease --no-daemon
cp app/build/outputs/apk/release/app-release.apk 击杀音效反馈.apk
echo "✅ 已生成：$PWD/击杀音效反馈.apk"