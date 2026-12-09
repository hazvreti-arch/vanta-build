#!/usr/bin/env python3
"""Regression test for VANTA-specific yt-dlp Android bridge option mapping."""
from __future__ import annotations

import importlib.util
import sys
import types
from pathlib import Path

runner_path = Path(sys.argv[1]) if len(sys.argv) > 1 else None
if runner_path is None or not runner_path.is_file():
    raise SystemExit("usage: test_ytdlp_bridge_patch.py PATH_TO_ytdlp_runner.py")

# The bridge only needs yt_dlp at import time. The actual library is built for
# Android in this workflow, so use a stub for this host-side parser test.
sys.modules.setdefault("yt_dlp", types.ModuleType("yt_dlp"))
spec = importlib.util.spec_from_file_location("vanta_ytdlp_runner", runner_path)
if spec is None or spec.loader is None:
    raise SystemExit("could not load yt-dlp Android bridge")
runner = importlib.util.module_from_spec(spec)
spec.loader.exec_module(runner)

options = runner._cli_to_opts([
    "-f", "best[height<=1080]/best[width<=1080]",
    "--format-sort", "res:1080,vcodec:h264,br,fps",
    "--format-sort-force",
    "--retries", "3",
    "--socket-timeout", "30",
])

expected_sort = ["res:1080", "vcodec:h264", "br", "fps"]
assert options.get("format_sort") == expected_sort, options.get("format_sort")
assert options.get("format_sort_force") is True
assert options.get("retries") == 3 and isinstance(options.get("retries"), int)
assert options.get("socket_timeout") == 30.0 and isinstance(options.get("socket_timeout"), float)
print("VANTA yt-dlp bridge options passed")
