#!/usr/bin/env python3
"""beta5: DL3 Wireless CarPlay + AA 1.1.0-beta.5 (NEMESIS 1.0.99.5) from the signed beta4 component.

What changes (owner's decision after the car test, 2026-11-30): beta4's test setting pascd_display_speed is
removed (CarPlay showed the cluster speed only without GPS; on open roads the iPhone shows its own GPS speed),
and the CarPlay TBT side phrases take synonyms (고가차도/고가도로, 좌측/우측/왼쪽/오른쪽, 지하차도 왼쪽/오른쪽).
Source: lunenk/DL3HEV-Nemesis-CarPlay-TBT, branch claude/project-thread-48ydph; the hooks.jar is that
branch's CI build (dl3-rc10-build.yml), checked here by its sha256.

Only hooks.jar, mod.json (version, texts), settings.json (the setting removed: beta3's settings.json again)
and NEMESIS.data (version, texts) change; recipes, files and patches keep beta4's bytes. Same id and signer
(the 1.0.1 release key), so 1.0.1, 1.0.2, beta2, beta3 and beta4 update in place. DL3 Stock AP stays beta2's.

    python3 dl3-setup/tools/carplay_beta5_component.py --key ~/dl3-signing-keys/hmgapi-mod/carplay-1.0.1.key.pem \\
        --hooks hooks.jar --hooks-sha <sha256>

Claude (Anthropic), 2026-11-30.
"""
import argparse
import json
from pathlib import Path

from cryptography.hazmat.primitives import serialization

import carplay_component as base
import stock_ap_component as beta2

SOURCE = base.REPO / "releases/dl3-components-1.1.0-beta.4"
BETA3 = base.REPO / "releases/dl3-components-1.1.0-beta.3"
OUTPUT = base.REPO / "releases/dl3-components-1.1.0-beta.5"
OLD_MOD, MOD_VERSION = "1.1.0-beta.4", "1.1.0-beta.5"
OLD_PACKAGE, PACKAGE_VERSION = "1.0.99.4", "1.0.99.5"
OLD_BETA = "시험판(beta4). 1.0.1~beta3을 업데이트합니다(같은 서명). 내장 Wi-Fi·AA·계기판 속도는 실차 미확인."
# NEMESIS shows at most 256 characters
NEW_BETA = "시험판(beta5). 1.0.1~beta4 업데이트(같은 서명). 속도 시험 설정 제거. 내장 Wi-Fi·AA 실차 미확인."


def wrapped(zip_bytes):
    w = base.unpack(zip_bytes)
    return w, base.unpack(w["mod/package.zip"])


def carplay(wrapper_zip, beta3_zip, key, hooks):
    wrapper = base.unpack(wrapper_zip)
    mod = base.unpack(wrapper["mod/package.zip"])
    unsigned = {n: b for n, b in mod.items() if not n.startswith("META-HMGAPI/")}
    if base.sign(unsigned, key, OLD_MOD) != wrapper["mod/package.zip"]:
        raise ValueError("Re-signing beta4 doesn't give the committed mod: wrong key or input")
    m = json.loads(unsigned["mod.json"])
    if m["version"] != OLD_MOD or OLD_BETA not in m["description"]:
        raise ValueError("Not the beta4 CarPlay + AA mod")
    m.update(version=MOD_VERSION, description=m["description"].replace(OLD_BETA, NEW_BETA))
    unsigned["mod.json"] = (json.dumps(m, ensure_ascii=False, indent=2) + "\n").encode()
    # the setting goes: beta3's settings.json, byte for byte
    _, b3 = wrapped(beta3_zip)
    old = [s["key"] for s in json.loads(unsigned["settings.json"])["settings"]]
    new = [s["key"] for s in json.loads(b3["settings.json"])["settings"]]
    if [k for k in old if k != "pascd_display_speed"] != new or "pascd_display_speed" not in old:
        raise ValueError("beta4's settings aren't beta3's plus pascd_display_speed")
    unsigned["settings.json"] = b3["settings.json"]
    unsigned["hooks.jar"] = hooks
    wrapper["mod/package.zip"] = base.sign(unsigned, key, MOD_VERSION, base.MOD)
    meta = wrapper["NEMESIS.data"]
    meta = base.replace_once(meta, f"\npackage-version={OLD_PACKAGE}\n", f"\npackage-version={PACKAGE_VERSION}\n")
    meta = base.replace_once(meta, OLD_BETA, NEW_BETA)
    wrapper["NEMESIS.data"] = meta
    return base.pack(wrapper)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--key", type=Path, required=True)
    ap.add_argument("--hooks", type=Path, required=True, help="hooks.jar from the CI build")
    ap.add_argument("--hooks-sha", required=True, help="its sha256 as the CI log prints it")
    a = ap.parse_args()
    key = serialization.load_pem_private_key(a.key.read_bytes(), password=None)
    public = key.public_key().public_bytes(serialization.Encoding.DER, serialization.PublicFormat.SubjectPublicKeyInfo)
    if base.sha(public) != base.SIGNER_SHA:
        raise SystemExit("Not the DL3 Wireless CarPlay 1.0.1 release key")
    hooks = a.hooks.read_bytes()
    if base.sha(hooks) != a.hooks_sha:
        raise SystemExit("hooks.jar is not the CI build")
    def sums(d):
        return dict(reversed(line.split("  ")) for line in (d / "SHA256SUMS").read_text().splitlines())
    s4, s3 = sums(SOURCE), sums(BETA3)
    src = (SOURCE / base.CARPLAY_ZIP).read_bytes()
    b3 = (BETA3 / base.CARPLAY_ZIP).read_bytes()
    stock = (SOURCE / (beta2.STOCK + ".zip")).read_bytes()
    if base.sha(src) != s4[base.CARPLAY_ZIP] or base.sha(stock) != s4[beta2.STOCK + ".zip"] or base.sha(b3) != s3[base.CARPLAY_ZIP]:
        raise SystemExit("Not the committed beta4 and beta3 components")
    files = {base.CARPLAY_ZIP: carplay(src, b3, key, hooks), beta2.STOCK + ".zip": stock}
    files["SHA256SUMS"] = "".join(f"{base.sha(b)}  {n}\n" for n, b in sorted(files.items())).encode()
    OUTPUT.mkdir(parents=True, exist_ok=True)
    for name, data in files.items():
        (OUTPUT / name).write_bytes(data)
    print(files["SHA256SUMS"].decode(), end="")


if __name__ == "__main__":
    main()
