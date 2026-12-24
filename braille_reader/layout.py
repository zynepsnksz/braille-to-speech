"""Nokta merkezlerinden eğiklik, satır ve hücre ızgarasını çıkarır.

Standart Braille oranları (d = hücre içi nokta aralığı, yaklaşık 2.5 mm):
hücre adımı ≈ 2.4 d, satır adımı ≈ 4 d.
"""
from dataclasses import dataclass

import numpy as np

from .perspective import rectify

PERSPECTIVE_TRY = 0.06     # bu sapmanın altında sayfa zaten düzgün sayılır
PERSPECTIVE_MARGIN = 0.04
HALF_SPACE = 1.5           # yarım boşluklu yazıda kelimeler arası hücre adımı katı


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
    # "lower": eşik gerçek bir ölçüm olsun, aşağıdaki seçim boş kalmasın.
    low = np.percentile(distance, 10, method="lower")
    return float(np.median(distance[(distance >= 0.75 * low) & (distance <= 1.25 * low)]))


def _rotate(points, angle):
    c, s = np.cos(angle), np.sin(angle)
    return points @ np.array([[c, -s], [s, c]])


def deskew(points, pitch):
    """Metni yataya döndürür (±45 dereceye kadar).

    Önce komşu noktaların yönünden kaba açı, sonra satır izdüşümünün en keskin
    olduğu ince açı bulunur. İkinci adım sayfa boyunca küçük eğimleri yakalar.
    """
    vectors, distance = _neighbours(points)
    v = vectors[np.abs(distance - pitch) < 0.2 * pitch]
    coarse = 0.0
    if len(v):
        # Izgara 90 derecede bir tekrar ettiği için açılar 4 ile çarpılıp ortalanır.
        a = np.arctan2(v[:, 1], v[:, 0]) * 4
        coarse = np.arctan2(np.sin(a).sum(), np.cos(a).sum()) / 4

    def sharpness(angle):
        y = _rotate(points, angle)[:, 1]
        bins = np.arange(y.min(), y.max() + 0.6 * pitch, 0.3 * pitch)
        return (np.histogram(y, bins)[0] ** 2).sum()

    candidates = coarse + np.radians(np.arange(-8, 8.01, 0.2))
    scores = np.array([sharpness(a) for a in candidates])
    best = candidates[scores >= 0.999 * scores.max()]
    angle = best[np.abs(best - coarse).argmin()]  # eşitlikte kaba açıya en yakın
    return _rotate(points, angle), float(np.degrees(angle))


def group_lines(points, pitch):
    """Noktaları metin satırlarına ayırır; her satır bir indeks dizisidir.

    Yatayda yakın ve düşeyde en fazla 1.4 d ayrık noktalar aynı satırdadır
    (satırlar arası boşluk en az 2 d). Bağlantı yerel olduğu için kâğıt eğriliği
    ve perspektif yüzünden satır boyunca biriken kayma satırları karıştırmaz.
    """
    order = np.argsort(points[:, 0])
    parent = list(range(len(points)))

    def root(i):
        while parent[i] != i:
            parent[i] = parent[parent[i]]
            i = parent[i]
        return i

    x, y = points[order, 0], points[order, 1]
    ends = np.searchsorted(x, x + 12 * pitch, side="right")
    for n, i in enumerate(order):
        near = np.abs(y[n + 1 : ends[n]] - y[n]) <= 1.4 * pitch
        for j in order[n + 1 : ends[n]][near]:
            a, b = root(i), root(j)
            if a != b:
                parent[b] = a

    lines = {}
    for i in range(len(points)):
        lines.setdefault(root(i), []).append(i)
    return sorted((np.array(line) for line in lines.values()),
                  key=lambda line: points[line, 1].mean())


def straighten(points, pitch):
    """Tek satırı kendi eğimine göre (±6 derece) yataylaştırır."""
    if len(points) < 6:
        return points
    centre = points.mean(axis=0)
    local = points - centre

    def sharpness(angle):
        y = _rotate(local, angle)[:, 1]
        # Her noktanın aynı yükseklikteki komşu sayısı; kutu sınırlarına bağlı değildir.
        return np.exp(-(((y[:, None] - y[None, :]) / (0.2 * pitch)) ** 2)).sum()

    candidates = np.radians(np.arange(-6, 6.01, 0.25))
    best = max(candidates, key=lambda a: (sharpness(a), -abs(a)))
    return _rotate(local, best) + centre


