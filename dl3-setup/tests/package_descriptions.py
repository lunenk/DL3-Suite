"""Check what the NEMESIS package reader receives from a completed DL3 USB archive."""
import hashlib
import io
import json
import re
import sys
from pathlib import Path
from zipfile import ZipFile

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from build_setup import descriptor_fields, pack

MODEL_LINES = (
    "이 패키지는 K5 DL3와 Apple CarPlay 조합에서만 동작을 확인했습니다.\n"
    "무선 랜카드는 ipTIME AX900mini 모델만 테스트했습니다."
)
RESPONSIBILITY = "설치나 사용 중 발생하는 문제는 사용자 본인의 책임입니다."
HOME_APK_SHA = "5d9bb6e4885cdd16b4c52e021ce0802bfedb54c660cd740320273dcb620aad7a"
RELEASES = Path(__file__).resolve().parents[2] / "releases"


shell_lf = b"#!/bin/sh\necho ready\n"
binary = b"signed payload\r\n\x00\xff"
assert pack([("scripts/pre.sh", shell_lf)]) == pack([("scripts/pre.sh", shell_lf.replace(b"\n", b"\r\n"))])
with ZipFile(io.BytesIO(pack([("mod/package.zip", binary), ("app/Setup.apk", binary)]))) as packed:
    assert packed.read("mod/package.zip") == packed.read("app/Setup.apk") == binary


def check_description(package, features, precautions=(), model_lines=MODEL_LINES):
    raw = package.read("NEMESIS.data").decode()
    fields = descriptor_fields(raw)
    assert 0 < len(fields["short-desc"]) <= 64 and "\n" not in fields["short-desc"]
    value = fields["detailed-desc"]
    assert 0 < len(value) <= 256 and r"\n" not in value
    assert f'detailed-desc="{value}"\n' in raw
    # Native pkg-info encodes %, |, CR and LF. Manager decodes each %HH to a
    # character before setting the package detail text.
    wire = re.sub(r"[%|\r\n]", lambda m: f"%{ord(m[0]):02X}", value)
    assert "%0A%0A" in wire and "\n" not in wire
    displayed = re.sub(r"%([0-9A-F]{2})", lambda m: chr(int(m[1], 16)), wire)
    assert displayed == value
    paragraphs = displayed.split("\n\n")
    assert len(paragraphs) == (4 if precautions else 3), paragraphs
    assert all(word in paragraphs[0] for word in features), paragraphs[0]
    assert paragraphs[1] == model_lines and paragraphs[-1] == RESPONSIBILITY, paragraphs
    if precautions:
        assert all(word in paragraphs[2] for word in precautions), paragraphs[2]
    return paragraphs


def check_home_payload(embedded):
    original = RELEASES / "drive-home-1.1.1/DL3-DriveHome-1.1.1-NEMESIS.zip"
    with ZipFile(original) as standalone:
        assert embedded.namelist() == standalone.namelist()
        for member in standalone.namelist():
            before, after = standalone.read(member), embedded.read(member)
            if member == "NEMESIS.data":
                descriptions = rb'^(short-desc|detailed-desc)="[^"\r]*"$'
                assert re.sub(descriptions, b"", before, flags=re.M) == re.sub(descriptions, b"", after, flags=re.M)
            else:
                assert before == after, member
        assert hashlib.sha256(embedded.read("app/DriveHome.apk")).hexdigest() == HOME_APK_SHA


with ZipFile(sys.argv[1]) as usb, ZipFile(io.BytesIO(usb.read("packages/dl3.setup.zip"))) as setup:
    check_description(setup, ("내장 Wi-Fi", "Stock AP", "LAN AP", "CarPlay + AA", "드라이브 홈", "설치"),
                      ("설치 전 동글을 빼세요",))
    with ZipFile(io.BytesIO(setup.read("payload/dl3.carplay.hotspot.zip"))) as hotspot:
        check_description(hotspot, ("USB", "Wi-Fi", "무선 CarPlay"),
                          ("설치 전 랜카드가 꽂혀 있으면 빼세요", "모든 패키지 설치가 끝나면",
                           "랜카드를 꽂고 아이폰을 연결", "Apple CarPlay 연결을 2분 이상 유지"),
                          model_lines="원본은 K5 DL3·CarPlay·AX900mini에서 확인했습니다.\n이번 수정판은 PC 검증만 마쳤습니다.")
    with ZipFile(io.BytesIO(setup.read("payload/hmgapi.k5-dl3-usb-carplay.zip"))) as carplay:
        paragraphs = check_description(carplay, ("무선", "CarPlay", "Android Auto", "계기판", "HUD"), ("정식", "서명", "업데이트"))
        with ZipFile(io.BytesIO(carplay.read("mod/package.zip"))) as mod:
            signed = json.loads(mod.read("mod.json"))["description"].split("\n\n")
            assert paragraphs[1:] == signed[1:], "CarPlay warnings differ from the signed HMG-API mod"
    # Stock AP beta2 (Claude, 2026-11-29; beta3 in Suite beta7): its own texts, no dongle model line, the same words as the signed mod
    with ZipFile(io.BytesIO(setup.read("payload/hmgapi.dl3-stock-ap.zip"))) as stock:
        fields = descriptor_fields(stock.read("NEMESIS.data").decode())
        assert 0 < len(fields["short-desc"]) <= 64 and 0 < len(fields["detailed-desc"]) <= 256
        paragraphs = fields["detailed-desc"].split("\n\n")
        assert "내장 Wi-Fi" in paragraphs[0] and "CarPlay + AA" in paragraphs[0], paragraphs
        assert "실차 확인 전" in paragraphs[1] and "AX900mini" not in fields["detailed-desc"], paragraphs
        assert paragraphs[-1] == RESPONSIBILITY, paragraphs
        with ZipFile(io.BytesIO(stock.read("mod/package.zip"))) as mod:
            signed = json.loads(mod.read("mod.json"))["description"].split("\n\n")
            assert sorted(mod.namelist()) == sorted(["mod.json", "META-HMGAPI/manifest.json", "META-HMGAPI/signature"]), mod.namelist()
            assert signed[-1] == RESPONSIBILITY and "실차 확인 전" in signed[1], signed
    with ZipFile(io.BytesIO(setup.read("payload/kr.drive.home.zip"))) as home:
        check_description(home, ("시계", "날씨", "폰 프로젝션", "곡명", "가수"),
                          ("업데이트하면 배경화면과 시계 설정이 초기화될 수 있습니다.",))
        check_home_payload(home)
print("Verified all five NEMESIS descriptions, warning paragraphs and the unmodified signed Home APK")
