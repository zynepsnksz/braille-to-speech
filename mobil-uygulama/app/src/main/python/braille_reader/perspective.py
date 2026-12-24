"""Perspektif düzeltme: yalnızca nokta konumlarından.

Braille noktaları düzenli bir ızgaradadır. Eğik çekimde sıralar ve sütunlar
birbirine yaklaşır; burada onları yeniden paralel yapan dönüşüm aranır. Ölçüt,
noktaların y ve x eksenine izdüşümünün ne kadar "keskin" (üst üste) olduğudur.

Dört parametre: sıra açısı, sütun açısı ve iki perspektif katsayısı.
"""
import numpy as np

MIN_DOTS = 40        # az noktada ızgara güvenilir kestirilemez
MIN_GAIN = 1.02      # bu kadar keskinleşme yoksa noktalara dokunulmaz
MAX_MOVE = 5         # bir noktayı d cinsinden bundan çok oynatan sonuç güvenilmezdir


def _transform(points, parameters, size):
    """points: merkeze göre, size ile bölünmüş koordinatlar."""
    row_angle, column_angle, g, h = parameters
    w = 1 + g * points[:, 0] + h * points[:, 1]
    x, y = points[:, 0] / w, points[:, 1] / w
    moved = np.stack([x + np.tan(column_angle) * y, y - np.tan(row_angle) * x], axis=1)
    # Küçültme izdüşümü yapay olarak keskinleştirmesin diye yayılım korunur.
    moved -= moved.mean(axis=0)
    moved *= points.std(axis=0) / moved.std(axis=0)
    return moved * size


def _sharpness(values, pitch, sigma):
    bin_width = sigma * pitch / 2
    histogram = np.bincount(((values - values.min()) / bin_width).astype(int))
    kernel = np.exp(-0.5 * (np.arange(-5, 6) / 2) ** 2)
    smooth = np.convolve(histogram, kernel)
    return float((smooth**2).sum())


def rectify(points, pitch):
    """Perspektifi düzeltilmiş noktaları döndürür (gerek yoksa aynen)."""
    if len(points) < MIN_DOTS:
        return points
    centre = points.mean(axis=0)
    size = np.abs(points - centre).max()
    local = (points - centre) / size

    def score(parameters, sigma):
        moved = _transform(local, parameters, size)
        return (_sharpness(moved[:, 1], pitch, sigma)
                + _sharpness(moved[:, 0], pitch, sigma))

    parameters = np.zeros(4)
    # Önce bulanık ölçütle kaba, sonra keskin ölçütle ince arama.
    for sigma, step in [(0.5, 0.08), (0.3, 0.04), (0.18, 0.02), (0.18, 0.01), (0.18, 0.004)]:
        best = score(parameters, sigma)
        improved = True
        while improved:
            improved = False
            for i in range(4):
                for direction in (1, -1):
                    trial = parameters.copy()
                    trial[i] += direction * step
                    if np.abs(trial).max() > 0.35:
                        continue
                    value = score(trial, sigma)
                    if value > best * 1.001:
                        parameters, best, improved = trial, value, True
                        break

    if score(parameters, 0.18) < MIN_GAIN * score(np.zeros(4), 0.18):
        return points
    moved = _transform(local, parameters, size) + centre
    if np.abs(moved - points).max() > MAX_MOVE * pitch:
        return points
    return moved
