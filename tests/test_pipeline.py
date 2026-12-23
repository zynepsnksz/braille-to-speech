import pytest

from braille_reader import read_braille, read_braille_file
from braille_reader.alphabet import CAPITAL, LETTERS, NUMBER, DIGITS, cell
from synth import emboss, render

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


def test_dot_pitch_with_two_distance_clusters():
    import numpy as np
    from braille_reader.layout import dot_pitch

    # En yakın komşu uzaklıkları iki ayrı kümede: ara değerli yüzdelik boş seçim verirdi.
    points = np.array([[0, 0], [1, 0]] + [[100 * i, 50] for i in range(1, 10)], float)
    points = np.vstack([points[:2], [[100 * i + j * 40, 500] for i in range(5) for j in range(2)]])
    assert np.isfinite(dot_pitch(points))


def test_reads_synthetic_embossed_text():
    result = read_braille(emboss(render(LINES, pitch=30)))
    assert result["text"] == "\n".join(TEXT)


def test_back_side_dents_do_not_win():
    """Arka yüz çukurları (üstü gölge, altı parlak) daha kalabalık olsa da ön yüz okunur."""
    import numpy as np

    front = emboss(render(LINES, pitch=30))
    back = emboss(render(LINES + LINES, pitch=30), offset=-5)
    page = np.vstack([front, back[:, : front.shape[1]]])
    assert read_braille(page)["text"].startswith("\n".join(TEXT))


def test_reads_tilted_page():
    """Üst kenarı uzaklaşmış (perspektifli) sayfa."""
    import cv2
    import numpy as np

    flat = render(LINES * 3)
    h, w = flat.shape
    corners = np.float32([[0, 0], [w, 0], [w, h], [0, h]])
    tilted = np.float32([[0.08 * w, 0.06 * h], [0.92 * w, 0], [w, h], [0, 0.94 * h]])
    matrix = cv2.getPerspectiveTransform(corners, tilted)
    image = cv2.warpPerspective(flat, matrix, (w, h), borderValue=220)
    assert read_braille(image)["text"] == "\n".join(TEXT * 3)