def _residual(x, origin, cell_pitch, pitch):
    """Her noktanın en yakın sol/sağ sütuna uzaklığı."""
    offset = (x - origin) % cell_pitch
    return np.minimum(np.minimum(offset, np.abs(offset - pitch)), cell_pitch - offset)


def fit_columns(x, pitch):
    """Tüm sayfa için ortak sütun ızgarası: (başlangıç, hücre adımı)."""
    best = None
    sample = x[:: max(1, len(x) // 250)]  # arama için örnek yeter, ince ayar hepsini kullanır
    for cell_pitch in np.linspace(2.2, 3.3, 111) * pitch:
        origins = x.min() - np.arange(0, cell_pitch, 0.04 * pitch)
        cost = (_residual(sample[None, :], origins[:, None], cell_pitch, pitch) ** 2).sum(axis=1)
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


def assign_columns(x, pitch, origin, cell_pitch):
    """Bir satırdaki noktalara hücre numarası ve sütun (0 sol, 1 sağ) verir.

    Sabit ızgara yerine ardışık sütunlar arasındaki boşluklar izlenir; böylece
    perspektif veya kâğıt eğriliği yüzünden kayma satır boyunca birikmez.
    Boşluk ya d (aynı hücre) ya da k * hücre_adımı + (sütun farkı) * d olmalıdır.
    Dinamik programlama en az sapmalı atamayı seçer.

    Dönüş: (hücre numarası, sütun, d cinsinden sapma) dizileri.
    """
    order = np.argsort(x)
    groups = [[order[0]]]
    for i in order[1:]:
        if x[i] - x[groups[-1][-1]] > 0.45 * pitch:
            groups.append([])
        groups[-1].append(i)
    centres = np.array([x[g].mean() for g in groups])
    gaps = np.diff(centres)

    def solve(step):
        # İlk sütunun sağ/sol oluşu belirsizse sayfa ızgarasına, o da eşitse sola bakılır.
        cost = [0.05 * (_residual_to(centres[0], origin + c * pitch, cell_pitch) / pitch) ** 2
                + 1e-4 * c for c in (0, 1)]
        history = []
        for gap in gaps:
            new, back = [], []
            for c in (0, 1):
                options = []
                for previous in (0, 1):
                    shift = (c - previous) * pitch
                    k = max(1, int((gap - shift) / step + 0.5))
                    error = abs(gap - k * step - shift) / pitch
                    options.append((cost[previous] + error**2, previous, k, error))
                    # Bazı levhalarda kelime boşluğu tam değil yarım hücredir.
                    error = abs(gap - HALF_SPACE * step - shift) / pitch
                    options.append((cost[previous] + error**2 + 0.02, previous, 2, error))
                    if previous == 0 and c == 1:
                        error = abs(gap - pitch) / pitch
                        options.append((cost[0] + error**2, 0, 0, error))
                best = min(options)
                new.append(best[0])
                back.append(best[1:])
            cost = new
            history.append(back)
        return min(cost), int(np.argmin(cost)), history

    step = min(np.linspace(2.2, 3.3, 23) * pitch,
               key=lambda p: (round(solve(p)[0], 6), abs(p - cell_pitch)))
    _, column, history = solve(step)

    path = [(column, 0, 0.0)]  # (sütun, önceki sütundan hücre farkı, sapma)
    for back in reversed(history):
        previous, k, error = back[column]
        path[-1] = (column, k, error)
        column = previous
        path.append((column, 0, 0.0))
    path.reverse()

    cell = np.zeros(len(x), int)
    side = np.zeros(len(x), int)
    deviation = np.zeros(len(x))
    index = 0
    for group, centre, (column, k, error) in zip(groups, centres, path):
        index += k
        cell[group] = index
        side[group] = column
        deviation[group] = np.hypot(error, (x[group] - centre) / pitch)
    return cell, side, deviation


def _residual_to(x, origin, cell_pitch):
    offset = (x - origin) % cell_pitch
    return min(offset, cell_pitch - offset)


def unshear(points, pitch):
    """Satırdaki sütunları dikleştirir.

    Eğik çekimde sıralar düzelse de sütunlar yana yatık kalabilir. Aynı x'e
    düşen nokta çiftlerini en çok yapan yatıklık aranır.
    """
    if len(points) < 8:
        return points
    x, y = points[:, 0], points[:, 1] - points[:, 1].mean()
    other_row = np.abs(y[:, None] - y[None, :]) > 0.5 * pitch

    def score(shear):
        moved = x - shear * y
        same = np.exp(-(((moved[:, None] - moved[None, :]) / (0.15 * pitch)) ** 2))
        return same[other_row].sum() * (1 - 0.1 * abs(shear))

    best = max(np.arange(-0.8, 0.81, 0.04), key=score)
    if score(best) < 1.15 * score(0.0):
        return points
    return np.stack([x - best * y, points[:, 1]], axis=1)


def find_top(y, pitch):
    """Üst nokta sırasının y'si: üç sıraya en çok noktayı en iyi oturtan değer.

    En üstteki noktayı doğrudan almak, tek bir gürültü noktasının bütün satırı
    kaydırmasına yol açar.
    """
    def score(top):
        position = (y - top) / pitch
        level = np.clip(np.round(position), 0, 2)
        return np.maximum(0, 1 - ((position - level) / 0.5) ** 2).sum()

    # Eşitlikte en alttaki aday: satırda görülen ilk sıra 1-4 numaralı noktalardır.
    candidates = np.sort(np.concatenate([y, y - pitch, y - 2 * pitch]))
    scores = np.array([score(t) for t in candidates])
    first = candidates[scores >= scores.max() - 0.3][-1]
    near = candidates[(candidates <= first) & (candidates >= first - 0.3 * pitch)]
    top = max(near, key=score)
    position = (y - top) / pitch
    inside = (position > -0.5) & (position < 2.5)
    return float(np.mean(y[inside] - np.round(position[inside]) * pitch))


def line_pitch(points, pitch):
    """Satırın kendi nokta aralığı: aynı sayfada yazı boyu veya uzaklık farklı olabilir."""
    if len(points) < 8:
        return pitch
    local = dot_pitch(points)
    return local if 0.75 * pitch <= local <= 1.4 * pitch else pitch


def build_lines(points):
    """Noktaları satır satır hücrelere dönüştürür. (satırlar, eğim açısı) döndürür."""
    pitch = dot_pitch(points)
    points, angle = deskew(points, pitch)
    lines = _layout(points, pitch)

    # Perspektif düzeltme yalnızca okumayı belirgin biçimde tutarlı kılıyorsa kabul edilir;
    # aksi halde düzensiz gerçek sayfalarda zarar veriyor. Izgara zaten oturmuşsa denenmez.
    error = _grid_error(lines)
    if error > PERSPECTIVE_TRY:
        corrected = rectify(points, pitch)
        if corrected is not points:
            other = _layout(corrected, dot_pitch(corrected))
            if _grid_error(other) < error - PERSPECTIVE_MARGIN:
                lines = other
    return lines, angle


def _grid_error(lines):
    """Hücrelerin ızgaradan ortalama sapması (d cinsinden)."""
    return float(np.mean([min(c.error, 0.6) for line in lines for c in line.cells if c.dots]))


def _layout(points, pitch):
    """Yataylaştırılmış noktalardan satır listesi."""
    origin, cell_pitch, _ = fit_columns(points[:, 0], pitch)

    lines = []
    for members in group_lines(points, pitch):
        local = line_pitch(points[members], pitch)
        line = unshear(straighten(points[members], local), local)
        line_origin, line_cell = origin, cell_pitch
        if local != pitch or len(line) >= 12:
            line_origin, line_cell, _ = fit_columns(line[:, 0], local)
        top = find_top(line[:, 1], local)
        position = (line[:, 1] - top) / local
        line = line[(position > -0.6) & (position < 2.6)]
        cell_index, column_index, deviation = assign_columns(
            line[:, 0], local, line_origin, line_cell)
        found = {}
        levels = set()
        for (x, y), k, column, x_error in zip(line, cell_index, column_index, deviation):
            level = min(2, max(0, int(round((y - top) / local))))
            levels.add(level)
            error = np.hypot(x_error, (y - top) / local - level)
            dots, worst = found.get(k, (set(), 0.0))
            dots.add(int(column) * 3 + level + 1)
            found[k] = (dots, max(worst, error))
        cells = []
        for k in range(min(found), max(found) + 1):
            dots, error = found.get(k, (set(), 0.0))
            cells.append(Cell(frozenset(dots), float(error)))
        lines.append(Line(cells, rows_certain=len(levels) == 3))
    return lines
