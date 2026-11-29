#!/usr/bin/env python3
"""beta4: DL3 Wireless CarPlay + AA 1.1.0-beta.4 (NEMESIS 1.0.99.4) from the signed beta3 component.

What changes (user request, 2026-11-30): a test setting pascd_display_speed (default off, CarPlay only).
When it's on, the speed CarPlay gets in DiPO's PASCD sentence (the MICOM vehicle speed) becomes the speed
the cluster shows (BCMService getSpeed_KMHUnit), for one boot per turning on (the owner's safety rule).
Source: lunenk/DL3HEV-Nemesis-CarPlay-TBT, branch claude/project-thread-48ydph (dipo/PascdSpeed.java and
friends); the hooks.jar is that branch's CI build (dl3-rc10-build.yml), checked here by its sha256.

Only hooks.jar, mod.json (version, texts), settings.json (the new setting) and NEMESIS.data (version, texts)
change; recipes, files and patches keep beta3's bytes. Same id and signer (the 1.0.1 release key), so 1.0.1,
1.0.2, beta2 and beta3 update in place. DL3 Stock AP stays beta2's package (no change).

    python3 dl3-setup/tools/carplay_beta4_component.py --key ~/dl3-signing-keys/hmgapi-mod/carplay-1.0.1.key.pem \\
        --hooks hooks.jar --hooks-sha <sha256>

Claude (Anthropic), 2026-11-30.
"""
import argparse
import json
from pathlib import Path

from cryptography.hazmat.primitives import serialization

import carplay_component as base
import stock_ap_component as beta2

SOURCE = base.REPO / "releases/dl3-components-1.1.0-beta.3"
OUTPUT = base.REPO / "releases/dl3-components-1.1.0-beta.4"
OLD_MOD, MOD_VERSION = "1.1.0-beta.3", "1.1.0-beta.4"
OLD_PACKAGE, PACKAGE_VERSION = "1.0.99.3", "1.0.99.4"
OLD_BETA = "시험판(beta3)입니다. 1.0.1·1.0.2·beta2를 업데이트합니다(같은 서명). 내장 Wi-Fi·AA는 실차 미확인."
# NEMESIS shows at most 256 characters: the beta4 change itself is in the release notes and the setting's text
NEW_BETA = "시험판(beta4)입니다. 1.0.1·1.0.2·beta2·beta3을 업데이트합니다(같은 서명). 내장 Wi-Fi·AA·계기판 속도 설정은 실차 미확인."
# the setting as in the source branch's settings.json, after dl3_always_near
PASCD = {
    "key": "pascd_display_speed",
    "type": "toggle",
    "default": False,
    "apply": "restart",
    "title": "[카플레이 전용] 계기판 표시 속도를 CarPlay에 전달 (시험, 한 부팅만)",
    "description": "DL3 beta4 시험 기능, 기본 끔. CarPlay가 받는 차속(DiPO PASCD 문장, 순정은 MICOM 차속)을 계기판에 표시되는 속도(순정 내비가 쓰는 값)로 바꿉니다. "
    "정차(0), 계기판 속도를 못 읽었거나 오래된 값, 차속과 크게 다른 값(8 km/h와 15% 중 큰 값 초과)은 바꾸지 않고 순정 그대로 보냅니다. "
    "안전장치: 켠 뒤 재부팅하면 그 부팅 동안만 동작하고, 다음 재부팅부터는 자동으로 꺼집니다. "
    "이 화면의 스위치는 켜짐으로 남아 있으니, 다시 한 부팅 시험하려면 끄고(저장) 다시 켠 뒤 재부팅하세요. "
    "또는 끈 상태로 한 번 재부팅한 뒤 다시 켜고 재부팅해도 됩니다. Android Auto에는 적용되지 않습니다. 바꾸면 재부팅이 필요합니다.",
}
BEFORE = '    {\n      "key": "tbt_standard",'


def settings_with_pascd(data):
    block = "\n".join("  " + line for line in json.dumps(PASCD, ensure_ascii=False, indent=2).splitlines())
    out = base.replace_once(data, BEFORE, block + ",\n" + BEFORE)
    old, new = json.loads(data)["settings"], json.loads(out)["settings"]
    keys = [s["key"] for s in new]
    if keys.index("pascd_display_speed") != keys.index("dl3_always_near") + 1:
        raise ValueError("pascd_display_speed not after dl3_always_near")
    if [s for s in new if s["key"] != "pascd_display_speed"] != old or new[keys.index("pascd_display_speed")] != PASCD:
        raise ValueError("settings.json changed beyond the new setting")
    return out


def carplay(wrapper_zip, key, hooks):
    wrapper = base.unpack(wrapper_zip)
    mod = base.unpack(wrapper["mod/package.zip"])
    unsigned = {n: b for n, b in mod.items() if not n.startswith("META-HMGAPI/")}
    if base.sign(unsigned, key, OLD_MOD) != wrapper["mod/package.zip"]:
        raise ValueError("Re-signing beta3 doesn't give the committed mod: wrong key or input")
    m = json.loads(unsigned["mod.json"])
    if m["version"] != OLD_MOD or OLD_BETA not in m["description"]:
        raise ValueError("Not the beta3 CarPlay + AA mod")
    m.update(version=MOD_VERSION, description=m["description"].replace(OLD_BETA, NEW_BETA))
    unsigned["mod.json"] = (json.dumps(m, ensure_ascii=False, indent=2) + "\n").encode()
    unsigned["settings.json"] = settings_with_pascd(unsigned["settings.json"])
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
    sums = dict(reversed(line.split("  ")) for line in (SOURCE / "SHA256SUMS").read_text().splitlines())
    src = (SOURCE / base.CARPLAY_ZIP).read_bytes()
    stock = (SOURCE / (beta2.STOCK + ".zip")).read_bytes()
    if base.sha(src) != sums[base.CARPLAY_ZIP] or base.sha(stock) != sums[beta2.STOCK + ".zip"]:
        raise SystemExit("Not the committed beta3 components")
    files = {base.CARPLAY_ZIP: carplay(src, key, hooks), beta2.STOCK + ".zip": stock}
    files["SHA256SUMS"] = "".join(f"{base.sha(b)}  {n}\n" for n, b in sorted(files.items())).encode()
    OUTPUT.mkdir(parents=True, exist_ok=True)
    for name, data in files.items():
        (OUTPUT / name).write_bytes(data)
    print(files["SHA256SUMS"].decode(), end="")


if __name__ == "__main__":
    main()
