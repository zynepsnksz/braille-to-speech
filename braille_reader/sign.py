"""Koyu levha üzerindeki açık renkli Braille noktaları (kapı isimlikleri gibi).

Böyle bir fotoğrafta basılı harfler, levha kenarları ve logo da vardır. Braille
noktası şu üç özelliğiyle ayrılır: küçük ve yuvarlaktır, çevresi koyudur ve
aynı boyda başka noktalarla birlikte satır oluşturur.
"""
import cv2
import numpy as np

from .plate import rectify_by_dots, rectify_points

SIDE = 1600          # ayarlar bu boyuta göre
KERNEL = 17          # bundan büyük açık bölgeler nokta sayılmaz
MIN_RISE = 40        # nokta, çevresinden en az bu kadar açık olmalı
MAX_BACKGROUND = 130  # çevre bundan koyu olmalı (açık renkli kâğıt bu yolu kullanmaz)
MIN_DOTS = 12
MIN_CONTRAST = 100   # levha noktalarında tipik fark; loş kâğıt fotoğrafları bunun altında kalır


def detect_sign(gray: np.ndarray) -> np.ndarray:
    """Nokta yerleşimi adayları; levha görüntüsü değilse boş liste.

    Her aday (N, 2) dizisidir: olduğu gibi, kenarlardan düzeltilmiş ve
    noktalardan düzeltilmiş. Hangisinin doğru olduğuna okuma sonucu karar verir.
    """
    scale = SIDE / max(gray.shape)
    image = cv2.resize(gray, None, fx=scale, fy=scale,
                       interpolation=cv2.INTER_AREA if scale < 1 else cv2.INTER_CUBIC)
    kernel = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (KERNEL, KERNEL))
    rise = cv2.morphologyEx(image, cv2.MORPH_TOPHAT, kernel)
    found = _round_blobs(rise)
    round_mask = np.zeros(image.shape, np.uint8)
    for _, _, _, pixels in found:
        round_mask[pixels] = 1
    # Komşu noktalar çevre hesabına katılmaz; yoksa yan yana noktalar birbirini eler.
    other_dot = cv2.dilate(round_mask, np.ones((3, 3), np.uint8)) > 0

    dots, sizes, contrasts = [], [], []
    for centre, box_stats, size, pixels in found:
        x, y, w, h = box_stats
        # Çevre halkası: basılı harf parçalarının yanında başka açık pikseller bulunur.
        pad = max(w, h) // 2 + 2
        box = (slice(max(0, y - pad), y + h + pad), slice(max(0, x - pad), x + w + pad))
        outer = image[box][~other_dot[box]]
        level = np.percentile(image[pixels], 75)
        if (outer.size < 8 or np.median(outer) > MAX_BACKGROUND
                or np.median(outer) > level - MIN_RISE
                or np.mean(outer > level - 0.3 * MIN_RISE) > 0.15):
            continue
        dots.append(centre)
        sizes.append(size)
        contrasts.append(level - np.median(outer))

    if len(dots) < MIN_DOTS or np.median(contrasts) < MIN_CONTRAST:
        return []
    points = _keep_braille_groups(np.array(dots), np.array(sizes))
    if len(points) < MIN_DOTS:
        return []
    layouts = (points, rectify_points(image, points), rectify_by_dots(image, points))
    return [_square_spacing(layout) / scale for layout in layouts]


def _square_spacing(points):
    """Hücre içi dikey ve yatay nokta aralığını eşitler (düzeltme bu oranı bilemez)."""
    delta = points[None, :, :] - points[:, None, :]
    dx, dy = np.abs(delta[..., 0]), np.abs(delta[..., 1])
    spacing = []
    for along, across in ((dx, dy), (dy, dx)):
        nearest = np.where((across < 0.35 * along), along, np.inf).min(axis=1)
        distance = np.where((across < 0.35 * along), np.hypot(dx, dy), np.inf).min(axis=1)
        nearest = nearest[np.isfinite(distance)]
        if len(nearest) < 8:
            return points
        low = np.percentile(nearest, 15, method="lower")
        spacing.append(np.median(nearest[(nearest >= 0.75 * low) & (nearest <= 1.25 * low)]))
    ratio = spacing[0] / spacing[1]
    if not 0.4 <= ratio <= 2.5:
        return points
    return points * np.array([1.0, ratio])


def _round_blobs(rise):
    """Küçük yuvarlak lekeler: [(merkez, kutu, alan, pikseller)].

    Yakın noktalar düşük eşikte tek lekeye birleşir. Bu yüzden yüksek eşikten
    aşağı inilir; bir leke daha önce bulunan iki noktayı kapsıyorsa alınmaz.
    """
    found = []
    for threshold in range(MIN_RISE + 120, MIN_RISE - 1, -20):
        mask = (rise > threshold).astype(np.uint8)
        _, labels, stats, centres = cv2.connectedComponentsWithStats(mask)
        inside = {}
        for index, (centre, *_) in enumerate(found):
            label = labels[int(centre[1] + 0.5), int(centre[0] + 0.5)]
            inside.setdefault(label, []).append(index)
        width, height, area = (stats[:, i] for i in (cv2.CC_STAT_WIDTH, cv2.CC_STAT_HEIGHT,
                                                      cv2.CC_STAT_AREA))
        round_blob = ((area >= 6) & (area <= 220) & (area >= 0.6 * width * height)
                      & (width >= 0.6 * height) & (width <= 1.6 * height))
        for label in np.flatnonzero(round_blob[1:]) + 1:
            previous = inside.get(label, [])
            if len(previous) > 1:
                continue
            x, y, w, h = stats[label, :4]
            rows, columns = np.nonzero(labels[y : y + h, x : x + w] == label)
            blob = (centres[label], (x, y, w, h), area[label], (rows + y, columns + x))
            if previous:
                found[previous[0]] = blob
            else:
                found.append(blob)
    return found


def _keep_braille_groups(points, sizes):
    """Yakınında benzer boyda yeterince komşusu olmayan lekeleri atar."""
    delta = points[:, None, :] - points[None, :, :]
    distance = np.hypot(delta[..., 0], delta[..., 1])
    np.fill_diagonal(distance, np.inf)
    pitch = np.median(distance.min(axis=1))
    similar = (sizes[:, None] < 2.5 * sizes[None, :]) & (sizes[None, :] < 2.5 * sizes[:, None])
    linked = (distance < 5.5 * pitch) & (np.abs(delta[..., 1]) < 2.4 * pitch) & similar

    keep = np.zeros(len(points), bool)
    seen = np.zeros(len(points), bool)
    for start in range(len(points)):
        if seen[start]:
            continue
        group, stack = [], [start]
        seen[start] = True
        while stack:
            i = stack.pop()
            group.append(i)
            for j in np.flatnonzero(linked[i] & ~seen):
                seen[j] = True
                stack.append(j)
        if len(group) >= 6:
            keep[group] = True
    return points[keep]
