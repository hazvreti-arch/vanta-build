#!/usr/bin/env python3
"""Patch the upstream yt-dlp Android bridge with typed retry and timeout options.

VANTA keeps the upstream library as a pinned git submodule. This patch is applied
only during the APK build so the local changes remain visible and reproducible.
"""
from __future__ import annotations

import sys
from pathlib import Path


MARKER = "# VANTA_RETRY_POLICY_2026_12"


def patch_runner(path: Path) -> None:
    source = path.read_text(encoding="utf-8")
    if MARKER in source:
        print("VANTA retry policy already applied")
        return

    flag_anchor = "    '--user-agent':          ('_user_agent',          True),\n"
    flag_replacement = flag_anchor + """    '--socket-timeout':       ('socket_timeout',        True),
    '--retries':              ('retries',               True),
    '--fragment-retries':     ('fragment_retries',      True),
    '--extractor-retries':    ('extractor_retries',     True),
    '--file-access-retries':  ('file_access_retries',   True),
    '--sleep-requests':       ('sleep_interval_requests', True),
"""
    if flag_anchor not in source:
        raise SystemExit("Could not find yt-dlp bridge option-map anchor; upstream source changed.")
    source = source.replace(flag_anchor, flag_replacement, 1)

    typed_anchor = """            elif key == '_user_agent':
                opts.setdefault('http_headers', {})['User-Agent'] = val
            elif key == '_audio_format':
"""
    typed_replacement = """            elif key == '_user_agent':
                opts.setdefault('http_headers', {})['User-Agent'] = val
            elif key in {
                'retries', 'fragment_retries', 'extractor_retries',
                'file_access_retries',
            }:
                opts[key] = int(val)
            elif key in {'socket_timeout', 'sleep_interval_requests'}:
                opts[key] = float(val)
            elif key == '_audio_format':
"""
    if typed_anchor not in source:
        raise SystemExit("Could not find yt-dlp bridge value-conversion anchor; upstream source changed.")
    source = source.replace(typed_anchor, typed_replacement, 1)

    return_anchor = """            i += 2
    return opts


# ---------------------------------------------------------------------------
# Public API"""
    return_replacement = """            i += 2

    # VANTA_RETRY_POLICY_2026_12
    # Conservative retries with exponential pauses. This reduces request bursts;
    # it does not attempt to defeat a site's access controls or rate limits.
    opts.setdefault('socket_timeout', 30.0)
    opts.setdefault('retries', 3)
    opts.setdefault('fragment_retries', 3)
    opts.setdefault('extractor_retries', 2)
    opts.setdefault('file_access_retries', 3)
    opts.setdefault('sleep_interval_requests', 0.75)
    opts.setdefault('retry_sleep_functions', {
        'http': lambda attempt: min(5.0 * (2 ** max(attempt - 1, 0)), 30.0),
        'fragment': lambda attempt: min(2.0 * (2 ** max(attempt - 1, 0)), 15.0),
        'file_access': lambda attempt: min(1.0 * (2 ** max(attempt - 1, 0)), 8.0),
        'extractor': lambda attempt: min(30.0 * (2 ** max(attempt - 1, 0)), 60.0),
    })
    return opts


# ---------------------------------------------------------------------------
# Public API"""
    if return_anchor not in source:
        raise SystemExit("Could not find yt-dlp bridge return anchor; upstream source changed.")
    source = source.replace(return_anchor, return_replacement, 1)

    path.write_text(source, encoding="utf-8")
    compile(source, str(path), "exec")
    print(f"Patched {path}")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("Usage: python patch_ytdlp_runner.py PATH_TO_ytdlp_runner.py")
    patch_runner(Path(sys.argv[1]))
