"""Treat versions and GitHub metadata as data, never as shell fragments."""
import argparse
import json
import re
import shutil
import subprocess
from pathlib import Path

VERSION = r"(?:0|[1-9][0-9]*)\.(?:0|[1-9][0-9]*)\.(?:0|[1-9][0-9]*)"
TAG = re.compile(rf"v{VERSION}")
RECORD = re.compile(r"<!-- myjournal-version-code: ([1-9][0-9]*) -->")
MAX_CODE = 2_100_000_000


def positive_code(value):
    if not re.fullmatch(r"[1-9][0-9]*", value):
        raise ValueError("versionCode floor/code must be a positive integer")
    code = int(value)
    if code > MAX_CODE:
        raise ValueError("versionCode exceeds Android limit")
    return code


def manifest(badging):
    first = badging.splitlines()[0] if badging else ""
    match = re.fullmatch(
        r"package: name='([^']+)' versionCode='([^']+)' versionName='([^']+)'(?: .*)?", first
    )
    if not match:
        raise ValueError("Cannot read APK package/version")
    package, code, version = match.groups()
    return package, positive_code(code), version


def inspect(path, aapt, kind, tag=None):
    package, code, version = manifest(subprocess.check_output([aapt, "dump", "badging", str(path)], text=True))
    if kind == "official":
        if not tag or not TAG.fullmatch(tag) or package != "com.myjournal" or version != tag[1:]:
            raise ValueError("Official APK does not match the requested tag/application ID")
    elif package != "com.myjournal.preview" or not re.fullmatch(VERSION + r"-preview", version):
        raise ValueError("Preview APK has an unexpected package or version")
    return code, version


def check_releases(releases, floor, tag, code):
    floor = positive_code(floor)
    for release in releases:
        if release["tag_name"] == tag:
            raise ValueError("The tag already has a Release (including drafts); refusing to replace it")
        if not any(asset["name"].endswith(".apk") for asset in release["assets"]):
            continue
        if release["draft"]:
            raise ValueError("Finish or discard the existing APK draft before starting another release")
        records = RECORD.findall(release["body"] or "")
        if len(records) != 1:
            raise ValueError("A published APK Release is missing an unambiguous versionCode marker")
        floor = max(floor, positive_code(records[0]))
    if code <= floor:
        raise ValueError(f"APK versionCode {code} must exceed current release/installed floor {floor}")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("kind", choices=("official", "preview"))
    paths = parser.add_mutually_exclusive_group(required=True)
    paths.add_argument("--apk", type=Path)
    paths.add_argument("--directory", type=Path)
    parser.add_argument("--copy-to", type=Path)
    parser.add_argument("--aapt", required=True)
    parser.add_argument("--tag")
    parser.add_argument("--floor")
    parser.add_argument("--releases", type=Path)
    args = parser.parse_args()
    try:
        if args.directory:
            paths = sorted(args.directory.glob("*.apk"))
            if len(paths) != 1 or paths[0].is_symlink():
                raise ValueError("Expected exactly one APK output")
            path = paths[0]
        else:
            path = args.apk
        code, version = inspect(path, args.aapt, args.kind, args.tag)
        if args.releases:
            check_releases(json.loads(args.releases.read_text()), args.floor or "", args.tag, code)
        if args.copy_to:
            args.copy_to.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(path, args.copy_to)
        print(f"{code} {version}")
    except (ValueError, OSError, subprocess.CalledProcessError) as exc:
        parser.exit(1, f"{exc}\n")


if __name__ == "__main__":
    main()
