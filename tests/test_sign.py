import cv2
import numpy as np
import pytest

from braille_reader import read_braille
from synth import render
from test_pipeline import encode


def plate(text, yaw):
    """Koyu levha üzerinde açık renk noktalar; kamera yaw derece yandan bakar."""
    page = render([encode(line) for line in text])
    gray = page if page.ndim == 2 else cv2.cvtColor(page, cv2.COLOR_BGR2GRAY)
    dark = np.where(gray < 128, 230, 50).astype(np.uint8)
    canvas = cv2.copyMakeBorder(dark, 300, 300, 200, 200, cv2.BORDER_CONSTANT, value=50)
    height, width = canvas.shape
    f = 0.75 * max(height, width)
    camera = np.array([[f, 0, width / 2], [0, f, height / 2], [0, 0, 1]])
    turn, _ = cv2.Rodrigues(np.array([0.0, np.radians(yaw), 0.0]))
    # Levha kendi merkezi etrafında döner; kadrajın ortasında kalır.
    pose = np.column_stack([turn[:, 0], turn[:, 1], [0, 0, f]])
    centre = np.array([[1, 0, -width / 2], [0, 1, -height / 2], [0, 0, 1]])
    return cv2.warpPerspective(canvas, camera @ pose @ centre, (width, height), borderValue=50)


@pytest.mark.parametrize("yaw", [0, 25, -35])
def test_reads_dark_plate_from_an_angle(yaw):
    text = ["bilgisayar bolumu", "zemin kat"]
    lines = read_braille(plate(text, yaw))["text"].split("\n")
    assert [line.strip() for line in lines] == text
