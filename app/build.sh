#!/usr/bin/env bash
# 桌球辅助 · Xposed 模块构建（无 Gradle）
set -euo pipefail
source /tmp/omnix-toolchain/env.sh
cd "$(dirname "$0")"
LIB=../lib/libxposed-api-102.jar
LEGACY=../lib/xposed-api-legacy.jar
OUT=out
rm -rf "$OUT"; mkdir -p "$OUT/classes" "$OUT/dex" "$OUT/gen"

echo "== R.java =="
aapt package -f -M src/main/AndroidManifest.xml -S src/main/res -A src/main/assets \
  -I "$ANDROID_JAR" -J "$OUT/gen" --custom-package com.liancan.billiardx

echo "== javac =="
javac -encoding UTF-8 -source 8 -target 8 -nowarn -classpath "$ANDROID_JAR:$LIB:$LEGACY" \
  -d "$OUT/classes" $(find src -name "*.java") $(find "$OUT/gen" -name "R.java")

echo "== d8 =="
java -cp "$D8_JAR" com.android.tools.r8.D8 --min-api 26 --no-desugaring \
  --output "$OUT/dex" $(find "$OUT/classes" -name "*.class")

echo "== aapt =="
# assets/xposed 下的元数据要展开到 APK 的 assets/xposed/
aapt package -f -M src/main/AndroidManifest.xml -S src/main/res -A src/main/assets \
  -I "$ANDROID_JAR" -F "$OUT/base.apk"
(cd "$OUT/dex" && zip -q ../base.apk classes.dex)

echo "== zipalign =="
zipalign -f 4 "$OUT/base.apk" "$OUT/aligned.apk"

echo "== sign =="
KS=debug.keystore
if [ ! -f "$KS" ]; then
  keytool -genkeypair -keystore "$KS" -alias billiardx -keyalg RSA -keysize 2048 \
    -validity 10000 -storepass dshdsh -keypass dshdsh \
    -dname "CN=DSH, OU=Mod, O=DSH, L=NA, ST=NA, C=CN" >/dev/null 2>&1
fi
apksigner sign --ks "$KS" --ks-pass pass:dshdsh --key-pass pass:dshdsh \
  --v1-signing-enabled true --v2-signing-enabled true \
  --out "$OUT/桌球辅助-xposed.apk" "$OUT/aligned.apk"
apksigner verify --print-certs "$OUT/桌球辅助-xposed.apk" | head -2
ls -l "$OUT/桌球辅助-xposed.apk"
