#!/usr/bin/env python3
"""Assemble the DL3 setup USB (beta9, 1.0.99.9) from the verified NEMESIS components and Setup APK."""
import argparse
import base64
import hashlib
import io
import json
import re
import subprocess
import sys
import tempfile
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZIP_STORED, ZipFile, ZipInfo


HERE = Path(__file__).resolve().parent
REPO = HERE.parent
DATE = (2026, 11, 29, 0, 0, 0)
OS = "DL3.KOR.*.260902,DL322.KOR.*.260902,DL3HEV.KOR.*.260902,DL3HEV22.KOR.*.260902"
SETUP_VERSION = "1.0.99.9"   # 1.1.0-beta.9 (Claude, 2026-12-01: CarPlay + AA beta.7; beta.8: HMG-API-listed mods read right, Drive Home beta.8)
# Setup 1.0.3: DL3 Wireless LAN AP stays 1.0.1; CarPlay 1.0.2 needs HMG-API 1.1.0 (dl3-setup/tools/carplay_component.py)
# beta2 splits beta1's Stock AP + AA: DL3 Stock AP (built-in Wi-Fi only) and DL3 Wireless CarPlay + AA for both ways
# (dl3-setup/tools/stock_ap_component.py)
# beta6: LAN AP 1.1.0-beta.1 (1.0.99.1, fast start for a proven dongle), built in lunenk/DL3HEV-Nemesis-CarPlay-TBT (dl3-rc10/lan_ap_fast.py)
# beta7 (owner's instruction, 2026-12-01: never on NEMESIS 1.16): every package below and dl3.setup itself has depends
# usb-handler@>=1.17.1 (tools/nemesis_min_beta7_component.py; LAN AP 1.1.0-beta.3 from lunenk/DL3HEV-Nemesis-CarPlay-TBT PR #25)
NEMESIS_MIN = "usb-handler@>=1.17.1"
HOTSPOT_VERSION = "1.0.99.3"
CARPLAY_VERSION = "1.0.99.7"   # beta7: CarPlay again after a start (dl3_resume_carplay, tools/carplay_beta7_component.py); beta6: beta5's code, NEMESIS condition
CARPLAY_NAME = "DL3 Wireless CarPlay + AA"
CARPLAY_MOD_VERSION = "1.1.0-beta.7"
COMPONENTS = REPO / "releases/dl3-components-1.1.0-beta.7"   # the LAN AP 1.1.0-beta.3
BETA_COMPONENTS = REPO / "releases/dl3-components-1.1.0-beta.9"   # CarPlay + AA beta7 and Stock AP beta3 (beta7's)
HOTSPOT = "dl3.carplay.hotspot"
CARPLAY = "hmgapi.k5-dl3-usb-carplay"
MOD_ID = "k5-dl3-usb-carplay"
MOD_SIGNER_SHA = "ab81ed4a1301cbbeebbe8bc9d5c88569ae14c73cfd6981e6fd37eccd507ce229"
STOCK = "hmgapi.dl3-stock-ap"
STOCK_MOD = "dl3-stock-ap"
STOCK_NAME = "DL3 Stock AP"
STOCK_MOD_VERSION = "1.1.0-beta.3"
# 1.1.0-beta.7: faster startup safety notice close; right split screen option (HMG-API mod, needs HMG-API 1.1.0 only to turn it on), depends usb-handler@>=1.17.1 (lunenk/DL3-DriveHome PR #17, #18)
# 1.1.0-beta.8: reads HMG-API's version without sed/head (beta.7 never saw HMG-API 1.1.0, so the split screen option stayed off) (lunenk/DL3-DriveHome PR #19)
HOME = REPO / "releases/drive-home-1.0.99.8/DL3-DriveHome-1.0.99.8-NEMESIS.zip"
HOME_SHA = "3aad3a33affba67f09d5f17358138ca8367a7bc3788b7d8c915a17d65c2bd7a1"


