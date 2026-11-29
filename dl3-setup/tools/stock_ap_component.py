#!/usr/bin/env python3
"""beta2: DL3 Stock AP and DL3 Wireless CarPlay + AA from the signed DL3 Wireless CarPlay 1.0.2.

User decision (2026-11-29): the built-in Wi-Fi is its own package, and one CarPlay + AA package serves both ways.
  - DL3 Stock AP (hmgapi.dl3-stock-ap): a HMG-API mod with no code (no hooks, recipes or files), only
    "wifi": {"hotspot": true, "projection": true} and the hmgapi.wifi feature. HMG-API turns the hotspot feature
    on and its Wi-Fi service brings the projection AP up for any mod that asks (HomeWifi: "projection <mod>").
    HMG-API refuses it on a unit with no Wi-Fi driver at all; rc10's SystemCheck counts "hotspot" for an
    unpowered chip. It refuses the USB dongle hotspot and every other hotspot package.
  - DL3 Wireless CarPlay + AA (hmgapi.k5-dl3-usb-carplay, 1.0.99.2 = 1.1.0-beta.2): 1.0.2's hooks.jar, recipes
    and files. 1.0.2 already picks the AP at run time (Bridge.dl3UsbAp(): the DL3 USB hotspot, else
    HMG-API's Wifi.projectionAp, which attaches to the projection AP whichever mod asked for it) and already has
    the firewall rules for both (dl3ap0 and hotspot). Only the descriptors change: name, version and texts, no
    LAN AP dependency, and the beta1 Stock AP + AA as a conflict. Same id and signer, so 1.0.1 and 1.0.2
    update in place.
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
OUTPUT = base.REPO / "releases/dl3-components-1.1.0-beta.2"
MOD_VERSION = "1.1.0-beta.2"
PACKAGE_VERSION = "1.0.99.2"   # NEMESIS compares numbers: 1.0.99.N is 1.1.0-beta.N, as HMG-API numbers its rcs
HMGAPI_DEP = "hmgapi@>=1.0.99.10"

STOCK_MOD = "dl3-stock-ap"
STOCK = "hmgapi." + STOCK_MOD
STOCK_NAME = "DL3 Stock AP"
OLD_STOCK = "hmgapi.dl3-stock-ap-aa"   # beta1: CarPlay's code on the built-in Wi-Fi in one package
LAN_AP = "dl3.carplay.hotspot"
OTHER_HOTSPOTS = ("usbwifi.hotspot", "jmk-wifi", "korea.projection", "k5dl3.usbap.sync", "stock.hotspot")
CARPLAY_NAME = "DL3 Wireless CarPlay + AA"
RESPONSIBILITY = "설치나 사용 중 발생하는 문제는 사용자 본인의 책임입니다."
MODEL_LINES = ("이 패키지는 K5 DL3와 Apple CarPlay 조합에서만 동작을 확인했습니다.\n"
               "무선 랜카드는 ipTIME AX900mini 모델만 테스트했습니다.")

STOCK_SHORT = "차량 내장 Wi-Fi를 켜서 무선 연결용 AP를 만듭니다 (시험판)"
STOCK_TEXT = ("HMG-API로 차량 내장 Wi-Fi를 켜고 무선 CarPlay·Android Auto용 AP를 만듭니다. "
              "연결은 DL3 Wireless CarPlay + AA가 맡습니다.\n\n"
              "시험판(beta2)입니다. 내장 Wi-Fi가 있는 K5 DL3에서 아직 실차 확인 전입니다. 무선랜 동글은 쓰지 않습니다.\n\n"
              "HMG-API 1.1.0 이상과 NEMESIS 1.17.1 이상이 필요합니다.\n\n" + RESPONSIBILITY)
CARPLAY_SHORT = "무선 CarPlay·Android Auto와 계기판·HUD 길 안내 (시험판)"
CARPLAY_TEXT = ("무선 CarPlay·Android Auto와 계기판·HUD 길 안내. LAN AP나 Stock AP와 함께 씁니다.\n\n"
                + MODEL_LINES + "\n\n시험판(beta2)입니다. 1.0.1·1.0.2를 업데이트합니다(같은 서명). 내장 Wi-Fi·AA는 실차 미확인.\n\n"
                + RESPONSIBILITY)


def field(meta, key, value):
    """Replace one NEMESIS.data field; a quoted value may span lines (only \\" and \\\\ escape inside)."""
    meta, n = re.subn(rf'^{re.escape(key)}=(?:"(?:\\.|[^"\\])*"|[^"\n]*)$', lambda _: f"{key}={value}", meta, flags=re.M)
    if n != 1:
        raise ValueError(f"Expected one {key}")
    return meta


def depends_of(meta):
    return meta.split('\ndepends="', 1)[1].split('"', 1)[0].split(",")


def descriptor(wrapper, package, name, short, text, depends):
    meta = wrapper["NEMESIS.data"].decode()
    for k, v in (("id", package), ("name", name), ("package-version", PACKAGE_VERSION),
                 ("short-desc", f'"{short}"'), ("detailed-desc", f'"{text}"'), ("depends", '"' + ",".join(depends) + '"')):
        meta = field(meta, k, v)
    return meta.encode()


def source_mod(wrapper, key):
    mod = base.unpack(wrapper["mod/package.zip"])
    unsigned = {n: b for n, b in mod.items() if not n.startswith("META-HMGAPI/")}
    if base.sign(unsigned, key, "1.0.2") != wrapper["mod/package.zip"]:
        raise ValueError("Re-signing 1.0.2 doesn't give the committed mod: wrong key or input")
    return unsigned


def carplay(wrapper_zip, key):
    wrapper = base.unpack(wrapper_zip)
    unsigned = source_mod(wrapper, key)
    m = json.loads(unsigned["mod.json"])
    if "wifi" in m or not {r.get("in") for r in m["network"]["rules"]} >= {"hotspot", "dl3ap0"}:
        raise ValueError("1.0.2 should ask no AP of its own and have firewall rules for both APs")
    m.update(name=CARPLAY_NAME, version=MOD_VERSION, description=CARPLAY_TEXT)
    m["nemesis_conflicts"] = m["nemesis_conflicts"] + [OLD_STOCK]
    unsigned["mod.json"] = (json.dumps(m, ensure_ascii=False, indent=2) + "\n").encode()
    wrapper["mod/package.zip"] = base.sign(unsigned, key, MOD_VERSION, base.MOD)
    depends = [d for d in depends_of(wrapper["NEMESIS.data"].decode()) if not d.startswith(LAN_AP + "@")] + ["!" + OLD_STOCK]
    wrapper["NEMESIS.data"] = descriptor(wrapper, "hmgapi." + base.MOD, CARPLAY_NAME, CARPLAY_SHORT, CARPLAY_TEXT, depends)
    return base.pack(wrapper)


def stock_ap(wrapper_zip, key):
    wrapper = base.unpack(wrapper_zip)
    source = json.loads(source_mod(wrapper, key)["mod.json"])
    m = {k: source[k] for k in ("hmgapi", "authors", "license")}
    m.update(id=STOCK_MOD, name=STOCK_NAME, version=MOD_VERSION, description=STOCK_TEXT,
             nemesis_conflicts=[LAN_AP, *OTHER_HOTSPOTS],
             system=dict(source["system"], features=["hmgapi.wifi"]),
             wifi={"hotspot": True, "projection": True})
    unsigned = {"mod.json": (json.dumps(m, ensure_ascii=False, indent=2) + "\n").encode()}
    wrapper["mod/package.zip"] = base.sign(unsigned, key, MOD_VERSION, STOCK_MOD)
    wrapper["mod/id"] = (STOCK_MOD + "\n").encode()
    depends = [HMGAPI_DEP] + ["!" + d for d in (LAN_AP, *OTHER_HOTSPOTS)]
    wrapper["NEMESIS.data"] = descriptor(wrapper, STOCK, STOCK_NAME, STOCK_SHORT, STOCK_TEXT, depends)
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
    files = {base.CARPLAY_ZIP: carplay(src, key), STOCK + ".zip": stock_ap(src, key)}
    files["SHA256SUMS"] = "".join(f"{base.sha(b)}  {n}\n" for n, b in sorted(files.items())).encode()
    OUTPUT.mkdir(parents=True, exist_ok=True)
    for name, data in files.items():
        (OUTPUT / name).write_bytes(data)
    print(files["SHA256SUMS"].decode(), end="")


if __name__ == "__main__":
    main()
