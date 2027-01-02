#!/usr/bin/env python3
"""Builds NetKeeper's offline ad-block assets from upstream hosts files.

Usage (from the repository root):

    python3 scripts/generate_adblock_lists.py \
        --stevenblack /path/to/StevenBlack/hosts \
        --tracking /path/to/blocklistproject/tracking.txt \
        --scam /path/to/blocklistproject/scam.txt

The output is plain one-domain-per-line text (comments start with '#') so the
on-device engine can load it quickly with a minimal parser and small APK size.
"""

from __future__ import annotations

import argparse
import os
import re

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DEFAULT_OUT = os.path.join(ROOT, "app", "src", "main", "assets")

HOSTS_ADDRESSES = {"0.0.0.0", "127.0.0.1", "::", "::0", "::1"}
IGNORED_HOSTS = {
    "localhost",
    "localhost.localdomain",
    "local",
    "broadcasthost",
    "ip6-localhost",
    "ip6-loopback",
    "ip6-localnet",
    "ip6-mcastprefix",
    "ip6-allnodes",
    "ip6-allrouters",
    "ip6-allhosts",
}
DOMAIN_RE = re.compile(r"^[a-z0-9](?:[a-z0-9._-]*[a-z0-9])?$")
IPV4_RE = re.compile(r"^\d{1,3}(?:\.\d{1,3}){3}$")
MAX_DOMAIN_LENGTH = 253


def parse_hosts_file(path: str) -> set[str]:
    domains: set[str] = set()
    with open(path, "r", encoding="utf-8", errors="replace") as handle:
        for raw in handle:
            line = raw.split("#", 1)[0].strip()
            if not line:
                continue
            tokens = line.split()
            candidate = tokens[1] if len(tokens) >= 2 and tokens[0] in HOSTS_ADDRESSES else tokens[0]
            value = candidate.strip().lower().rstrip(".")
            if not value or len(value) > MAX_DOMAIN_LENGTH:
                continue
            if value in IGNORED_HOSTS or "." not in value:
                continue
            if IPV4_RE.match(value) or ":" in value or "/" in value:
                continue
            if not DOMAIN_RE.match(value):
                continue
            domains.add(value)
    return domains


def write_asset(path: str, header: list[str], domains: set[str]) -> None:
    ordered = sorted(domains)
    with open(path, "w", encoding="utf-8", newline="\n") as handle:
        for line in header:
            handle.write(f"# {line}\n")
        handle.write(f"# Domains: {len(ordered)}\n")
        handle.write("\n".join(ordered))
        handle.write("\n")
    print(f"wrote {path}: {len(ordered)} domains, {os.path.getsize(path)} bytes")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--stevenblack", required=True, help="StevenBlack unified hosts file")
    parser.add_argument("--tracking", required=True, help="Block List Project tracking hosts file")
    parser.add_argument("--scam", required=True, help="Block List Project scam hosts file")
    parser.add_argument("--out-dir", default=DEFAULT_OUT, help="Directory for generated assets")
    args = parser.parse_args()

    standard = parse_hosts_file(args.stevenblack)
    tracking = parse_hosts_file(args.tracking)
    scam = parse_hosts_file(args.scam)
    strict = standard | tracking | scam

    os.makedirs(args.out_dir, exist_ok=True)
    write_asset(
        os.path.join(args.out_dir, "adblock_standard.txt"),
        [
            "NetKeeper Ad Block - Standard filter",
            "StevenBlack unified hosts (adware, malware and tracking; MIT-style community list)",
            "Source: https://github.com/StevenBlack/hosts",
        ],
        standard,
    )
    write_asset(
        os.path.join(args.out_dir, "adblock_strict.txt"),
        [
            "NetKeeper Ad Block - Strict filter",
            "StevenBlack unified hosts + The Block List Project tracking and scam lists (MIT)",
            "Sources: https://github.com/StevenBlack/hosts, https://github.com/blocklistproject/Lists",
        ],
        strict,
    )


if __name__ == "__main__":
    main()