VERIFIED_MODELS = (
    "이 패키지는 K5 DL3와 Apple CarPlay 조합에서만 동작을 확인했습니다."
    "\n무선 랜카드는 ipTIME AX900mini 모델만 테스트했습니다."
)
RESPONSIBILITY = "설치나 사용 중 발생하는 문제는 사용자 본인의 책임입니다."
HOME_FEATURE = "홈 화면에서 시계와 날씨를 확인하고, 폰 프로젝션의 연결 방식 아래에서 현재 재생 중인 곡명과 가수를 볼 수 있습니다. 시동 안전 안내 닫기·우측 분할 화면 숨기기 옵션도 있습니다."
HOME_CAUTION = "업데이트하면 배경화면과 시계 설정이 초기화될 수 있습니다."
SETUP_FEATURE = "내장 Wi-Fi(Stock AP)나 무선랜카드(LAN AP)를 골라 CarPlay + AA, 드라이브 홈과 함께 설치·제거합니다."
SETUP_CAUTION = "시험판입니다. 동글로 설치할 때는 설치 전 동글을 빼세요."


def sha(b):
    return hashlib.sha256(b).hexdigest()


def pinned(path, want, what):
    b = Path(path).read_bytes()
    if sha(b) != want:
        sys.exit(f"{what}: sha256 {sha(b)} is not the pinned {want}")
    return b


def pack(entries):
    out = io.BytesIO()
    with ZipFile(out, "w") as z:
        for name, data in entries:
            info = ZipInfo(name, DATE)
            info.compress_type = ZIP_STORED if name.endswith((".zip", ".apk")) else ZIP_DEFLATED
            info.external_attr = 0o644 << 16
            z.writestr(info, data)
    return out.getvalue()


# Generated descriptors use NEMESIS's quoted multiline values. In quoted text
# only a backslash before a double quote or another backslash is an escape.
METADATA_FIELD = re.compile(r'([\w.-]+)=(?:"((?:\\.|[^"\\])*)"|([^"\n]*))(?:\n|\Z)')


def descriptor_fields(text):
    header, _, body = text.partition("\n")
    if header != "[nemesis]":
        raise ValueError("Missing NEMESIS descriptor header")
    fields = {}
    while body and not body.startswith("["):
        line, _, rest = body.partition("\n")
        if not line or line.startswith(("#", ";")):
            body = rest
            continue
        match = METADATA_FIELD.match(body)
        if not match:
            raise ValueError(f"Invalid NEMESIS field: {line}")
        key, quoted, plain = match.groups()
        if key in fields:
            raise ValueError(f"Duplicate NEMESIS field: {key}")
        fields[key] = plain if quoted is None else re.sub(r'\\(["\\])', r'\1', quoted)
        body = body[match.end():]
    # NEMESIS 1.17.1 meta_parse counts UTF-8 code points, including line breaks.
    for key, limit in (("short-desc", 64), ("detailed-desc", 256)):
        value = fields.get(key, "")
        if not 0 < len(value) <= limit:
            raise ValueError(f"{fields.get('id')}: {key} must contain 1–{limit} characters")
        if r"\n" in value or "\r" in value or "\x00" in value:
            raise ValueError(f"{fields.get('id')}: use physical LF for line breaks in {key}")
    return fields


def meta(zip_bytes):
    with ZipFile(io.BytesIO(zip_bytes)) as archive:
        return descriptor_fields(archive.read("NEMESIS.data").decode())


def plan_constants():
    src = (HERE / "android/src/kr/dl3/setup/Plan.java").read_text()
    s = lambda name: re.search(rf'\b{name} = "([^"]+)"', src)[1]
    arr = lambda name: sorted(re.findall(r'"([^"]+)"', re.search(rf"{name} = \{{([^}}]*)\}}", src)[1]))
    return {"hmgapi": s("HMGAPI_VER"), "hotspot": (s("HOTSPOT_VER"), arr("HOTSPOT_CONFLICTS")),
            "carplay": (s("CARPLAY_VER"), arr("CARPLAY_CONFLICTS")), "home": s("HOME_VER"),
            "stock": (s("STOCK_VER"), arr("STOCK_CONFLICTS"))}


