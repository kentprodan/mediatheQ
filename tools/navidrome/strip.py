"""Strips secrets and machine details from a recorded Subsonic response (stdin -> stdout)."""
import json
import re
import sys

SECRET_KEYS = {"t", "s", "u", "p", "apiKey", "token", "salt"}
HOST = re.compile(r"(https?://)[^/\"\s]+")
PATH = re.compile(r"[A-Za-z]:[\\/][^\"]*?[\\/]music[\\/]")


def clean(value):
    if isinstance(value, dict):
        return {k: clean(v) for k, v in value.items() if k not in SECRET_KEYS}
    if isinstance(value, list):
        return [clean(v) for v in value]
    if isinstance(value, str):
        return PATH.sub("/music/", HOST.sub(r"\1test-host", value))
    return value


json.dump(clean(json.load(sys.stdin)), sys.stdout, indent=2, ensure_ascii=False)
sys.stdout.write("\n")
