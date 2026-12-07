"""Encode the ordered, existing 1,050 game concepts with the pinned ViTamin text tower."""

import csv
import json
import sys
from pathlib import Path

import numpy as np
import torch

TOOLS = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(TOOLS))
from compare_drawing_models import text_matrix
from drawing_model_adapters import ViTaminAdapter, unit
from evaluate_tinyclip import PROMPTS, ROOT

WORK = ROOT / "build/expansion"
MODEL = ROOT / "build/model-comparison/vitamin"


def main():
    rows = list(csv.DictReader((ROOT / "datasets/catalog-candidates.csv").open()))
    assert len({r["candidate_id"] for r in rows}) == len(rows) == 1050
    names = [row["english_concept"] for row in rows]
    WORK.mkdir(exist_ok=True, parents=True)
    torch.set_num_threads(6)
    with torch.inference_mode():
        adapter = ViTaminAdapter(MODEL)
        vectors = unit(
            torch.stack([text_matrix(adapter, names, p) for p in PROMPTS]).mean(0)
        )
    np.save(WORK / "texts.npy", vectors.numpy())
    (WORK / "order.json").write_text(json.dumps([r["candidate_id"] for r in rows]))
    print(vectors.shape)


if __name__ == "__main__":
    main()
