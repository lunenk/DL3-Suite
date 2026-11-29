#!/usr/bin/env python3
"""DL3 Stock AP + AA beta2: the signed DL3 Wireless CarPlay 1.0.2 for head units with the built-in Wi-Fi chip.

Same hooks.jar, recipes and files as 1.0.2. Only the descriptors change, so the code paths are the ones
1.0.2 already has for a car without the DL3 USB hotspot (Bridge.dl3UsbAp() false: upstream's
Wifi.projectionAp; AaWifi idle while sys.kp.aa_ap isn't 1):
  - mod.json: its own id, "wifi": {"hotspot": true, "projection": true} (HMG-API turns on the hotspot feature and brings up
    the projection AP, as upstream 2.2.0) and "system" "features": ["hmgapi.wifi"] (HMG-API refuses a unit
    with no Wi-Fi driver at all), no dl3ap0 firewall rules
  - settings.json: no USB dongle settings
  - NEMESIS.data: its own id and texts, no LAN AP dependency, the dongle packages as conflicts
Signed with the 1.0.1 release key (lunenk/DL3-signing-keys hmgapi-mod/carplay-1.0.1.key.pem).

    python3 dl3-setup/tools/stock_ap_component.py --key ~/dl3-signing-keys/hmgapi-mod/carplay-1.0.1.key.pem

Claude (Anthropic), 2026-11-29.
"""
import argparse
import json
import re
from pathlib import Path

from cryptography.hazmat.primitives import serialization

import carplay_component as base

SOURCE = base.REPO / "releases/dl3-components-1.0.2"
OUTPUT = base.REPO / "releases/dl3-components-stock-ap-aa-beta2"
MOD = "dl3-stock-ap-aa"
PACKAGE = "hmgapi." + MOD
NAME = "DL3 Stock AP + AA"
MOD_VERSION = "1.1.0-beta.2"
PACKAGE_VERSION = "1.0.99.2"   # NEMESIS compares numbers: 1.0.99.N is 1.1.0-beta.N, as HMG-API numbers its rcs
DONGLE = ("dl3.carplay.hotspot", "hmgapi.k5-dl3-usb-carplay")
# beta2 (Claude, 2026-11-29): every other hotspot package too (Plan.HOTSPOT_CONFLICTS): HMG-API brings up its own AP
OTHER_HOTSPOTS = ("usbwifi.hotspot", "jmk-wifi", "korea.projection", "k5dl3.usbap.sync", "stock.hotspot")
DONGLE_SETTINGS = {"usb_allow_all", "usb_stop_on_acc_off", "usb_diagnostics"}
DESCRIPTION = ("차량 내장 Wi-Fi로 아이폰 무선 CarPlay와 안드로이드 무선 Android Auto를 연결합니다. "
               "CarPlay 경로 안내 중에는 계기판과 HUD에 다음 회전 안내가 표시됩니다.\n\n"
               "시험판(beta2)입니다. 내장 Wi-Fi가 있는 K5 DL3에서 아직 실차 확인 전입니다.\n"
               "무선랜 동글(AX900mini)은 쓰지 않습니다.\n\n"
               "HMG-API 1.1.0 이상과 NEMESIS 1.17.1 이상이 필요합니다.\n\n"
               "설치나 사용 중 발생하는 문제는 사용자 본인의 책임입니다.")
SHORT = "내장 Wi-Fi로 무선 CarPlay·Android Auto (시험판)"
DETAILED = ("차량 내장 Wi-Fi로 무선 CarPlay와 Android Auto를 연결합니다.\n\n"
            "시험판(beta2)입니다. 내장 Wi-Fi가 있는 K5 DL3에서 아직 실차 확인 전입니다. 무선랜 동글은 쓰지 않습니다.\n\n"
            "HMG-API 1.1.0 이상과 NEMESIS 1.17.1 이상이 필요합니다.\n\n"
            "설치나 사용 중 발생하는 문제는 사용자 본인의 책임입니다.")


