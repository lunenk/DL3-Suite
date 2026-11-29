#!/usr/bin/env python3
"""beta3: DL3 Wireless CarPlay + AA 1.1.0-beta.3 (NEMESIS 1.0.99.3) from the signed beta2 component.

What changes (user request, 2026-11-30): Android Auto's turn-by-turn uses the Korean stock numbers for the
expressway ramps (on-ramp 161/162/160, off-ramp 164/165/163 instead of the US 173/174/172 and 81/82/86) and,
with tbt_standard, the stock fork near picture (13 at 22.5/337.5 degrees). Ported from jmk-autoplay-hud 0.1.34
Turns.aaFar/aaNear (AGPL-3.0). The settings say that tbt_fit and always near are CarPlay only.
Source: lunenk/DL3HEV-Nemesis-CarPlay-TBT, branch claude/project-thread-ubsy45 (AaTurns.java); the hooks.jar
is that branch's CI build (dl3-rc10-build.yml), checked here by its sha256.

Only hooks.jar, mod.json (version, texts), settings.json (texts) and NEMESIS.data (version, texts) change;
recipes, files and patches keep beta2's bytes. Same id and signer (the 1.0.1 release key), so 1.0.1, 1.0.2
and beta2 update in place. DL3 Stock AP stays beta2's package (no change).

    python3 dl3-setup/tools/carplay_beta3_component.py --key ~/dl3-signing-keys/hmgapi-mod/carplay-1.0.1.key.pem \\
        --hooks hooks.jar

Claude (Anthropic), 2026-11-30.
"""
import argparse
import json
from pathlib import Path

from cryptography.hazmat.primitives import serialization

import carplay_component as base
import stock_ap_component as beta2

SOURCE = base.REPO / "releases/dl3-components-1.1.0-beta.2"
OUTPUT = base.REPO / "releases/dl3-components-1.1.0-beta.3"
OLD_MOD, MOD_VERSION = "1.1.0-beta.2", "1.1.0-beta.3"
OLD_PACKAGE, PACKAGE_VERSION = "1.0.99.2", "1.0.99.3"
OLD_BETA = "시험판(beta2)입니다. 1.0.1·1.0.2를 업데이트합니다(같은 서명). 내장 Wi-Fi·AA는 실차 미확인."
# NEMESIS shows at most 256 characters: the beta3 change itself is in the release notes and settings texts
NEW_BETA = "시험판(beta3)입니다. 1.0.1·1.0.2·beta2를 업데이트합니다(같은 서명). 내장 Wi-Fi·AA는 실차 미확인."
SETTINGS = (
    ('"title": "TBT 순정 내비 방식 표시 (근거리 화면·거리 막대)"',
     '"title": "[카플레이 전용] TBT 순정 내비 방식 표시 (근거리 화면·거리 막대)"'),
    ("Android Auto는 켜고 끄는 것과 관계없이 업스트림 2.2.0 기본 TBT입니다.",
     "Android Auto에는 적용되지 않습니다(카플레이 전용). Android Auto는 켜고 끄는 것과 관계없이 업스트림 2.2.0 기본 TBT에 "
     "순정 램프 번호(진입 160~162, 진출 163~165)와 순정 갈림 근거리 그림만 바꾼 방식입니다."),
    ('"title": "TBT 항상 근거리 화면"', '"title": "[카플레이 전용] TBT 항상 근거리 화면"'),
    ("끔: 순정처럼 D 안에서만 근거리 화면. 바꾼 뒤 재부팅.",
     "끔: 순정처럼 D 안에서만 근거리 화면. Android Auto에는 적용되지 않습니다(카플레이 전용). 바꾼 뒤 재부팅."),
    ('"title": "[tbt_fit 끔일 때] Turns in the car\'s own format (AR HUD arrow, distance bar)"',
     '"title": "[Android Auto, 또는 tbt_fit 끔일 때 CarPlay] Turns in the car\'s own format (AR HUD arrow, distance bar)"'),
    ('"description": "Only with \\"Turn-by-turn fitted to the Hyundai/Kia navigation\\" off (upstream 2.2.0 CarPlay turns).',
     '"description": "Android Auto: whatever tbt_fit is (tbt_fit and always near are CarPlay only). '
     'CarPlay: only with \\"Turn-by-turn fitted to the Hyundai/Kia navigation\\" off (upstream 2.2.0 CarPlay turns).'),
)


def carplay(wrapper_zip, key, hooks):
    wrapper = base.unpack(wrapper_zip)
    mod = base.unpack(wrapper["mod/package.zip"])
    unsigned = {n: b for n, b in mod.items() if not n.startswith("META-HMGAPI/")}
    if base.sign(unsigned, key, OLD_MOD) != wrapper["mod/package.zip"]:
        raise ValueError("Re-signing beta2 doesn't give the committed mod: wrong key or input")
    m = json.loads(unsigned["mod.json"])
    if m["version"] != OLD_MOD or OLD_BETA not in m["description"]:
        raise ValueError("Not the beta2 CarPlay + AA mod")
    m.update(version=MOD_VERSION, description=m["description"].replace(OLD_BETA, NEW_BETA))
    unsigned["mod.json"] = (json.dumps(m, ensure_ascii=False, indent=2) + "\n").encode()
    settings = unsigned["settings.json"]
    for old, new in SETTINGS:
        settings = base.replace_once(settings, old, new)
    json.loads(settings)
    unsigned["settings.json"] = settings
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
        raise SystemExit("Not the committed beta2 components")
    files = {base.CARPLAY_ZIP: carplay(src, key, hooks), beta2.STOCK + ".zip": stock}
    files["SHA256SUMS"] = "".join(f"{base.sha(b)}  {n}\n" for n, b in sorted(files.items())).encode()
    OUTPUT.mkdir(parents=True, exist_ok=True)
    for name, data in files.items():
        (OUTPUT / name).write_bytes(data)
    print(files["SHA256SUMS"].decode(), end="")


if __name__ == "__main__":
    main()
