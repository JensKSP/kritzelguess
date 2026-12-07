"""Read only pilot categories from the CC BY 4.0 Handheld Device Doodle Art Dataset v1."""

import concurrent.futures
import json
import random
import re
import struct
import time
import urllib.request
import zipfile
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
WORK = ROOT / "build/expansion"
URL = (
    "https://elsevier.digitalcommonsdata.com/public-files/datasets/72s9tyc5z8/files/"
    "6e3a97ad-5c9a-4274-afe1-ce37900a7fde/file_downloaded"
)
SIZE = 1811005600
# Selected by semantic identity to new game prompts, before seeing model scores.
PILOT = {
    "balloon": "balloon",
    "heart": "heart",
    "mirror": "mirror",
    "volcano": "volcano",
    "cheese": "cheese",
    "corn_on_the_cob": "corn",
    "microscope": "microscope",
    "refrigerator": "fridge",
    "wardrobe": "wardrobe",
    "printer": "printer",
    "pencil_sharpener": "pencilsharpener",
    "thermometer": "thermometer",
    "avocado": "avocardo",
    "wheelchair": "wheelchair",
    "pumpkin": "pumpkin",
    "grasshopper": "grasshopper",
    "chicken": "chicken",
    "goose": "goose",
    "ostrich": "ostrich",
    "wrench": "wrench",
    "banjo": "banjo",
    "eagle": "eagle",
    "forklift": "forklift",
    "tulip": "tulip",
}


def byte_range(start, end):
    req = urllib.request.Request(
        URL + "?range=" + str(start),
        headers={"Range": f"bytes={start}-{end}", "User-Agent": "Mozilla/5.0"},
    )
    for attempt in range(3):
        try:
            with urllib.request.urlopen(req, timeout=60) as response:
                assert (
                    response.status == 206
                    and response.headers["Content-Range"]
                    == f"bytes {start}-{end}/{SIZE}"
                )
                data = response.read()
                assert len(data) == end - start + 1
                return data
        except OSError:
            if attempt == 2:
                raise
            time.sleep(1 + attempt)


def directory():
    path = WORK / "directory.zip"
    if not path.exists():
        tail = byte_range(SIZE - 65536, SIZE - 1)
        offset = struct.unpack_from("<4s4H2LH", tail, tail.rindex(b"PK\x05\x06"))[6]
        with path.open("wb") as file:
            file.seek(offset)
            file.write(byte_range(offset, SIZE - 1))
    with zipfile.ZipFile(path) as archive:
        return archive.infolist()


def extract(label, source, infos):
    folder = WORK / "handheld" / label
    folder.mkdir(parents=True, exist_ok=True)
    by_number = {
        int(m[1]): i
        for i in infos
        if (
            m := re.fullmatch(
                rf"complete/{source}/{source}\s*\((\d+)\)\.jpg",
                i.filename,
                re.IGNORECASE,
            )
        )
    }
    if not by_number:
        names = sorted(
            (
                i
                for i in infos
                if i.filename.startswith(f"complete/{source}/")
                and i.filename.lower().endswith(".jpg")
            ),
            key=lambda i: i.filename,
        )
        by_number = dict(enumerate(names, 1))
    assert len(by_number) > 950, (source, len(by_number))
    rng = random.Random("KritzelGuess/v1/" + source)
    selected = []
    # Keep whole numerical blocks apart. The source does not identify individual artists.
    for split, first, last, count in [
        ("train", 1, 450, 32),
        ("dev", 451, 700, 12),
        ("test", 701, 1000, 20),
    ]:
        for index in sorted(
            rng.sample([n for n in sorted(by_number) if first <= n <= last], count)
        ):
            selected.append((split, by_number[index], folder / f"{split}-{index}.jpg"))
    if not all(path.exists() for _, _, path in selected):
        low = min(i.header_offset for _, i, _ in selected)
        high = max(
            i.header_offset
            + 30
            + len(i.filename.encode())
            + len(i.extra)
            + i.compress_size
            + 256
            for _, i, _ in selected
        )
        data = byte_range(low, high)
        for _, info, path in selected:
            offset = info.header_offset - low
            assert data[offset : offset + 4] == b"PK\x03\x04"
            name, extra = struct.unpack_from("<HH", data, offset + 26)
            start = offset + 30 + name + extra
            raw = data[start : start + info.compress_size]
            image = (
                zlib.decompress(raw, -15)
                if info.compress_type == zipfile.ZIP_DEFLATED
                else raw
            )
            assert zlib.crc32(image) == info.CRC
            path.write_bytes(image)
    print(label, len(selected), flush=True)
    return [
        {
            "label": label,
            "split": split,
            "source": info.filename,
            "file": str(path.relative_to(WORK)),
        }
        for split, info, path in selected
    ]


def main():
    WORK.mkdir(exist_ok=True, parents=True)
    infos = directory()
    with concurrent.futures.ThreadPoolExecutor(4) as pool:
        futures = [
            pool.submit(extract, label, source, infos)
            for label, source in PILOT.items()
        ]
        rows = [r for f in futures for r in f.result()]
    (WORK / "samples.json").write_text(json.dumps(rows, indent=2))


if __name__ == "__main__":
    main()
