"""Görüntüde Braille noktalarını bulur."""
import cv2
import numpy as np

from .sign import detect_sign

MAX_SIDE = 1600
EMBOSSED_THRESHOLD = 0.9  # parlak-gölge çifti yanıtı için alt sınır
EMBOSSED_SIDE = 1500  # kabartma ayarları bu boyuta göre yapıldı (küçük görüntü büyütülür)
MIN_CONTRAST = 25  # arka plandan bu kadar farklı olmayan pikseller nokta sayılmaz


def detect_dots(image: np.ndarray) -> np.ndarray:
    """(N, 2) boyutunda nokta merkezleri (x, y) döndürür."""
    return detect_layouts(image)[0]


def detect_layouts(image: np.ndarray) -> list:
    """Olası nokta yerleşimleri. Levhalarda birden çok, diğer görüntülerde tektir."""
    gray = cv2.cvtColor(image, cv2.COLOR_BGR2GRAY) if image.ndim == 3 else image
    sign = detect_sign(gray)
    if sign:
        return sign
    return [_detect_page(gray)]


def _detect_page(gray):
    if is_embossed(gray):
        return detect_embossed(gray)
    return detect_flat(gray)


def is_embossed(gray: np.ndarray) -> bool:
    """Düz baskıda noktalar tek yönde (koyu ya da açık) ayrışır; kabartmada iki yönde."""
    # Karar için küçük görüntü yeter ve çok daha hızlıdır.
    scale = min(1.0, 800 / max(gray.shape))
    if scale < 1.0:
        gray = cv2.resize(gray, None, fx=scale, fy=scale, interpolation=cv2.INTER_AREA)
    gray = cv2.GaussianBlur(gray, (3, 3), 0).astype(np.float32)
    difference = gray - cv2.GaussianBlur(gray, (0, 0), max(gray.shape) / 40)
    bright = np.percentile(difference, 99.5)
    dark = np.percentile(-difference, 99.5)
    return min(bright, dark) > 0.33 * max(bright, dark)


def detect_embossed(gray: np.ndarray) -> np.ndarray:
    """Kabartma noktayı, ışık yönünde yan yana duran parlak + gölge çifti olarak arar."""
    scale = EMBOSSED_SIDE / max(gray.shape)
    resized = cv2.resize(gray, None, fx=scale, fy=scale,
                         interpolation=cv2.INTER_AREA if scale < 1 else cv2.INTER_LINEAR)
    resized = cv2.GaussianBlur(resized.astype(np.float32), (0, 0), 1.0)
    difference = resized - cv2.GaussianBlur(resized, (0, 0), 7)
    # Yerel kontrasta bölmek soluk bölgelerdeki noktaları da görünür yapar.
    difference /= np.sqrt(cv2.GaussianBlur(difference**2, (0, 0), 21)) + 4
    bright = np.clip(difference, 0, 2.5)
    dark = np.clip(-difference, 0, 2.5)

    offset = _light_offset(bright, dark)
    response = np.sqrt(_shift(bright, -offset / 2) * _shift(dark, offset / 2))
    response = cv2.GaussianBlur(response, (0, 0), 1.5)
    # Arka yüzün çukurları ters sıralı (gölge-parlak) olduğundan düşük yanıt verir.
    kernel = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (13, 13))
    ys, xs = np.nonzero((response >= cv2.dilate(response, kernel)) & (response > EMBOSSED_THRESHOLD))
    return merge_duplicates(np.stack([xs, ys], axis=1) / scale)


def merge_duplicates(points: np.ndarray) -> np.ndarray:
    """Aynı noktanın çift bulunan merkezlerini birleştirir; yoksa nokta aralığı yanlış ölçülür."""
    while len(points) >= 4:
        distance = np.hypot(*(points[:, None] - points[None]).transpose(2, 0, 1))
        np.fill_diagonal(distance, np.inf)
        limit = 0.5 * np.median(distance.min(axis=1))
        if distance.min() >= limit:
            break
        used = np.zeros(len(points), bool)
        merged = []
        for i in range(len(points)):
            if used[i]:
                continue
            group = np.append(np.flatnonzero((distance[i] < limit) & ~used), i)
            used[group] = True
            merged.append(points[group].mean(axis=0))
        points = np.array(merged)
    return points


def _light_offset(bright, dark, max_offset=14):
    """Parlak taraftan gölgeye giden (dx, dy): iki haritanın en çok örtüştüğü kaydırma."""
    r = max_offset
    padded = cv2.copyMakeBorder(dark, r, r, r, r, cv2.BORDER_CONSTANT)
    half = cv2.resize(bright, None, fx=0.5, fy=0.5)
    scores = cv2.matchTemplate(cv2.resize(padded, None, fx=0.5, fy=0.5), half, cv2.TM_CCORR)
    centre_y, centre_x = (scores.shape[0] - 1) / 2, (scores.shape[1] - 1) / 2
    y, x = np.mgrid[0:scores.shape[0], 0:scores.shape[1]]
    distance = 2 * np.hypot(x - centre_x, y - centre_y)
    scores = np.where((distance >= 3) & (distance <= r), scores, 0)
    iy, ix = np.unravel_index(scores.argmax(), scores.shape)
    offset = np.array([2 * (ix - centre_x), 2 * (iy - centre_y)])
    # Çift yüzlü sayfada arka yüzün çukurları ters yönde eşleşir ve bazen daha güçlü çıkar.
    # Işık görüntünün üstünden geliyor varsayılır: kabartmanın parlak yanı üsttedir.
    return -offset if offset[1] < 0 else offset


def _shift(image, vector):
    """Sonuç(p) = image(p + vector)."""
    matrix = np.float32([[1, 0, -vector[0]], [0, 1, -vector[1]]])
    return cv2.warpAffine(image, matrix, (image.shape[1], image.shape[0]))


def detect_flat(gray: np.ndarray) -> np.ndarray:
    """Düz (basılı) yuvarlak noktaları leke olarak bulur."""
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
