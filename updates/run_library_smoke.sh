#!/usr/bin/env bash
set -euo pipefail
adb logcat -c
trap 'adb logcat -d -t 6000 > smoke-logcat.txt || true' EXIT
adb install -r CadernoBiblicoPro/app/build/outputs/apk/debug/app-debug.apk
adb install -r CadernoBiblicoPro/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -r br.com.cadernobiblico.pro.test/br.com.cadernobiblico.pro.LibrarySmoke | tee smoke-result.txt
grep -F 'CBP_SMOKE_OK:' smoke-result.txt
grep -F 'INSTRUMENTATION_CODE: -1' smoke-result.txt
