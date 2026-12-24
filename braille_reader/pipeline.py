"""Modülün dış arayüzü: görüntü -> sonuç sözlüğü."""
import cv2
import numpy as np

from .alphabet import UNKNOWN, decode_line
from .detect import detect_layouts
from .layout import build_lines


def _result(success, text="", confidence=0.0, characters=None, message=None):
    return {
        "success": success,
        "text": text,
        "confidence": round(confidence, 3),
        "characters": characters or [],
        "message": message,
    }


def _read(points):
    lines, _ = build_lines(points)
    return lines, [decode_line([c.dots for c in line.cells]) for line in lines]


def _plausibility(reading):
    """Adaylar arasında seçim: harf oranı yüksek, ızgaraya iyi oturan okuma."""
    lines, decoded_lines = reading
    text = "".join("".join(decoded) for decoded in decoded_lines).replace(" ", "")
    errors = [min(c.error, 0.6) for line in lines for c in line.cells if c.dots]
    if not text or not errors:
        return -1.0
    letters = sum(ch.isalpha() and ch != UNKNOWN for ch in text) / len(text)
    return letters - 0.5 * float(np.mean(errors))


def read_braille(image: np.ndarray) -> dict:
    """BGR veya gri görüntüyü okur. Güven değeri ölçülmüş olasılık değil, sezgisel skordur."""
    if image is None or image.size == 0:
        return _result(False, message="Görüntü okunamadı.")
    layouts = [points for points in detect_layouts(image) if len(points) >= 4]
    if not layouts:
        return _result(False, message="Yeterli Braille noktası bulunamadı.")

    lines, decoded_lines = max((_read(points) for points in layouts), key=_plausibility)
    texts, characters, scores = [], [], []
    for number, (line, decoded) in enumerate(zip(lines, decoded_lines)):
        texts.append("".join(decoded))
        for c, ch in zip(line.cells, decoded):
            if not c.dots:
                continue
            score = max(0.0, 1.0 - 2.0 * c.error)
            if ch == UNKNOWN:
                score = 0.0
            if not line.rows_certain:
                score *= 0.5
            scores.append(score)
            characters.append({
                "char": ch,
                "dots": sorted(c.dots),
                "line": number,
                "confidence": round(score, 3),
            })

    confidence = float(np.mean(scores))
    warnings = []
    if any(c["char"] == UNKNOWN for c in characters):
        warnings.append(f"Tanınmayan hücreler {UNKNOWN} ile gösterildi.")
    if not all(line.rows_certain for line in lines):
        warnings.append("Bazı satırlarda nokta satırı konumu belirsiz.")
    if confidence < 0.6:
        warnings.append("Güven düşük; görüntüyü daha dik ve net çekin.")
    return _result(True, "\n".join(texts), confidence, characters, " ".join(warnings) or None)


def read_braille_file(path: str) -> dict:
    # cv2.imread Windows'ta Türkçe karakterli yolları açamaz.
    try:
        data = np.fromfile(path, dtype=np.uint8)
    except OSError as error:
        return _result(False, message=f"Dosya açılamadı: {error}")
    image = cv2.imdecode(data, cv2.IMREAD_COLOR) if data.size else None
    return read_braille(image)
