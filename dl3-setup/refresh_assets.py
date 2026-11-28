import hashlib
from io import BytesIO
from pathlib import Path
from zipfile import ZipFile

def refresh_entries(setup, payload):
    here = Path(__file__).parent
    with ZipFile(BytesIO(setup)) as package:
        sources = [package.read("NEMESIS.data"), package.read("app/DL3Setup.apk")]
    sources.extend(raw for _, raw in payload)
    for _, raw in payload:
        with ZipFile(BytesIO(raw)) as component:
            sources.append(component.read("NEMESIS.data"))
    pins = "".join(hashlib.sha256(data).hexdigest() + "\n" for data in sources)
    return [
        ("scripts/release-files.jar", (here / "refresh/release-files.jar").read_bytes()),
        ("scripts/release-files.sha256", pins.encode("ascii")),
    ]
