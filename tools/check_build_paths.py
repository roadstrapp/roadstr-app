#!/usr/bin/env python3
"""Fails when a release artifact contains a path of the machine that built it.

The compiled libraries can record the directories they were built from, so every
file is searched, including what is packed inside the APKs: nested archives and
the owner fields of tar members.

    check_build_paths.py FILE [FILE ...]
"""

import gzip
import io
import lzma
import os
import sys
import tarfile
import zipfile

MAX_DEPTH = 6


def local_markers():
    """The byte strings that must not appear, and the account name for tar owners."""
    user = os.environ.get("USER") or os.environ.get("LOGNAME") or ""
    paths = set()
    home = os.environ.get("HOME", "").rstrip("/")
    if home:
        paths.add(home + "/")
    if user and user != "root":
        paths.add(f"/{user}/")
    markers = [path.encode(encoding) for path in paths for encoding in ("utf-8", "utf-16-le")]
    return markers, user if user != "root" else ""


def scan(name, data, markers, user, found, depth=0):
    if any(marker in data for marker in markers):
        found.append(f"{name}: contains a local path")
    if depth >= MAX_DEPTH:
        return
    if data[:4] == b"PK\x03\x04":
        try:
            with zipfile.ZipFile(io.BytesIO(data)) as archive:
                for entry in archive.infolist():
                    scan(f"{name}!{entry.filename}", archive.read(entry), markers, user, found, depth + 1)
        except zipfile.BadZipFile:
            found.append(f"{name}: looks like a zip archive but cannot be read")
    elif data[:2] == b"\x1f\x8b":
        try:
            scan(f"{name}!gzip", gzip.decompress(data), markers, user, found, depth + 1)
        except (OSError, EOFError):
            found.append(f"{name}: looks like gzip data but cannot be read")
    elif data[:6] == b"\xfd7zXZ\x00":
        try:
            scan(f"{name}!xz", lzma.decompress(data), markers, user, found, depth + 1)
        except lzma.LZMAError:
            found.append(f"{name}: looks like xz data but cannot be read")
    elif data[257:262] == b"ustar":
        with tarfile.open(fileobj=io.BytesIO(data)) as archive:
            for member in archive:
                if user and user in (member.uname, member.gname):
                    found.append(f"{name}!{member.name}: tar owner is a local account")
                if member.isfile():
                    content = archive.extractfile(member).read()
                    scan(f"{name}!{member.name}", content, markers, user, found, depth + 1)


def main(paths):
    if not paths:
        print("usage: check_build_paths.py FILE [FILE ...]", file=sys.stderr)
        return 2
    markers, user = local_markers()
    found = []
    for path in paths:
        with open(path, "rb") as handle:
            scan(os.path.basename(path), handle.read(), markers, user, found)
    for line in found:
        print(f"build-path check: {line}", file=sys.stderr)
    if found:
        return 1
    print(f"build-path check passed: {len(paths)} file(s)")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
