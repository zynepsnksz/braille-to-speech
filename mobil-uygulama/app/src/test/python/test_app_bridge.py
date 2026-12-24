"""Köprü testleri. Yapay görüntüler Zeynep'in deposundaki tests/ klasöründen gelir.

    $env:PYTHONPATH = "app/src/main/python;<braille-to-speech>/tests"
    python -m pytest app/src/test/python
"""
import json

import cv2
import numpy as np
import pytest

from app_bridge import read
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


def test_broken_file_is_rejected():
    assert not json.loads(read(b"jpeg degil"))["success"]
