#!/usr/bin/env python3
"""DL3 Wireless CarPlay + AA 1.1.0-beta.7 (NEMESIS 1.0.99.7) from the signed beta6 component (Suite 1.1.0-beta.7).

What changes (owner's report, 2026-12-01: "now and then CarPlay connects but the media screen comes up instead of
switching; the source before was always CarPlay"): a new setting dl3_resume_carplay (default on). After a start, a
wireless CarPlay session on a new drive, whose last drive was spent on CarPlay, asks the car's mode service for
CarPlay once if the car isn't on it 3 s after the session starts. Source: lunenk/DL3HEV-Nemesis-CarPlay-TBT, branch
claude/project-thread-tprpya (dipo/ConnectResume, Bridge); the hooks.jar is that branch's CI build
(dl3-rc10-build.yml), checked here by its sha256.

Only hooks.jar, settings.json (the one new entry, after dl3_always_near), mod.json (version, text) and NEMESIS.data
(version, text) change; recipes, files and patches keep beta6's bytes. Same id and signer (the 1.0.1 release key), so
1.0.1 to beta6 update in place. Not part of a Suite USB yet: a single-package USB, as LAN AP 1.1.0-beta.2 was.

    python3 dl3-setup/tools/carplay_beta7_component.py --key ~/dl3-signing-keys/hmgapi-mod/carplay-1.0.1.key.pem \\
        --hooks hooks.jar --hooks-sha <sha256> --setting <DL3HEV>/dl3-rc10/wireless-carplay-aa/settings.json

Claude (Anthropic), 2026-12-01. Not checked in a car.
"""
import argparse
import json
from pathlib import Path

from cryptography.hazmat.primitives import serialization

import carplay_component as base

SOURCE = base.REPO / "releases/dl3-components-1.1.0-beta.7"
OUTPUT = base.REPO / "releases/carplay-aa-1.1.0-beta.7"
OLD_MOD, MOD_VERSION = "1.1.0-beta.6", "1.1.0-beta.7"
OLD_PACKAGE, PACKAGE_VERSION = "1.0.99.6", "1.0.99.7"
OLD_BETA = "시험판(beta6). ~beta5 업데이트(같은 서명). NEMESIS 1.17.1 이상. 내장 Wi-Fi·AA 실차 미확인."
# NEMESIS shows at most 256 characters
NEW_BETA = "시험판(beta7). ~beta6 업데이트(같은 서명). NEMESIS 1.17.1 이상. 시동 후 CarPlay 복귀."
NEW_KEY, AFTER = "dl3_resume_carplay", "dl3_always_near"
USB_DATA = """[nemesis]
version=1.1
type=list
os="any"
models="any"

[package.0]
path=packages/hmgapi.k5-dl3-usb-carplay.zip
name=DL3 Wireless CarPlay + AA
short-desc="CarPlay + AA 1.1.0-beta.7(시험판): 시동 후 CarPlay 자동 복귀"
published=2026-12-01
"""


def carplay(wrapper_zip, key, hooks, entry):
    wrapper = base.unpack(wrapper_zip)
    mod = base.unpack(wrapper["mod/package.zip"])
    unsigned = {n: b for n, b in mod.items() if not n.startswith("META-HMGAPI/")}
    if base.sign(unsigned, key, OLD_MOD) != wrapper["mod/package.zip"]:
        raise ValueError("Re-signing beta6 doesn't give the committed mod: wrong key or input")
    m = json.loads(unsigned["mod.json"])
    if m["version"] != OLD_MOD or OLD_BETA not in m["description"]:
        raise ValueError("Not the beta6 CarPlay + AA mod")
    m.update(version=MOD_VERSION, description=m["description"].replace(OLD_BETA, NEW_BETA))
    unsigned["mod.json"] = (json.dumps(m, ensure_ascii=False, indent=2) + "\n").encode()
    s = json.loads(unsigned["settings.json"])
    keys = [e["key"] for e in s["settings"]]
    if NEW_KEY in keys or AFTER not in keys:
        raise ValueError("beta6's settings already have the new one, or lack its anchor")
    s["settings"].insert(keys.index(AFTER) + 1, entry)
    unsigned["settings.json"] = (json.dumps(s, ensure_ascii=False, indent=2) + "\n").encode()
    unsigned["hooks.jar"] = hooks
    wrapper["mod/package.zip"] = base.sign(unsigned, key, MOD_VERSION, base.MOD)
    meta = wrapper["NEMESIS.data"]
    meta = base.replace_once(meta, f"\npackage-version={OLD_PACKAGE}\n", f"\npackage-version={PACKAGE_VERSION}\n")
    meta = base.replace_once(meta, OLD_BETA, NEW_BETA)
    # NEMESIS 1.17.1 counts code points: detailed-desc at most 256 (build_setup.descriptor_fields checks the same)
    text = meta.decode().split('detailed-desc="', 1)[1].split('"', 1)[0]
    if len(text) > 256:
        raise ValueError(f"detailed-desc is {len(text)} characters, NEMESIS allows 256")
    wrapper["NEMESIS.data"] = meta
    return base.pack(wrapper)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--key", type=Path, required=True)
    ap.add_argument("--hooks", type=Path, required=True, help="hooks.jar from the CI build")
    ap.add_argument("--hooks-sha", required=True, help="its sha256 as the CI log prints it")
    ap.add_argument("--setting", type=Path, required=True, help="the source settings.json (the new entry is taken from it)")
    a = ap.parse_args()
    key = serialization.load_pem_private_key(a.key.read_bytes(), password=None)
    public = key.public_key().public_bytes(serialization.Encoding.DER, serialization.PublicFormat.SubjectPublicKeyInfo)
    if base.sha(public) != base.SIGNER_SHA:
        raise SystemExit("Not the DL3 Wireless CarPlay 1.0.1 release key")
    hooks = a.hooks.read_bytes()
    if base.sha(hooks) != a.hooks_sha:
        raise SystemExit("hooks.jar is not the CI build")
    entry = [e for e in json.loads(a.setting.read_text())["settings"] if e["key"] == NEW_KEY]
    if len(entry) != 1:
        raise SystemExit(f"{NEW_KEY} not in {a.setting}")
    sums = dict(reversed(line.split("  ")) for line in (SOURCE / "SHA256SUMS").read_text().splitlines())
    src = (SOURCE / base.CARPLAY_ZIP).read_bytes()
    if base.sha(src) != sums[base.CARPLAY_ZIP]:
        raise SystemExit("Not the committed beta7 components")
    package = carplay(src, key, hooks, entry[0])
    usb = base.pack({"NEMESIS.data": USB_DATA.encode(), "packages/" + base.CARPLAY_ZIP: package})
    files = {"DL3-CarPlay-AA-1.1.0-beta.7-NEMESIS.zip": package, "DL3-CarPlay-AA-1.1.0-beta.7-USB.zip": usb}
    files["SHA256SUMS"] = "".join(f"{base.sha(b)}  {n}\n" for n, b in sorted(files.items())).encode()
    OUTPUT.mkdir(parents=True, exist_ok=True)
    for name, data in files.items():
        (OUTPUT / name).write_bytes(data)
    print(files["SHA256SUMS"].decode(), end="")


if __name__ == "__main__":
    main()
