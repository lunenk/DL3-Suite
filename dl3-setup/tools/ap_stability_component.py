"""Codex: package AP 1.1.1; preserve the released drivers and signed projection mods."""
from pathlib import Path
from stable_components import digest, pack, pinned

ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / 'releases/dl3-components-1.1.0'
TARGET = ROOT / 'releases/dl3-components-1.1.1'


def build():
    name = 'dl3.carplay.hotspot.zip'
    assert digest((SOURCE / name).read_bytes()) == 'b5b2cb742c0d7c9f34bab5ab137dc7dd9105cd17c1759c9cc094b46e96cc4eae'
    original = pinned(SOURCE, name)
    entries = dict(original)
    checks = [line.split() for line in entries['SHA256SUMS'].decode().splitlines()]
    for checksum, member in checks:
        assert digest(entries[member]) == checksum, member
    source = ROOT / 'dl3-setup/lan-ap'
    assert (source / 'bin/ap-conf.sh').read_bytes().replace(b'\r\n', b'\n') == entries['bin/ap-conf.sh']
    entries['svc/hotspot.sh'] = (source / 'svc/hotspot.sh').read_bytes().replace(b'\r\n', b'\n')
    entries['NEMESIS.data'] = entries['NEMESIS.data'].replace(b'1.1.0', b'1.1.1')
    entries['bin/status.sh'] = entries['bin/status.sh'].replace(b'1.1.0', b'1.1.1')
    entries['SHA256SUMS'] = ''.join(f'{digest(entries[n])}  {n}\n' for _, n in checks).encode()
    assert {n for n in entries if entries[n] != original[n]} == {
        'svc/hotspot.sh', 'NEMESIS.data', 'bin/status.sh', 'SHA256SUMS'}
    for checksum, member in (line.split() for line in entries['SHA256SUMS'].decode().splitlines()):
        assert digest(entries[member]) == checksum, member
    files = {name: pack(entries)}
    for name in ['hmgapi.k5-dl3-usb-carplay.zip', 'hmgapi.dl3-stock-ap.zip']:
        pinned(SOURCE, name)
        files[name] = (SOURCE / name).read_bytes()
    TARGET.mkdir(exist_ok=True)
    for name, data in files.items():
        (TARGET / name).write_bytes(data)
    (TARGET / 'SHA256SUMS').write_text(''.join(f'{digest(b)}  {n}\n' for n, b in files.items()), encoding='utf-8')
    print('AP 1.1.1 packaged. Driver/config bytes and signed CarPlay/Stock AP ZIPs preserved.')


if __name__ == '__main__':
    build()
