#!/usr/bin/env python3
"""beta7: every package refuses NEMESIS older than 1.17.1 (owner's instruction, 2026-12-01: "never install on 1.16").

NEMESIS's usb-handler has package-version = the NEMESIS version, and NEMESIS 1.16.7-1.16.9 already compare depends
versions (meta_deps_unmet), so a depends item usb-handler@>=1.17.1 makes 1.16 refuse the package (exit 22,
dep-version; --accept-risk doesn't skip it). NEMESIS's own packages do the same with usb-handler@>=1.17.

  - DL3 Wireless CarPlay + AA 1.1.0-beta.6 (NEMESIS 1.0.99.6) from beta5: the mod's code (hooks.jar, recipes, files,
    patches, settings) keeps beta5's bytes; mod.json version and text, and NEMESIS.data version, text and depends change.
  - DL3 Stock AP 1.1.0-beta.3 (NEMESIS 1.0.99.3) from beta2: the same for its code-free mod.
  - DL3 Wireless LAN AP 1.1.0-beta.3 (NEMESIS 1.0.99.3) is built in lunenk/DL3HEV-Nemesis-CarPlay-TBT
    (dl3-rc10/lan_ap_fast.py, PR #25) and copied here unchanged: --lan-ap <its NEMESIS ZIP>.
Both mods are re-signed with the 1.0.1 release key after re-signing beta5/beta2 reproduces the committed mods.

    python3 dl3-setup/tools/nemesis_min_beta7_component.py --key ~/dl3-signing-keys/hmgapi-mod/carplay-1.0.1.key.pem \\
        --lan-ap DL3-LAN-AP-1.1.0-beta.3-NEMESIS.zip

Claude (Anthropic), 2026-12-01.
"""
import argparse
import json
from pathlib import Path

from cryptography.hazmat.primitives import serialization

import carplay_component as base
import stock_ap_component as beta2

SOURCE = base.REPO / "releases/dl3-components-1.1.0-beta.5"
OUTPUT = base.REPO / "releases/dl3-components-1.1.0-beta.7"
NEMESIS_MIN = "usb-handler@>=1.17.1"
LAN_AP_SHA = "c4fd6cf3d4fa8c6f1ae504dc2c1abe24b0ade92fe1aa372dff863ab82a97b30f"   # LAN AP 1.1.0-beta.3 (DL3HEV PR #25)

CARPLAY = dict(mod=base.MOD, old_mod="1.1.0-beta.5", new_mod="1.1.0-beta.6", old_pkg="1.0.99.5", new_pkg="1.0.99.6",
               old_text="시험판(beta5). 1.0.1~beta4 업데이트(같은 서명). 속도 시험 설정 제거. 내장 Wi-Fi·AA 실차 미확인.",
               new_text="시험판(beta6). ~beta5 업데이트(같은 서명). NEMESIS 1.17.1 이상. 내장 Wi-Fi·AA 실차 미확인.")
STOCK = dict(mod=beta2.STOCK_MOD, old_mod="1.1.0-beta.2", new_mod="1.1.0-beta.3", old_pkg="1.0.99.2", new_pkg="1.0.99.3",
             old_text="시험판(beta2)입니다.", new_text="시험판(beta3)입니다.")   # its text already says NEMESIS 1.17.1 or later


def component(wrapper_zip, key, c):
    wrapper = base.unpack(wrapper_zip)
    mod = base.unpack(wrapper["mod/package.zip"])
    unsigned = {n: b for n, b in mod.items() if not n.startswith("META-HMGAPI/")}
    if base.sign(unsigned, key, c["old_mod"], c["mod"]) != wrapper["mod/package.zip"]:
        raise ValueError(f"Re-signing {c['mod']} {c['old_mod']} doesn't give the committed mod: wrong key or input")
    m = json.loads(unsigned["mod.json"])
    if m["version"] != c["old_mod"] or c["old_text"] not in m["description"]:
        raise ValueError(f"Not the {c['old_mod']} {c['mod']} mod")
    m.update(version=c["new_mod"], description=m["description"].replace(c["old_text"], c["new_text"]))
    unsigned["mod.json"] = (json.dumps(m, ensure_ascii=False, indent=2) + "\n").encode()
    wrapper["mod/package.zip"] = base.sign(unsigned, key, c["new_mod"], c["mod"])
    meta = wrapper["NEMESIS.data"].decode()
    depends = beta2.depends_of(meta)
    if any(d.startswith("usb-handler") for d in depends):
        raise ValueError("already names usb-handler")
    if f"\npackage-version={c['old_pkg']}\n" not in meta:
        raise ValueError(f"Not package-version {c['old_pkg']}")
    meta = beta2.field(meta, "package-version", c["new_pkg"])
    meta = beta2.field(meta, "depends", '"' + ",".join([NEMESIS_MIN] + depends) + '"')
    if meta.count(c["old_text"]) != 1:
        raise ValueError("Expected one beta text in NEMESIS.data")
    meta = meta.replace(c["old_text"], c["new_text"])
    detail = meta.split('\ndetailed-desc="', 1)[1].split('"\n', 1)[0]
    if len(detail) > 256:
        raise ValueError(f"detailed-desc is {len(detail)} characters, over NEMESIS's 256")
    wrapper["NEMESIS.data"] = meta.encode()
    return base.pack(wrapper)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--key", type=Path, required=True)
    ap.add_argument("--lan-ap", type=Path, required=True, help="DL3-LAN-AP-1.1.0-beta.3-NEMESIS.zip")
    a = ap.parse_args()
    key = serialization.load_pem_private_key(a.key.read_bytes(), password=None)
    public = key.public_key().public_bytes(serialization.Encoding.DER, serialization.PublicFormat.SubjectPublicKeyInfo)
    if base.sha(public) != base.SIGNER_SHA:
        raise SystemExit("Not the DL3 Wireless CarPlay 1.0.1 release key")
    sums = dict(reversed(line.split("  ")) for line in (SOURCE / "SHA256SUMS").read_text().splitlines())
    src = {n: (SOURCE / n).read_bytes() for n in (base.CARPLAY_ZIP, beta2.STOCK + ".zip")}
    if any(base.sha(b) != sums[n] for n, b in src.items()):
        raise SystemExit("Not the committed beta5 components")
    lan = a.lan_ap.read_bytes()
    if base.sha(lan) != LAN_AP_SHA:
        raise SystemExit("Not LAN AP 1.1.0-beta.3")
    files = {base.CARPLAY_ZIP: component(src[base.CARPLAY_ZIP], key, CARPLAY),
             beta2.STOCK + ".zip": component(src[beta2.STOCK + ".zip"], key, STOCK),
             base.HOTSPOT_ZIP: lan}
    files["SHA256SUMS"] = "".join(f"{base.sha(b)}  {n}\n" for n, b in sorted(files.items())).encode()
    OUTPUT.mkdir(parents=True, exist_ok=True)
    for name, data in files.items():
        (OUTPUT / name).write_bytes(data)
    print(files["SHA256SUMS"].decode(), end="")


if __name__ == "__main__":
    main()
