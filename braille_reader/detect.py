"""Görüntüde Braille noktalarını bulur."""
import cv2
import numpy as np

MAX_SIDE = 1600
MIN_CONTRAST = 25  # arka plandan bu kadar farklı olmayan pikseller nokta sayılmaz


def detect_dots(image: np.ndarray) -> np.ndarray:
    """(N, 2) boyutunda nokta merkezleri (x, y) döndürür."""
    gray = cv2.cvtColor(image, cv2.COLOR_BGR2GRAY) if image.ndim == 3 else image
    scale = min(1.0, MAX_SIDE / max(gray.shape))
    if scale < 1.0:
        gray = cv2.resize(gray, None, fx=scale, fy=scale, interpolation=cv2.INTER_AREA)

    gray = cv2.GaussianBlur(gray, (5, 5), 0)
    # Geniş bulanıklık aydınlatmayı tahmin eder; farkı alınca eşitsiz ışık silinir.
    sigma = max(gray.shape) / 40
    background = cv2.GaussianBlur(gray, (0, 0), sigma)
    difference = cv2.absdiff(gray, background)  # hem koyu hem parlak noktalar

    otsu, _ = cv2.threshold(difference, 0, 255, cv2.THRESH_BINARY + cv2.THRESH_OTSU)
    _, mask = cv2.threshold(difference, max(otsu, MIN_CONTRAST), 255, cv2.THRESH_BINARY)
    kernel = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (5, 5))
    mask = cv2.morphologyEx(mask, cv2.MORPH_CLOSE, kernel)

    contours, _ = cv2.findContours(mask, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_SIMPLE)
    candidates = []
    for contour in contours:
        area = cv2.contourArea(contour)
        if area < 12:
            continue
        _, _, w, h = cv2.boundingRect(contour)
        fill = area / cv2.contourArea(cv2.convexHull(contour))
        if not 0.5 <= w / h <= 2.0 or fill < 0.8:
            continue
        m = cv2.moments(contour)
        candidates.append((m["m10"] / m["m00"], m["m01"] / m["m00"], area))

    if not candidates:
        return np.empty((0, 2))
    found = np.array(candidates)
    typical = np.median(found[:, 2])
    keep = (found[:, 2] > 0.4 * typical) & (found[:, 2] < 2.5 * typical)
    return found[keep, :2] / scale
