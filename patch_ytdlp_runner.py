#!/usr/bin/env python3
"""Apply VANTA's retry and format-selection options to the pinned yt-dlp Android bridge."""
from __future__ import annotations

import sys
from pathlib import Path

RETRY_MARKER = "# VANTA_RETRY_POLICY_2026_12"
FORMAT_SORT_MARKER = "# VANTA_FORMAT_SORT_OPTIONS_2026_12"
FORMAT_SORT_VALUE_MARKER = "# VANTA_FORMAT_SORT_VALUES_2026_12"


def patch_runner(path: Path) -> None:
    source = path.read_text(encoding="utf-8")
    changed = False

    if RETRY_MARKER not in source:
        flag_anchor = "    '--user-agent':          ('_user_agent',          True),\n"
        flag_replacement = flag_anchor + """    '--socket-timeout':       ('socket_timeout',          True),
    '--retries':              ('retries',                 True),
    '--fragment-retries':     ('fragment_retries',        True),
    '--extractor-retries':    ('extractor_retries',       True),
    '--file-access-retries':  ('file_access_retries',     True),
    '--sleep-requests':       ('sleep_interval_requests', True),
"""
        if flag_anchor not in source:
            raise SystemExit("yt-dlp bridge option-map anchor changed; patch needs review")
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
            raise SystemExit("yt-dlp bridge value-conversion anchor changed; patch needs review")
        source = source.replace(typed_anchor, typed_replacement, 1)

        return_anchor = (
            "            i += 2\n"
            "    return opts\n"
            "\n\n"
            "# ---------------------------------------------------------------------------\n"
            "# Public API"
        )
        return_replacement = """            i += 2

    # VANTA_RETRY_POLICY_2026_12
    # Conservative waits reduce bursts; they do not evade access controls.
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
            raise SystemExit("yt-dlp bridge return anchor changed; patch needs review")
        source = source.replace(return_anchor, return_replacement, 1)
        changed = True

    if FORMAT_SORT_MARKER not in source:
        sort_anchor = "    '--format':              ('format',              True),\n"
        sort_replacement = sort_anchor + """    # VANTA_FORMAT_SORT_OPTIONS_2026_12
    '--format-sort':          ('format_sort',         True),
    '--format-sort-force':    ('format_sort_force',   False),
"""
        if sort_anchor not in source:
            raise SystemExit("yt-dlp format option-map anchor changed; patch needs review")
        source = source.replace(sort_anchor, sort_replacement, 1)
        changed = True

    if FORMAT_SORT_VALUE_MARKER not in source:
        value_anchor = """            elif key in {
                'retries', 'fragment_retries', 'extractor_retries',
                'file_access_retries',
            }:
                opts[key] = int(val)
            elif key in {'socket_timeout', 'sleep_interval_requests'}:
                opts[key] = float(val)
"""
        value_replacement = """            # VANTA_FORMAT_SORT_VALUES_2026_12
            elif key == 'format_sort':
                opts[key] = [part.strip() for part in val.split(',') if part.strip()]
            elif key in {
                'retries', 'fragment_retries', 'extractor_retries',
                'file_access_retries',
            }:
                opts[key] = int(val)
            elif key in {'socket_timeout', 'sleep_interval_requests'}:
                opts[key] = float(val)
"""
        if value_anchor not in source:
            raise SystemExit("yt-dlp format-sort value conversion anchor changed; patch needs review")
        source = source.replace(value_anchor, value_replacement, 1)
        changed = True

    compile(source, str(path), "exec")
    if changed:
        path.write_text(source, encoding="utf-8")
        print(f"Patched {path}")
    else:
        print("VANTA yt-dlp bridge patches already applied")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("Usage: python patch_ytdlp_runner.py PATH_TO_ytdlp_runner.py")
    patch_runner(Path(sys.argv[1]))
