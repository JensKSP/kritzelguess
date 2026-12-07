#!/usr/bin/env python3
"""Check model integrity, reference coverage and native packaging in every nightly APK."""
import hashlib
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
from zipfile import ZIP_DEFLATED, ZIP_STORED, ZipFile

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "KritzelGuess/src/main/assets"
ABIS = {"arm64-v8a", "armeabi-v7a", "x86", "x86_64"}
ORT_LIBS = {"libonnxruntime.so", "libonnxruntime4j_jni.so"}


def source_assets():
    ids = (ASSETS / "ml/ids.txt").read_text().splitlines()
    references = [ASSETS / "references" / (key + ".png") for key in ids]
    if len(set(ids)) != 950:
        raise ValueError("Expected 950 unique drawing IDs")
    files = [p for p in (ASSETS / "ml").rglob("*") if p.is_file()] + references
    hashes = {}
    for path in files:
        with path.open("rb") as stream:
            hashes["assets/" + path.relative_to(ASSETS).as_posix()] = hashlib.file_digest(stream, "sha256").digest()
    return hashes


def check_apk(path, abis, hashes):
    with ZipFile(path) as apk:
        for name, digest in hashes.items():
            with apk.open(name) as stream:
                if hashlib.file_digest(stream, "sha256").digest() != digest:
                    raise ValueError(f"{path.name}: altered {name}")
        if apk.getinfo("assets/ml/vision.onnx").compress_type != ZIP_STORED:
            raise ValueError(f"{path.name}: the model must support memory mapping")
        native = [i for i in apk.infolist() if i.filename.startswith("lib/") and i.filename.endswith(".so")]
        actual_abis = {i.filename.split("/")[1] for i in native}
        if actual_abis != abis:
            raise ValueError(f"{path.name}: expected {sorted(abis)}, found {sorted(actual_abis)}")
        for abi in abis:
            filenames = {i.filename.split("/")[-1] for i in native if i.filename.startswith(f"lib/{abi}/")}
            if not ORT_LIBS <= filenames:
                raise ValueError(f"{path.name}: incomplete ONNX Runtime for {abi}")
        for lib in native:
            if lib.compress_type != ZIP_DEFLATED:
                raise ValueError(f"{path.name}: uncompressed {lib.filename}")
            with tempfile.NamedTemporaryFile() as temp, apk.open(lib) as stream:
                shutil.copyfileobj(stream, temp)
                temp.flush()
                sections = subprocess.check_output(["readelf", "--wide", "--sections", temp.name], text=True)
            if re.search(r"\]\s+\.(?:symtab\s|z?debug[_\s])", sections):
                raise ValueError(f"{path.name}: unstripped {lib.filename}")
    print(f"{path.name}: {path.stat().st_size:,} bytes, model and 950 reference drawings verified")


if __name__ == "__main__":
    directory = Path(sys.argv[1])
    expected = {"KritzelGuess-release.apk": ABIS}
    expected.update({f"KritzelGuess-release-{abi}.apk": {abi} for abi in ABIS})
    if {p.name for p in directory.glob("*.apk")} != set(expected):
        sys.exit("Expected the universal APK and one standalone APK for each supported ABI")
    digests = source_assets()
    for filename, abis in sorted(expected.items()):
        check_apk(directory / filename, abis, digests)
