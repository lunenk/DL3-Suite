"""Codex: promote verified beta components; replace only the reviewed LAN AP scripts."""
import argparse
import base64
import hashlib
import json
import re
from pathlib import Path
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import ec
from carplay_component import unpack, pack, sign

ROOT = Path(__file__).resolve().parents[2]
SIGNER = 'ab81ed4a1301cbbeebbe8bc9d5c88569ae14c73cfd6981e6fd37eccd507ce229'
VERSION = '1.1.0'

def digest(data): return hashlib.sha256(data).hexdigest()

def pinned(directory, name):
    manifest = dict((n, h) for h, n in (line.split() for line in (directory / 'SHA256SUMS').read_text().splitlines()))
    data = (directory / name).read_bytes()
    assert digest(data) == manifest[name], name
    return unpack(data)

def verify_mod(entries):
    raw = entries['META-HMGAPI/manifest.json']
    manifest = json.loads(raw)
    public = base64.b64decode(manifest['key'], validate=True)
    assert digest(public) == SIGNER
    serialization.load_der_public_key(public).verify(base64.b64decode(entries['META-HMGAPI/signature']), raw, ec.ECDSA(hashes.SHA256()))
    unsigned = {n: b for n, b in entries.items() if not n.startswith('META-HMGAPI/')}
    assert manifest['files'] == {n: digest(b) for n, b in unsigned.items()}
    return unsigned

def promote_mod(directory, name, key):
    wrapper = pinned(directory, name)
    unsigned = verify_mod(unpack(wrapper['mod/package.zip']))
    info = json.loads(unsigned['mod.json'])
    assert info['version'] in ('1.1.0-beta.7', '1.1.0-beta.3')
    old_version = info['version']
    info['version'] = VERSION
    info['description'] = info['description'].replace('시험판(beta7). ~beta6 업데이트(같은 서명).', '정식 버전. 이전 배포본에서 업데이트(같은 서명).')
    info['description'] = info['description'].replace('시험판(beta3)입니다. ', '')
    unsigned['mod.json'] = (json.dumps(info, ensure_ascii=False, indent=2) + '\n').encode()
    wrapper['mod/package.zip'] = sign(unsigned, key, VERSION, info['id'])
    assert verify_mod(unpack(wrapper['mod/package.zip'])) == unsigned
    metadata = wrapper['NEMESIS.data'].decode()
    metadata = re.sub(r'^package-version=.*$', 'package-version=' + VERSION, metadata, flags=re.M)
    metadata = metadata.replace(' (시험판)', '').replace('시험판(beta7). ~beta6 업데이트(같은 서명).', '정식 버전. 이전 배포본에서 업데이트(같은 서명).').replace('시험판(beta3)입니다. ', '')
    wrapper['NEMESIS.data'] = metadata.encode()
    print(name + ': verified signer; ' + old_version + ' -> ' + VERSION + '; code and settings unchanged')
    return pack(wrapper)

def promote_ap():
    entries = pinned(ROOT / 'releases/dl3-components-1.1.0-beta.9', 'dl3.carplay.hotspot.zip')
    checks = [(h, n) for h, n in (line.split() for line in entries['SHA256SUMS'].decode().splitlines())]
    for h, n in checks: assert digest(entries[n]) == h, n
    for name in ['svc/hotspot.sh', 'bin/ap-conf.sh']:
        entries[name] = (ROOT / 'dl3-setup/lan-ap' / name).read_bytes()
        assert b'\r' not in entries[name], name
    metadata = entries['NEMESIS.data'].decode().replace('package-version=1.0.99.3', 'package-version=1.1.0')
    metadata = metadata.replace('LAN AP 1.1.0-beta.3(시험판): 이전에 성공한 동글은 부팅 직후 바로 연결', '동글 AP 경량화 1.1.0')
    metadata = metadata.replace('이 패키지는 K5 DL3와 Apple CarPlay 조합에서만 동작을 확인했습니다.\n무선 랜카드는 ipTIME AX900mini 모델만 테스트했습니다.', '원본은 K5 DL3·CarPlay·AX900mini에서 확인했습니다.\n이번 수정판은 PC 검증만 마쳤습니다.')
    entries['NEMESIS.data'] = metadata.encode()
    entries['bin/status.sh'] = entries['bin/status.sh'].replace(b'1.1.0-beta.3', b'1.1.0')
    entries['SHA256SUMS'] = ''.join(f'{digest(entries[n])}  {n}\n' for _, n in checks).encode()
    for h, n in (line.split() for line in entries['SHA256SUMS'].decode().splitlines()): assert digest(entries[n]) == h
    return pack(entries)

def build(key):
    public = key.public_key().public_bytes(serialization.Encoding.DER, serialization.PublicFormat.SubjectPublicKeyInfo)
    assert digest(public) == SIGNER, 'Official mod key required'
    source = ROOT / 'releases/dl3-components-1.1.0-beta.9'
    files = {'dl3.carplay.hotspot.zip': promote_ap()}
    for name in ['hmgapi.k5-dl3-usb-carplay.zip', 'hmgapi.dl3-stock-ap.zip']:
        files[name] = promote_mod(source, name, key)
    target = ROOT / 'releases/dl3-components-1.1.0'
    target.mkdir(exist_ok=True)
    for name, data in files.items(): (target / name).write_bytes(data)
    (target / 'SHA256SUMS').write_text(''.join(f'{digest(data)}  {name}\n' for name, data in files.items()), encoding='utf-8')

if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--key', type=Path, required=True)
    args = parser.parse_args()
    build(serialization.load_pem_private_key(args.key.read_bytes(), None))
