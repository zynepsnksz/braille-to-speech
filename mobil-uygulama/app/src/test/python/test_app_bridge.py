"""Köprü testleri. Yapay görüntüler Zeynep'in deposundaki tests/ klasöründen gelir.

    $env:PYTHONPATH = "app/src/main/python;<braille-to-speech>/tests"
    python -m pytest app/src/test/python
"""
import json

import cv2
import numpy as np
import pytest

from app_bridge import read
from braille_reader.alphabet import decode_line
from braille_reader.detect import merge_duplicates
from braille_reader.layout import build_lines
from synth import emboss, render
from test_pipeline import LINES, TEXT

EXPECTED = "\n".join(TEXT * 3)


def jpeg(image):
    return cv2.imencode(".jpg", image)[1].tobytes()


@pytest.mark.parametrize("turns", range(4))
@pytest.mark.parametrize("effect", [lambda i: i, emboss])
def test_page_is_read_in_every_orientation(effect, turns):
    page = effect(render(LINES * 3, pitch=30))
    result = json.loads(read(jpeg(np.rot90(page, turns))))
    assert result["success"] and result["text"] == EXPECTED
    assert result["message"] is None


@pytest.mark.parametrize("image", [
    np.random.default_rng(1).integers(0, 255, (1200, 900, 3), np.uint8),
    np.full((400, 300), 200, np.uint8),
])
def test_images_without_braille_are_rejected(image):
    result = json.loads(read(jpeg(image)))
    assert not result["success"] and result["text"] == "" and result["message"]


A_TO_J = [{1}, {1, 2}, {1, 4}, {1, 4, 5}, {1, 5}, {1, 2, 4}, {1, 2, 4, 5}, {1, 2, 5}, {2, 4}, {2, 4, 5}]


@pytest.mark.parametrize("cell_pitch", [2.4, 2.9, 3.1])
def test_duplicate_dots_wide_cells_and_empty_bottom_row(cell_pitch):
    """a-j alt sırayı hiç kullanmaz; her beşinci nokta bir de 3 piksel ötede bulunmuş olsun."""
    d = 24
    points = np.array([(100 + k * cell_pitch * d + (dot - 1) // 3 * d, 100 + (dot - 1) % 3 * d)
                       for k, dots in enumerate(A_TO_J) for dot in sorted(dots)], float)
    points = merge_duplicates(np.concatenate([points, points[::5] + (3, 0)]))
    lines, _ = build_lines(points)
    assert ["".join(decode_line([c.dots for c in line.cells])) for line in lines] == ["abcdefghij"]


def test_broken_file_is_rejected():
    assert not json.loads(read(b"jpeg degil"))["success"]
