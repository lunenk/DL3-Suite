#!/usr/bin/env python3
"""DL3 Wireless CarPlay 1.0.2 from the signed 1.0.1 component: upstream Wireless CarPlay + AA 2.2.0, HMG-API 1.1.0.

Upstream 2.2.0 is 2.2.0-rc.9's code, and HMG-API 1.1.0 is 1.1.0-rc.10's, so no code changes. Only the
version, the sentence naming HMG-API and the settings texts naming rc.9 change (the HMG-API floor stays
1.1.0-rc.10, which 1.1.0 meets); every other
member of the mod and of its NEMESIS package keeps its bytes. The mod is signed again with the
1.0.1 release key (lunenk/DL3-signing-keys hmgapi-mod/carplay-1.0.1.key.pem), so cars with 1.0.1
update in place. Signatures are deterministic: the same key and input give the same ZIP.

    python3 dl3-setup/tools/carplay_component.py --key ~/dl3-signing-keys/hmgapi-mod/carplay-1.0.1.key.pem

Needs Python 3 and cryptography >= 43. Claude (Anthropic), 2026-11-29.
"""
import argparse
import base64
import hashlib
import io
import json
import uuid
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import ec

REPO = Path(__file__).resolve().parents[2]
SOURCE = REPO / "releases/dl3-components-1.0.1"
OUTPUT = REPO / "releases/dl3-components-1.0.2"
HOTSPOT_ZIP = "dl3.carplay.hotspot.zip"
CARPLAY_ZIP = "hmgapi.k5-dl3-usb-carplay.zip"
MOD = "k5-dl3-usb-carplay"
SIGNER_SHA = "ab81ed4a1301cbbeebbe8bc9d5c88569ae14c73cfd6981e6fd37eccd507ce229"
OLD, NEW = "1.0.1", "1.0.2"
OLD_NEED = "HMG-API rc10과 NEMESIS 1.17.1이 필요합니다."
NEW_NEED = "HMG-API 1.1.0 이상과 NEMESIS 1.17.1 이상이 필요합니다."
# settings.json: the upstream base is named 2.2.0, not rc.9
SETTINGS = (("끄면 업스트림 2.2.0-rc.9 기본 TBT를 씁니다.", "끄면 업스트림 2.2.0 기본 TBT를 씁니다."),
            ("관계없이 rc.9 기본 TBT입니다.", "관계없이 업스트림 2.2.0 기본 TBT입니다."),
            ("(upstream rc.9 CarPlay turns)", "(upstream 2.2.0 CarPlay turns)"))


def sha(data):
    return hashlib.sha256(data).hexdigest()


def unpack(blob):
    with ZipFile(io.BytesIO(blob)) as z:
        names = [i.filename for i in z.infolist() if not i.is_dir()]
        if len(set(names)) != len(names):
            raise ValueError("Duplicate ZIP entries")
        return {n: z.read(n) for n in names}


def pack(entries):
    # The same layout as the 1.0.1 build (DL3HEV-Nemesis-CarPlay-TBT k5-rc8/1.5/build.py).
    buf = io.BytesIO()
    with ZipFile(buf, "w") as out:
        for name, data in sorted(entries.items()):
            info = ZipInfo(name, (2026, 11, 24, 0, 0, 0))
            mode = 0o755 if name.endswith(".sh") else 0o644
            info.create_system = 3
            info.external_attr = (0o100000 | mode) << 16
            info.compress_type = ZIP_DEFLATED
            out.writestr(info, data)
    return buf.getvalue()


def key_uuid(public):
    raw = bytearray(hashlib.sha256(public).digest()[:16])
    raw[6] = (raw[6] & 15) | 128
    raw[8] = (raw[8] & 63) | 128
    return str(uuid.UUID(bytes=bytes(raw)))


def sign(entries, key, version, mod_id=MOD):
    public = key.public_key().public_bytes(serialization.Encoding.DER, serialization.PublicFormat.SubjectPublicKeyInfo)
    manifest = {"format": 1, "id": mod_id, "version": version, "uuid": key_uuid(public),
                "key": base64.b64encode(public).decode(), "files": {n: sha(b) for n, b in sorted(entries.items())}}
    raw = json.dumps(manifest, separators=(",", ":")).encode()
    signature = key.sign(raw, ec.ECDSA(hashes.SHA256(), deterministic_signing=True))
    key.public_key().verify(signature, raw, ec.ECDSA(hashes.SHA256()))
    return pack({**entries, "META-HMGAPI/manifest.json": raw,
                 "META-HMGAPI/signature": base64.b64encode(signature) + b"\n"})


def replace_once(data, old, new):
    old, new = old.encode(), new.encode()
    if data.count(old) != 1:
        raise ValueError(f"Expected one occurrence of {old[:70]!r}")
    return data.replace(old, new)


def carplay(wrapper_zip, key):
    wrapper = unpack(wrapper_zip)
    mod = unpack(wrapper["mod/package.zip"])
    unsigned = {n: b for n, b in mod.items() if not n.startswith("META-HMGAPI/")}
    # The 1.0.1 release key re-creates the committed 1.0.1 mod byte for byte: the signing matches.
    if sign(unsigned, key, OLD) != wrapper["mod/package.zip"]:
        raise ValueError("Re-signing 1.0.1 doesn't give the committed mod: wrong key or input")
    descriptor = unsigned["mod.json"]
    descriptor = replace_once(descriptor, f'"version": "{OLD}",', f'"version": "{NEW}",')
    descriptor = replace_once(descriptor, OLD_NEED, NEW_NEED)
    json.loads(descriptor)
    settings = unsigned["settings.json"]
    for old, new in SETTINGS:
        settings = replace_once(settings, old, new)
    json.loads(settings)
    wrapper["mod/package.zip"] = sign({**unsigned, "mod.json": descriptor, "settings.json": settings}, key, NEW)
    meta = wrapper["NEMESIS.data"]
    meta = replace_once(meta, f"\npackage-version={OLD}\n", f"\npackage-version={NEW}\n")
    meta = replace_once(meta, OLD_NEED, NEW_NEED)
    wrapper["NEMESIS.data"] = meta
    return pack(wrapper)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--key", type=Path, required=True)
    a = ap.parse_args()
    key = serialization.load_pem_private_key(a.key.read_bytes(), password=None)
    public = key.public_key().public_bytes(serialization.Encoding.DER, serialization.PublicFormat.SubjectPublicKeyInfo)
    if sha(public) != SIGNER_SHA:
        raise SystemExit("Not the DL3 Wireless CarPlay 1.0.1 release key")
    sums = dict(reversed(line.split("  ")) for line in (SOURCE / "SHA256SUMS").read_text().splitlines())
    source = {}
    for name in (HOTSPOT_ZIP, CARPLAY_ZIP):
        source[name] = (SOURCE / name).read_bytes()
        if sha(source[name]) != sums[name]:
            raise SystemExit(f"{name}: not the committed 1.0.1 component")
    files = {HOTSPOT_ZIP: source[HOTSPOT_ZIP],   # DL3 Wireless LAN AP stays 1.0.1
             CARPLAY_ZIP: carplay(source[CARPLAY_ZIP], key)}
    files["SHA256SUMS"] = "".join(f"{sha(b)}  {n}\n" for n, b in sorted(files.items())).encode()
    OUTPUT.mkdir(parents=True, exist_ok=True)
    for name, data in files.items():
        (OUTPUT / name).write_bytes(data)
    print(files["SHA256SUMS"].decode(), end="")


if __name__ == "__main__":
    main()
