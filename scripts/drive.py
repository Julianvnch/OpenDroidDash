#!/usr/bin/env python3
"""Plays a simulated drive on Null Island (the demo map) in the emulator, one GPS point per second.

Usage: drive.py [emulator-5580] [drive 0-39] [from second] [seconds]
"""
import pathlib
import subprocess
import sys
import time

defaults = ["emulator-5580", "3", "0", "300"]
arguments = sys.argv[1:] + defaults[len(sys.argv) - 1:]
serial = arguments[0]
drive, start, length = (int(v) for v in arguments[1:4])
data = pathlib.Path(__file__).parent.parent / "app/src/test/resources/fahrten.csv"
points = [line.split(";", 5) for line in data.read_text(encoding="utf-8").splitlines() if line.startswith(f"{drive};")]
shown = None
for _, lat, lon, kmh, limit, street in points[start:start + length]:
    began = time.time()
    # The help text of the emulator says knots, but it passes the number on as metres per second.
    subprocess.run(["adb", "-s", serial, "emu", "geo", "fix", lon, lat, "100", "8", str(round(int(kmh) / 3.6, 1))],
                   stdout=subprocess.DEVNULL, check=True)
    if (street, limit) != shown:
        shown = street, limit
        print(street or "(no name)", "- limit", {"0": "unknown", "255": "none", "?": "depends on time"}.get(limit, limit), flush=True)
    time.sleep(max(0, 1 - (time.time() - began)))
