#!/usr/bin/env python3
"""Regression test for VANTA-specific yt-dlp Android bridge option mapping."""
from __future__ import annotations

import importlib.util
import sys
import types
from pathlib import Path

runner_path = Path(sys.argv[1]) if len(sys.argv) > 1 else None
service_path = Path(sys.argv[2]) if len(sys.argv) > 2 else None
if runner_path is None or not runner_path.is_file() or service_path is None or not service_path.is_file():
    raise SystemExit("usage: test_ytdlp_bridge_patch.py PATH_TO_ytdlp_runner.py PATH_TO_VantaDownloadService.kt")

# The bridge only needs yt_dlp at import time. The actual library is built for
# Android in this workflow, so use a stub for this host-side parser test.
sys.modules.setdefault("yt_dlp", types.ModuleType("yt_dlp"))
spec = importlib.util.spec_from_file_location("vanta_ytdlp_runner", runner_path)
if spec is None or spec.loader is None:
    raise SystemExit("could not load yt-dlp Android bridge")
runner = importlib.util.module_from_spec(spec)
spec.loader.exec_module(runner)

options = runner._cli_to_opts([
    "-f", "best",
    "--format-sort", "vcodec:h264,res:1080,br,fps",
    "--format-sort-force",
    "--retries", "3",
    "--socket-timeout", "30",
])

expected_sort = ["vcodec:h264", "res:1080", "br", "fps"]
assert options.get("format_sort") == expected_sort, options.get("format_sort")
assert options.get("format_sort_force") is True
assert options.get("retries") == 3 and isinstance(options.get("retries"), int)
assert options.get("socket_timeout") == 30.0 and isinstance(options.get("socket_timeout"), float)
service_source = service_path.read_text(encoding="utf-8")
assert 'return "best[height<=' not in service_source
assert '"best"' in service_source
assert 'request.addOption("--format-sort", "vcodec:h264,res:$qualityCap,br,fps")' in service_source
print("VANTA yt-dlp bridge options and portrait-safe quality policy passed")