def read_components(directory, names):
    files = {}
    for line in (directory / "SHA256SUMS").read_text().splitlines():
        match = re.fullmatch(r"([0-9a-f]{64})  ([a-z0-9.-]+)", line)
        if not match or match[2] in files:
            sys.exit("Invalid or duplicate DL3 component checksum")
        files[match[2]] = match[1]
    if not set(names) <= set(files):
        sys.exit(f"{directory.name}: the checksum manifest must list {', '.join(names)}")
    return [pinned(directory / name, files[name], name) for name in names]


def check_signed_mod(carplay, mod_id=MOD_ID, version=CARPLAY_MOD_VERSION, name=CARPLAY_NAME):
    with ZipFile(io.BytesIO(carplay)) as wrapper:
        if wrapper.read("mod/id").decode().strip() != mod_id:
            sys.exit("Wrong CarPlay mod/id")
        nested = wrapper.read("mod/package.zip")
    with ZipFile(io.BytesIO(nested)) as mod:
        manifest_bytes = mod.read("META-HMGAPI/manifest.json")
        manifest = json.loads(manifest_bytes)
        signature = base64.b64decode(mod.read("META-HMGAPI/signature").strip(), validate=True)
        if (manifest.get("id"), manifest.get("version")) != (mod_id, version):
            sys.exit("Wrong signed CarPlay id or version")
        # The wrapper checksum pins the release. Verify that the signature and every
        # member carried into the USB also agree with the embedded HMG-API manifest.
        names = mod.namelist()
        if len(set(names)) != len(names):
            sys.exit("Duplicate CarPlay mod member")
        payload = set(names) - {"META-HMGAPI/manifest.json", "META-HMGAPI/signature"}
        if manifest.get("files") != {name: sha(mod.read(name)) for name in payload}:
            sys.exit("CarPlay mod contents differ from signed manifest")
        descriptor = json.loads(mod.read("mod.json"))
        if (descriptor.get("id"), descriptor.get("name"), descriptor.get("version")) != (mod_id, name, version):
            sys.exit("Wrong CarPlay descriptor id, name or version")
    with tempfile.TemporaryDirectory() as directory:
        key = Path(directory) / "public.der"
        sig = Path(directory) / "signature.der"
        public_key = base64.b64decode(manifest["key"], validate=True)
        if sha(public_key) != MOD_SIGNER_SHA:
            sys.exit("Unexpected CarPlay release signing key")
        key.write_bytes(public_key)
        sig.write_bytes(signature)
        subprocess.run(["openssl", "dgst", "-sha256", "-keyform", "DER", "-verify", str(key),
                        "-signature", str(sig)], input=manifest_bytes, check=True)


def integrated_home():
    standalone = pinned(HOME, HOME_SHA, "Drive Home NEMESIS package")
    with ZipFile(io.BytesIO(standalone)) as archive:
        header = archive.read("NEMESIS.data").decode()
        replacements = {
            "short-desc": "시계·날씨와 폰 프로젝션의 현재 재생 곡 표시",
            "detailed-desc": "\n\n".join((HOME_FEATURE, VERIFIED_MODELS, HOME_CAUTION, RESPONSIBILITY)),
        }
        for key, value in replacements.items():
            header, count = re.subn(rf'^({key}=)"[^"\n]*"$',
                                    lambda match: match[1] + '"' + value + '"', header, flags=re.M)
            if count != 1:
                sys.exit(f"Expected exactly one {key} in the pinned Drive Home package")
        return pack([(name, header.encode() if name == "NEMESIS.data" else archive.read(name))
                     for name in archive.namelist()])


