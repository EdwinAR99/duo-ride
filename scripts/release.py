"""Comprobaciones y version.json de una publicación. Uso, desde la raíz del repositorio:

  python scripts/release.py check v0.8.0 [version.json de la última publicada]
  python scripts/release.py manifest duo-ride.apk version.json
"""
import hashlib
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


def app_version(root=ROOT):
    gradle = (root / "app/build.gradle.kts").read_text(encoding="utf-8")
    code = re.search(r"^\s*versionCode = (\d+)\s*$", gradle, re.M)
    name = re.search(r'^\s*versionName = "(\d+\.\d+\.\d+)"\s*$', gradle, re.M)
    if not code or not name:
        raise SystemExit("No se encuentra versionCode o versionName (n.n.n) en app/build.gradle.kts")
    return int(code[1]), name[1]


def notes(name, language="", root=ROOT):
    """Novedades en español o, con language="en", en inglés."""
    file = f"{name}.{language}.txt" if language else f"{name}.txt"
    path = root / "novedades" / file
    text = path.read_text(encoding="utf-8").strip() if path.exists() else ""
    if not text:
        raise SystemExit(f"Faltan las novedades: novedades/{file}")
    return text


def check(tag, previous=None, root=ROOT):
    code, name = app_version(root)
    if tag != f"v{name}":
        raise SystemExit(f"La etiqueta es {tag}, pero la versión de la app es {name}")
    if previous:
        last = json.loads(Path(previous).read_text(encoding="utf-8"))["versionCode"]
        if code <= last:
            raise SystemExit(f"versionCode es {code} y la última publicada tiene {last}: hay que subirlo")
    notes(name, root=root)
    notes(name, "en", root)
    print(f"Versión {name} ({code}) lista para publicar")


def manifest(apk, output, root=ROOT):
    code, name = app_version(root)
    data = Path(apk).read_bytes()
    text = json.dumps({
        "versionCode": code,
        "versionName": name,
        "size": len(data),
        "sha256": hashlib.sha256(data).hexdigest(),
        # Las versiones anteriores a la 0.9.0 solo leen "notes".
        "notes": notes(name, root=root),
        "notes_en": notes(name, "en", root),
    }, ensure_ascii=False, indent=2)
    # La app no lee archivos mayores (ReleaseInfo.MAX_JSON_BYTES).
    if len(text.encode()) > 64 * 1024:
        raise SystemExit("Las novedades son demasiado largas")
    Path(output).write_text(text, encoding="utf-8", newline="\n")


if __name__ == "__main__":
    args = sys.argv[1:]
    if args[:1] == ["check"] and len(args) in (2, 3):
        check(*args[1:])
    elif args[:1] == ["manifest"] and len(args) == 3:
        manifest(*args[1:])
    else:
        raise SystemExit(__doc__)
