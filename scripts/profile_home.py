#!/usr/bin/env python3
"""Measure home scrolling on a connected Android device without changing its progress.

Keep the device awake and unlocked. Compare the same device, build type and saved
progress; gfxinfo's jank percentage is diagnostic, not a universal pass threshold.
"""
import argparse
import json
import re
import subprocess
import time
from pathlib import Path

PKG = "dev.icerock.parking.assistant"
ACTIVITY = PKG + "/ru.alex009.apps.parking.assistant.MainActivity"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial", required=True)
    parser.add_argument("--output", required=True, type=Path)
    parser.add_argument("--runs", type=int, default=3)
    args = parser.parse_args()
    if args.runs < 1:
        parser.error("--runs must be positive")
    args.output.mkdir(parents=True, exist_ok=True)

    def adb(*parts):
        return subprocess.check_output(["adb", "-s", args.serial, *parts], timeout=60).decode().replace("\r", "")

    if "state=ON" not in adb("shell", "dumpsys", "power"):
        raise RuntimeError("Turn on and unlock the device before profiling")
    # Honour the device's current resolution, including an explicit wm override.
    sizes = re.findall(r"(\d+)x(\d+)", adb("shell", "wm", "size"))
    width, height = map(int, sizes[-1])
    report = {
        "model": adb("shell", "getprop", "ro.product.model").strip(),
        "android": adb("shell", "getprop", "ro.build.version.release").strip(),
        "size": [width, height],
        "runs": [],
    }
    for index in range(args.runs):
        adb("shell", "am", "force-stop", PKG)
        launch = adb("shell", "am", "start", "-W", "-n", ACTIVITY)
        time.sleep(2)  # Finish car movement and initial auto-scroll before measuring gestures.
        (args.output / f"launch-{index}.txt").write_text(launch)
        processes = adb("shell", "ps")
        pid = next(line.split()[1] for line in processes.splitlines() if line.split()[-1] == PKG)
        adb("shell", "dumpsys", "gfxinfo", PKG, "reset")
        for start, end in ((.81, .29), (.30, .81)) * 2:
            adb("shell", "input", "swipe", str(width // 2), str(int(height * start)),
                str(width // 2), str(int(height * end)), "500")
        time.sleep(1)
        frames = adb("shell", "dumpsys", "gfxinfo", PKG, "framestats")
        (args.output / f"frames-{index}.txt").write_text(frames)
        logs = adb("logcat", "-d", "-v", "threadtime", "-s", "Choreographer:I", "art:I", "AndroidRuntime:E")
        logs = "\n".join(line for line in logs.splitlines() if len(line.split()) > 2 and line.split()[2] == pid)
        (args.output / f"logcat-{index}.txt").write_text(logs + "\n")

        def number(pattern):
            match = re.search(pattern, frames)
            if not match:
                raise RuntimeError("No frame statistics; check that home is visible and unlocked")
            return float(match[1])

        run = {
            "launchMs": int(re.search(r"ThisTime: (\d+)", launch)[1]),
            "frames": int(number(r"Total frames rendered: (\d+)")),
            "jankyPercent": number(r"Janky frames: \d+ \(([\d.]+)%\)"),
            "p90Ms": number(r"90th percentile: (\d+)ms"),
            "p95Ms": number(r"95th percentile: (\d+)ms"),
            "p99Ms": number(r"99th percentile: (\d+)ms"),
        }
        report["runs"].append(run)
        print(json.dumps(run), flush=True)
    (args.output / "summary.json").write_text(json.dumps(report, indent=2) + "\n")


if __name__ == "__main__":
    main()
