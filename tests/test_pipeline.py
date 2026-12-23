import pytest

from braille_reader import read_braille, read_braille_file
from braille_reader.alphabet import CAPITAL, LETTERS, NUMBER, DIGITS, cell
from synth import render

CELLS = {ch: c for c, ch in LETTERS.items()}
CELLS.update({" ": frozenset(), ".": cell("256")})


def encode(text):
    out = []
    for ch in text:
        lower = {"İ": "i", "I": "ı"}.get(ch, ch.lower())
        if ch != lower:
            out.append(CAPITAL)
        out.append(CELLS[lower])
    return out


TEXT = ["Merhaba dünya.", "Görüntü işleme çalışıyor"]
LINES = [encode(t) for t in TEXT]


@pytest.mark.parametrize("options", [
    {},
    {"pitch": 12},
    {"pitch": 34},
    {"angle": 7},
    {"angle": -12},
    {"angle": 30},
    {"angle": -40},
    {"noise": 8},
    {"shading": 90},
    {"angle": 4, "noise": 6, "shading": 60},
])
def test_reads_synthetic_text(options):
    result = read_braille(render(LINES, **options))
    assert result["success"]
    assert result["text"] == "\n".join(TEXT)


def test_reads_number():
    one, two = [c for c, n in DIGITS.items() if n in "12"]
    result = read_braille(render([encode("sayfa ") + [NUMBER, one, two]]))
    assert result["text"] == "sayfa 12"


def test_blank_image_fails_cleanly():
    import numpy as np
    result = read_braille(np.full((300, 300), 200, np.uint8))
    assert not result["success"] and result["message"]


def test_missing_file_fails_cleanly():
    assert not read_braille_file("yok.png")["success"]
