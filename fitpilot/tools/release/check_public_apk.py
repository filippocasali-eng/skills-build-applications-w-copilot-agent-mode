#!/usr/bin/env python3
"""Fails if a built APK carries personal data meant to stay local.

usage: python3 -I tools/release/check_public_apk.py <apk> [<apk> ...]

Checks the real artifact, not the source tree:
  * no personal preset (assets/profile_preset.json or any file named like it);
  * no file whose path contains "personal/" or "fixtures/personal";
  * no JSON/text asset with profile-like keys together (name + age + weight + limitations), which is what a
    personal preset looks like whatever its name.
Prints one line per problem and exits 1 if any; prints the checked count and exits 0 otherwise.
"""
import json
import sys
import zipfile

FORBIDDEN_NAMES = ("profile_preset",)
PROFILE_KEYS = {"name", "age", "weightKg", "limitations"}


def problems(path):
    out = []
    with zipfile.ZipFile(path) as z:
        for n in z.namelist():
            low = n.lower()
            if any(f in low for f in FORBIDDEN_NAMES) or "personal/" in low:
                out.append(f"{path}: file personale nel pacchetto: {n}")
                continue
            if low.startswith("assets/") and low.endswith(".json"):
                try:
                    data = json.loads(z.read(n).decode("utf-8"))
                except Exception:
                    continue
                if isinstance(data, dict) and PROFILE_KEYS <= set(data.keys()):
                    out.append(f"{path}: asset con forma di profilo personale: {n}")
        return out, len(z.namelist())


def main(argv):
    if not argv:
        print(__doc__)
        return 2
    bad = []
    for apk in argv:
        p, count = problems(apk)
        bad += p
        print(f"controllati {count} file in {apk}")
    for line in bad:
        print(line)
    print("APK PUBBLICO OK" if not bad else "APK PUBBLICO NON OK")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