def setup_package(apk, payload):
    description = "\n\n".join((SETUP_FEATURE, VERIFIED_MODELS, SETUP_CAUTION, RESPONSIBILITY))
    data = f"""[nemesis]
version=1.1
id=dl3.setup
name=DL3 통합 설치
type=application
package-version={SETUP_VERSION}
short-desc="내장 Wi-Fi나 무선랜카드로 무선 CarPlay·AA, 드라이브 홈 설치 (시험판)"
detailed-desc="{description}"
os="{OS}"
models="any"
depends="{NEMESIS_MIN}"
preinstall=scripts/pre.sh
postinstall=scripts/post.sh

[app.0]
kind=apk
path=app/DL3Setup.apk
package=kr.dl3.setup
component=kr.dl3.setup/.Setup
"""
    descriptor_fields(data)
    entries = [("NEMESIS.data", data.encode()), ("app/DL3Setup.apk", apk)]
    entries += [(f"scripts/{p.name}", p.read_bytes()) for p in sorted((HERE / "package/scripts").glob("*.sh"))]
    entries += [(f"payload/{name}", b) for name, b in payload]
    return pack(entries)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--setup-apk", required=True)
    ap.add_argument("--output", required=True)
    a = ap.parse_args()

    hotspot, = read_components(COMPONENTS, [HOTSPOT + ".zip"])
    carplay, stock = read_components(BETA_COMPONENTS, [CARPLAY + ".zip", STOCK + ".zip"])
    home = integrated_home()
    want = plan_constants()
    for raw, package_id, name, version in ((hotspot, HOTSPOT, "DL3 Wireless LAN AP", HOTSPOT_VERSION),
                                           (carplay, CARPLAY, CARPLAY_NAME, CARPLAY_VERSION),
                                           (home, "kr.drive.home", "드라이브 홈", want["home"]),
                                           (stock, STOCK, STOCK_NAME, want["stock"][0])):
        fields = meta(raw)
        if (fields.get("id"), fields.get("name"), fields.get("package-version")) != (
                package_id, name, version):
            sys.exit(f"Wrong NEMESIS id, name or version in {package_id}")
        if NEMESIS_MIN not in fields.get("depends", "").split(","):
            sys.exit(f"{package_id} must refuse NEMESIS older than 1.17.1 ({NEMESIS_MIN})")
    for key, package, version in (("hotspot", hotspot, HOTSPOT_VERSION), ("carplay", carplay, CARPLAY_VERSION),
                                  ("stock", stock, want["stock"][0])):
        dependencies = set(meta(package).get("depends", "").split(","))
        conflicts = sorted(item[1:].partition("@")[0] for item in dependencies if item.startswith("!"))
        if (version, conflicts) != want[key]:
            sys.exit(f"Plan.java {key} version or conflicts differ from the package")
        # CarPlay + AA runs on either AP, so neither it nor Stock AP needs the LAN AP
        if key in ("carplay", "stock") and (f"hmgapi@>={want['hmgapi']}" not in dependencies
                                            or any(d.startswith(HOTSPOT + "@") for d in dependencies)):
            sys.exit(f"The {key} package must need HMG-API and not the LAN AP")
    check_signed_mod(carplay)
    check_signed_mod(stock, STOCK_MOD, STOCK_MOD_VERSION, STOCK_NAME)
    payload = [(HOTSPOT + ".zip", hotspot), (CARPLAY + ".zip", carplay), (STOCK + ".zip", stock), ("kr.drive.home.zip", home)]
    setup = setup_package(Path(a.setup_apk).read_bytes(), payload)
    if NEMESIS_MIN not in meta(setup).get("depends", "").split(","):
        sys.exit("dl3.setup must refuse NEMESIS older than 1.17.1")
    usb = f"""[nemesis]
version=1.1
type=execute
path=start-setup.sh
"""
    readme = (HERE / "README-USB.txt").read_bytes()
    bootstrap = (HERE / "usb/start-setup.sh").read_text().replace("@SETUP_VERSION@", SETUP_VERSION)
    out = pack([("NEMESIS.data", usb.encode()), ("start-setup.sh", bootstrap.encode()),
                ("scripts/registry.sh", (HERE / "package/scripts/registry.sh").read_bytes()),
                ("scripts/pre.sh", (HERE / "package/scripts/pre.sh").read_bytes()),
                ("README.txt", readme), ("packages/dl3.setup.zip", setup)])
    Path(a.output).write_bytes(out)
    for name, b in payload + [("dl3.setup.zip", setup), (Path(a.output).name, out)]:
        print(f"{sha(b)}  {name}")


if __name__ == "__main__":
    main()
