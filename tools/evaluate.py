"""Angelina veri setinde nokta ve hücre başarısını ölçer.

Kullanım: python tools/evaluate.py veri/AngelinaDataset-master/books/val.txt [...]

Etiketler hücre kutusu verir; nokta konumları kutudan yaklaşık olarak hesaplanır.
Karakter yerine nokta deseni karşılaştırılır (veri seti Türkçe değil).
"""
import pathlib
import sys
import time

import cv2
import numpy as np

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent.parent))
from braille_reader.detect import detect_dots  # noqa: E402
from braille_reader.layout import build_lines  # noqa: E402

# Kutu içinde 1..6 numaralı noktaların yaklaşık (x, y) oranları
POSITIONS = [(0.28, 0.2), (0.28, 0.5), (0.28, 0.8), (0.72, 0.2), (0.72, 0.5), (0.72, 0.8)]


def load_truth(csv_path, width, height):
    """[(kutu, desen)] döndürür; desenin i. biti i+1 numaralı noktadır."""
    cells = []
    for row in csv_path.read_text().split():
        left, top, right, bottom, label = row.split(";")
        box = (float(left) * width, float(top) * height,
               float(right) * width, float(bottom) * height)
        cells.append((box, int(label)))
    return cells


def reading_order(cells):
    """Hücreleri satır satır, soldan sağa desen listesine çevirir."""
    lines = []
    for box, label in sorted(cells, key=lambda c: c[0][1]):
        previous = lines[-1][-1][0] if lines else None
        if previous is None or box[1] - previous[1] > 0.6 * (box[3] - box[1]):
            lines.append([])
        lines[-1].append((box, label))
    return [label for line in lines for _, label in sorted(line, key=lambda c: c[0][0])]


def match_dots(found, cells):
    """(eşleşen, bulunan, gerçek) nokta sayıları."""
    truth, radius = [], []
    for (left, top, right, bottom), label in cells:
        for i, (fx, fy) in enumerate(POSITIONS):
            if label >> i & 1:
                truth.append((left + fx * (right - left), top + fy * (bottom - top)))
                radius.append(0.22 * (right - left))
    free = np.ones(len(found), bool)
    matched = 0
    for point, r in zip(truth, radius):
        if not free.any():
            break
        distance = np.where(free, np.hypot(*(found - point).T), np.inf)
        i = distance.argmin()
        if distance[i] <= r:
            free[i] = False
            matched += 1
    return matched, len(found), len(truth)


def inside_labels(points, cells):
    """Yalnız etiketli hücrelerin yakınındaki noktalar (etiket bilgisi kullanır!)."""
    keep = np.zeros(len(points), bool)
    for (left, top, right, bottom), _ in cells:
        mx, my = 0.15 * (right - left), 0.1 * (bottom - top)
        keep |= ((points[:, 0] > left - mx) & (points[:, 0] < right + mx)
                 & (points[:, 1] > top - my) & (points[:, 1] < bottom + my))
    return points[keep]


def edit_distance(a, b):
    row = list(range(len(b) + 1))
    for i, x in enumerate(a, 1):
        previous, row[0] = row[0], i
        for j, y in enumerate(b, 1):
            previous, row[j] = row[j], min(row[j] + 1, row[j - 1] + 1, previous + (x != y))
    return row[-1]


def predict_cells(points):
    if len(points) < 4:
        return []
    lines, _ = build_lines(points)
    return [sum(1 << (d - 1) for d in c.dots) for line in lines for c in line.cells if c.dots]


def main(lists):
    totals = np.zeros(6)  # eşleşen, bulunan, gerçek nokta, uzaklık, hücre, etiketli alan uzaklığı
    seconds = []
    for list_file in map(pathlib.Path, lists):
        subtotal = np.zeros(6)
        for name in list_file.read_text(encoding="utf-8").split():
            path = list_file.parent / name.replace("\\", "/")
            image = cv2.imdecode(np.fromfile(path, np.uint8), cv2.IMREAD_COLOR)
            cells = load_truth(path.with_suffix(".csv"), image.shape[1], image.shape[0])
            start = time.perf_counter()
            points = detect_dots(image)
            predicted = predict_cells(points)
            seconds.append(time.perf_counter() - start)
            expected = reading_order(cells)
            subtotal += [*match_dots(points, cells), edit_distance(expected, predicted), len(expected),
                         edit_distance(expected, predict_cells(inside_labels(points, cells)))]
        report(f"{list_file.parent.name}/{list_file.name}", subtotal)
        totals += subtotal
    report("TOPLAM", totals)
    print(f"Görüntü: {len(seconds)}, ortalama süre: {np.mean(seconds):.2f} s")


def report(name, t):
    matched, found, truth, distance, cells, labelled = t
    print(f"{name}: nokta duyarlılığı (recall) {matched / truth:.1%}, "
          f"kesinlik (precision) {matched / max(found, 1):.1%}, "
          f"hücre hata oranı {distance / cells:.1%}, "
          f"yalnız etiketli alanda {labelled / cells:.1%}")


if __name__ == "__main__":
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    sys.stdout.reconfigure(encoding="utf-8")
    main(sys.argv[1:])
