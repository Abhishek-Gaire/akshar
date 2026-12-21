#!/usr/bin/env bash
# Copyright (C) 2026 The Akshar Contributors
# SPDX-License-Identifier: Apache-2.0
#
# Host helper for real Android device profiling (APK/AAB size dissection, optional
# sideloading of experimental v5_tiny weights to app-local storage, running
# AksharTransliterationProfilingTest, and capturing dumpsys meminfo / batterystats / thermal).

set -euo pipefail

PKG="${AKSHAR_PACKAGE:-org.projectakshar.keyboard}"
MODEL_DEVICE_DIR="/sdcard/Android/data/${PKG}/files/experimental_models/v5_tiny"
TEST_CLASS="dev.patrickgold.florisboard.ime.nlp.nepali.AksharTransliterationProfilingTest"

usage() {
  cat <<EOF
Usage: $0 <command> [args]

Commands:
  apk-size <artifact.apk|artifact.aab>   Dissect compressed/uncompressed sizes (libfl_native.so, dict, dex)
  push-model <local-v5-tiny-dir>         Push local s2s.tlmw + model.meta to device for Arch D profiling
  clean-model                            Remove sideloaded experimental model weights from device
  run-instrumentation [gradle-task]      Run AksharTransliterationProfilingTest + capture meminfo/battery/thermal
                                         (default task: :app:connectedOfflineDebugAndroidTest)
EOF
}

cmd_apk_size() {
  local artifact="$1"
  python3 - "$artifact" <<'PY'
import sys, zipfile, pathlib
from collections import defaultdict

p = pathlib.Path(sys.argv[1])
if not p.is_file():
    sys.exit(f"Artifact not found: {p}")

total_file = p.stat().st_size
buckets = defaultdict(lambda: [0, 0, 0])  # count, raw, comp
native_libs = []
dicts = []

with zipfile.ZipFile(p, "r") as zf:
    for info in zf.infolist():
        n = info.filename
        raw = info.file_size
        comp = info.compress_size
        if n.endswith(".so"):
            b = "native_libs (.so)"
            native_libs.append((n, raw, comp, info.compress_type))
        elif "ime/dict/" in n:
            b = "dictionaries"
            dicts.append((n, raw, comp, info.compress_type))
        elif n.endswith(".dex"):
            b = "dex"
        elif n.startswith("assets/") or "/assets/" in n:
            b = "other_assets"
        elif n.startswith("res/") or "/res/" in n or n.endswith(".arsc") or n.endswith(".pb"):
            b = "resources"
        else:
            b = "meta_other"
        buckets[b][0] += 1
        buckets[b][1] += raw
        buckets[b][2] += comp

print(f"Artifact: {p.name} ({total_file:,} B / {total_file/1048576:.2f} MiB)")
print("\nCategory Breakdown:")
print(f"  {'Category':22s} | {'Files':>5s} | {'Uncompressed':>14s} | {'Stored/Comp':>14s}")
print("  " + "-" * 64)
tot_raw = tot_comp = 0
for k, (cnt, raw, comp) in sorted(buckets.items(), key=lambda kv: -kv[1][2]):
    tot_raw += raw; tot_comp += comp
    print(f"  {k:22s} | {cnt:5d} | {raw:11,d} B | {comp:11,d} B")
print("  " + "-" * 64)
print(f"  {'TOTAL entries':22s} | {'':5s} | {tot_raw:11,d} B | {tot_comp:11,d} B")

print("\nNative Libraries (.so):")
for n, raw, comp, m in sorted(native_libs):
    print(f"  {n:46s} raw={raw:9,d} B  stored={comp:9,d} B  method={m}")

print("\nDictionary Assets:")
for n, raw, comp, m in sorted(dicts):
    print(f"  {n:46s} raw={raw:9,d} B  stored={comp:9,d} B  method={m}")
PY
}

cmd_push_model() {
  local src_dir="$1"
  if [[ ! -f "$src_dir/s2s.tlmw" || ! -f "$src_dir/model.meta" ]]; then
    echo "Error: $src_dir must contain s2s.tlmw and model.meta" >&2
    exit 1
  fi
  adb shell "mkdir -p '$MODEL_DEVICE_DIR'"
  adb push "$src_dir/s2s.tlmw" "$MODEL_DEVICE_DIR/s2s.tlmw"
  adb push "$src_dir/model.meta" "$MODEL_DEVICE_DIR/model.meta"
  echo "Pushed experimental model to $MODEL_DEVICE_DIR (strictly local device storage, never bundled in APK)."
}

cmd_clean_model() {
  adb shell "rm -rf '$MODEL_DEVICE_DIR'"
  echo "Removed $MODEL_DEVICE_DIR from device."
}

cmd_run_instrumentation() {
  local task="${1:-:app:connectedOfflineDebugAndroidTest}"
  local out_dir="build/android-profile-$(date +%Y%m%d-%H%M%S)"
  mkdir -p "$out_dir"

  echo "=== Device Info ===" | tee "$out_dir/device.txt"
  adb shell getprop ro.product.manufacturer | tee -a "$out_dir/device.txt"
  adb shell getprop ro.product.model | tee -a "$out_dir/device.txt"
  adb shell getprop ro.build.version.release | tee -a "$out_dir/device.txt"
  adb shell getprop ro.product.cpu.abilist | tee -a "$out_dir/device.txt"

  echo "=== Resetting batterystats & capturing pre-run thermal/meminfo ==="
  adb shell dumpsys batterystats --reset || true
  adb shell dumpsys thermalservice > "$out_dir/thermal_before.txt" 2>&1 || true
  adb shell dumpsys meminfo "$PKG" > "$out_dir/meminfo_before.txt" 2>&1 || true

  echo "=== Running Android instrumentation profiling test ==="
  ./gradlew "$task" \
    "-Pandroid.testInstrumentationRunnerArguments.class=${TEST_CLASS}" \
    | tee "$out_dir/gradle_instrumentation.log"

  echo "=== Capturing post-run meminfo, batterystats & thermal ==="
  adb shell dumpsys meminfo "$PKG" > "$out_dir/meminfo_after.txt" 2>&1 || true
  adb shell dumpsys batterystats "$PKG" > "$out_dir/batterystats_after.txt" 2>&1 || true
  adb shell dumpsys thermalservice > "$out_dir/thermal_after.txt" 2>&1 || true

  echo "=== Pulling structured JSON device profile ==="
  adb pull "/sdcard/Android/data/${PKG}/files/akshar_device_profile.json" "$out_dir/akshar_device_profile.json" || true
  echo "Profile artifacts written to: $out_dir"
}

case "${1:-}" in
  apk-size)
    shift; [[ $# -ge 1 ]] || { usage; exit 1; }
    cmd_apk_size "$1"
    ;;
  push-model)
    shift; [[ $# -ge 1 ]] || { usage; exit 1; }
    cmd_push_model "$1"
    ;;
  clean-model)
    cmd_clean_model
    ;;
  run-instrumentation)
    shift
    cmd_run_instrumentation "${1:-:app:connectedOfflineDebugAndroidTest}"
    ;;
  *)
    usage
    exit 1
    ;;
esac
