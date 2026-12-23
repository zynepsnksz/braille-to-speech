"""Nokta merkezlerinden eğiklik, satır ve hücre ızgarasını çıkarır.

Standart Braille oranları (d = hücre içi nokta aralığı, yaklaşık 2.5 mm):
hücre adımı ≈ 2.4 d, satır adımı ≈ 4 d.
"""
from dataclasses import dataclass

import numpy as np


@dataclass
class Cell:
    dots: frozenset
    error: float  # ızgaradan en büyük sapma, d cinsinden


@dataclass
class Line:
    cells: list
    rows_certain: bool  # üç nokta satırı da görüldü mü


def _neighbours(points):
    delta = points[None, :, :] - points[:, None, :]
    distance = np.hypot(delta[..., 0], delta[..., 1])
    np.fill_diagonal(distance, np.inf)
    nearest = distance.argmin(axis=1)
    return delta[np.arange(len(points)), nearest], distance.min(axis=1)


def dot_pitch(points) -> float:
    _, distance = _neighbours(points)
    low = np.percentile(distance, 10)
    return float(np.median(distance[(distance >= 0.75 * low) & (distance <= 1.25 * low)]))


def deskew(points, pitch):
    """Metni yataya döndürür (±45 dereceye kadar)."""
    vectors, distance = _neighbours(points)
    v = vectors[np.abs(distance - pitch) < 0.2 * pitch]
    if len(v) == 0:
        return points, 0.0
    # Izgara 90 derecede bir tekrar ettiği için açılar 4 ile çarpılıp ortalanır.
    a = np.arctan2(v[:, 1], v[:, 0]) * 4
    angle = np.arctan2(np.sin(a).sum(), np.cos(a).sum()) / 4
    c, s = np.cos(angle), np.sin(angle)
    return points @ np.array([[c, -s], [s, c]]), float(np.degrees(angle))


def group_rows(points, pitch):
    """y'ye göre nokta satırlarını, sonra bunları metin satırlarını gruplar."""
    order = np.argsort(points[:, 1])
    rows = [[order[0]]]
    for i in order[1:]:
        if points[i, 1] - points[rows[-1][-1], 1] > 0.5 * pitch:
            rows.append([])
        rows[-1].append(i)

    lines = []
    for row in rows:
        y = points[row, 1].mean()
        if not lines or y - lines[-1][0][0] > 2.5 * pitch:
            lines.append([])
        lines[-1].append((y, row))
    return lines


def _residual(x, origin, cell_pitch, pitch):
    """Her noktanın en yakın sol/sağ sütuna uzaklığı."""
    offset = (x - origin) % cell_pitch
    targets = np.array([0.0, pitch, cell_pitch])
    return np.abs(offset[..., None] - targets).min(axis=-1)


def fit_columns(x, pitch):
    """Tüm sayfa için ortak sütun ızgarası: (başlangıç, hücre adımı)."""
    best = None
    for cell_pitch in np.linspace(2.2, 2.7, 101) * pitch:
        origins = x.min() - np.arange(0, cell_pitch, 0.04 * pitch)
        cost = (_residual(x[None, :], origins[:, None], cell_pitch, pitch) ** 2).sum(axis=1)
        # Eşit maliyette ilk aday seçilir: en soldaki nokta sol sütunda sayılır.
        i = int(np.flatnonzero(cost <= cost.min() + 1e-6 * pitch**2)[0])
        if best is None or cost[i] < best[0]:
            best = (cost[i], origins[i], cell_pitch)

    # En küçük karelerle ince ayar: x = başlangıç + k * adım + sütun * d
    _, origin, cell_pitch = best
    k = np.floor((x - origin + 0.5 * pitch) / cell_pitch)
    right = (x - origin - k * cell_pitch) > 0.5 * pitch
    if right.any() and (~right).any() and len(np.unique(k)) > 1:
        a = np.stack([np.ones_like(x), k, right.astype(float)], axis=1)
        origin, cell_pitch, pitch = np.linalg.lstsq(a, x, rcond=None)[0]
    return float(origin), float(cell_pitch), float(pitch)


def build_lines(points):
    """Noktaları satır satır hücrelere dönüştürür. (satırlar, eğim açısı) döndürür."""
    pitch = dot_pitch(points)
    points, angle = deskew(points, pitch)
    origin, cell_pitch, column_pitch = fit_columns(points[:, 0], pitch)

    lines = []
    for rows in group_rows(points, pitch):
        top = rows[0][0]
        found = {}
        levels = set()
        for _, members in rows:
            for i in members:
                x, y = points[i]
                k = int(np.floor((x - origin + 0.5 * column_pitch) / cell_pitch))
                column = int(x - origin - k * cell_pitch > 0.5 * column_pitch)
                level = min(2, max(0, int(round((y - top) / pitch))))
                levels.add(level)
                error = np.hypot(x - origin - k * cell_pitch - column * column_pitch,
                                 y - top - level * pitch) / pitch
                dots, worst = found.get(k, (set(), 0.0))
                dots.add(column * 3 + level + 1)
                found[k] = (dots, max(worst, error))
        cells = []
        for k in range(min(found), max(found) + 1):
            dots, error = found.get(k, (set(), 0.0))
            cells.append(Cell(frozenset(dots), float(error)))
        lines.append(Line(cells, rows_certain=len(levels) == 3))
    return lines, angle