def field(meta, key, value):
    """Replace one NEMESIS.data field; a quoted value may span lines (only \\" and \\\\ escape inside)."""
    meta, n = re.subn(rf'^{re.escape(key)}=(?:"(?:\\.|[^"\\])*"|[^"\n]*)$', lambda _: f"{key}={value}", meta, flags=re.M)
    if n != 1:
        raise ValueError(f"Expected one {key}")
    return meta


def stock(wrapper_zip, key):
    wrapper = base.unpack(wrapper_zip)
    mod = base.unpack(wrapper["mod/package.zip"])
    unsigned = {n: b for n, b in mod.items() if not n.startswith("META-HMGAPI/")}
    if base.sign(unsigned, key, "1.0.2") != wrapper["mod/package.zip"]:
        raise ValueError("Re-signing 1.0.2 doesn't give the committed mod: wrong key or input")
    m = json.loads(unsigned["mod.json"])
    m.update(id=MOD, name=NAME, version=MOD_VERSION, description=DESCRIPTION)
    m["nemesis_conflicts"] = m["nemesis_conflicts"] + [d for d in DONGLE + OTHER_HOTSPOTS if d not in m["nemesis_conflicts"]]
    m["system"] = dict(m["system"], features=["hmgapi.wifi"])
    m["wifi"] = {"hotspot": True, "projection": True}   # rc10 SystemCheck only counts "hotspot" for an unpowered chip
    m["network"]["rules"] = [r for r in m["network"]["rules"] if "dl3ap0" not in (r.get("in"), r.get("out"))]
    if any("usb_" in r.get("when", "") for r in m["network"]["rules"]):
        raise ValueError("A firewall rule still names a USB dongle setting")
    s = json.loads(unsigned["settings.json"])
    s["settings"] = [x for x in s["settings"] if x["key"] not in DONGLE_SETTINGS]
    unsigned["mod.json"] = (json.dumps(m, ensure_ascii=False, indent=2) + "\n").encode()
    unsigned["settings.json"] = (json.dumps(s, ensure_ascii=False, indent=2) + "\n").encode()
    wrapper["mod/package.zip"] = base.sign(unsigned, key, MOD_VERSION, MOD)
    wrapper["mod/id"] = (MOD + "\n").encode()
    meta = wrapper["NEMESIS.data"].decode()
    depends = [d for d in meta.split('\ndepends="', 1)[1].split('"', 1)[0].split(",")
               if not d.startswith(DONGLE[0] + "@")]
    depends += ["!" + d for d in DONGLE + OTHER_HOTSPOTS if "!" + d not in depends]
    for k, v in (("id", PACKAGE), ("name", NAME), ("package-version", PACKAGE_VERSION),
                 ("short-desc", f'"{SHORT}"'), ("detailed-desc", f'"{DETAILED}"'), ("depends", '"' + ",".join(depends) + '"')):
        meta = field(meta, k, v)
    wrapper["NEMESIS.data"] = meta.encode()
    return base.pack(wrapper)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--key", type=Path, required=True)
    a = ap.parse_args()
    key = serialization.load_pem_private_key(a.key.read_bytes(), password=None)
    public = key.public_key().public_bytes(serialization.Encoding.DER, serialization.PublicFormat.SubjectPublicKeyInfo)
    if base.sha(public) != base.SIGNER_SHA:
        raise SystemExit("Not the DL3 Wireless CarPlay 1.0.1 release key")
    sums = dict(reversed(line.split("  ")) for line in (SOURCE / "SHA256SUMS").read_text().splitlines())
    src = (SOURCE / base.CARPLAY_ZIP).read_bytes()
    if base.sha(src) != sums[base.CARPLAY_ZIP]:
        raise SystemExit("Not the committed CarPlay 1.0.2 component")
    files = {PACKAGE + ".zip": stock(src, key)}
    files["SHA256SUMS"] = "".join(f"{base.sha(b)}  {n}\n" for n, b in sorted(files.items())).encode()
    OUTPUT.mkdir(parents=True, exist_ok=True)
    for name, data in files.items():
        (OUTPUT / name).write_bytes(data)
    print(files["SHA256SUMS"].decode(), end="")


if __name__ == "__main__":
    main()
