"""Eğik çekilmiş levhanın perspektifini düzeltme: kenar çizgilerinden ve noktalardan.

Kapı levhalarında yatay aralıklar ve dikey kenarlar uzun düz çizgilerdir.
Gerçekte paralel olan bu çizgiler eğik çekimde bir kaçış noktasında birleşir.
İki kaçış noktası levhanın uzaydaki iki ana yönünü verir. Telefon kamerasının
odak uzaklığı yaklaşık bilindiği için levha düzlemi karşıdan bakılmış gibi
(en-boy oranı da doğru olacak şekilde) yeniden hesaplanabilir.
"""
import cv2
import numpy as np

from .layout import deskew, dot_pitch

# Odak uzaklığı / görüntünün uzun kenarı. Telefonların ana kamerası için yaklaşık değer.
FOCAL = 0.75


def _segments(image):
    edges = cv2.Canny(cv2.GaussianBlur(image, (3, 3), 0), 40, 120)
    found = cv2.HoughLinesP(edges, 1, np.pi / 720, 80, minLineLength=120, maxLineGap=6)
    return np.empty((0, 4)) if found is None else found.reshape(-1, 4).astype(float)


def _vanishing_point(segments, centre, scale):
    """En çok (uzunlukla ağırlıklı) çizginin geçtiği noktayı arar."""
    if len(segments) < 2:
        return None
    a = np.c_[(segments[:, :2] - centre) / scale, np.ones(len(segments))]
    b = np.c_[(segments[:, 2:] - centre) / scale, np.ones(len(segments))]
    lines = np.cross(a, b)
    lines /= np.linalg.norm(lines, axis=1, keepdims=True)
    middle = (a[:, :2] + b[:, :2]) / 2
    direction = b[:, :2] - a[:, :2]
    length = np.linalg.norm(direction, axis=1)
    direction /= length[:, None]

    def support(v):
        towards = v[:2] - middle * v[2]
        towards /= np.linalg.norm(towards, axis=1, keepdims=True) + 1e-12
        error = np.abs(towards[:, 0] * direction[:, 1] - towards[:, 1] * direction[:, 0])
        return error < 0.012  # yaklaşık 0.7 derece

    longest = np.argsort(length)[::-1][:60]
    best, best_score = None, 0.0
    for n, i in enumerate(longest):
        for j in longest[n + 1 :]:
            v = np.cross(lines[i], lines[j])
            norm = np.linalg.norm(v)
            if norm < 1e-9:
                continue
            inliers = support(v / norm)
            score = length[inliers].sum()
            if score > best_score:
                best, best_score = inliers, score
    if best is None:
        return None
    _, _, vt = np.linalg.svd(lines[best] * length[best, None])
    return vt[-1]


def rectify_points(image, points):
    """Noktaları levha karşıdan görülüyormuş gibi taşır; çizgi yoksa aynen döndürür."""
    segments = _segments(image)
    if len(segments) == 0:
        return points
    # Yalnız noktaların çevresindeki çizgiler: kapı kasası gibi uzak nesneler karışmasın.
    low, high = points.min(axis=0), points.max(axis=0)
    margin = 0.25 * (high - low) + 40
    middle = (segments[:, :2] + segments[:, 2:]) / 2
    segments = segments[np.all((middle > low - margin) & (middle < high + margin), axis=1)]
    if len(segments) == 0:
        return points

    delta = segments[:, 2:] - segments[:, :2]
    angle = np.degrees(np.arctan2(delta[:, 1], delta[:, 0])) % 180
    horizontal = segments[(angle < 40) | (angle > 140)]
    vertical = segments[(angle > 60) & (angle < 120)]

    centre = np.array([image.shape[1], image.shape[0]]) / 2
    scale = FOCAL * max(image.shape)  # bu ölçekte K matrisi birim matris olur
    across = _vanishing_point(horizontal, centre, scale)
    if across is None:
        return points
    down = _vanishing_point(vertical, centre, scale)
    if down is None:
        down = np.array([0.0, 1.0, 0.0])

    # Kaçış noktaları aynı zamanda levhanın uzaydaki yönleridir.
    x_axis = across / np.linalg.norm(across)
    x_axis *= np.sign(x_axis[0]) or 1
    y_axis = down / np.linalg.norm(down)
    y_axis *= np.sign(y_axis[1]) or 1
    if abs(x_axis @ y_axis) > 0.5:  # dik olması gereken yönler çok çarpık
        return points
    y_axis -= (x_axis @ y_axis) * x_axis  # yatay çizgiler daha güvenilir
    y_axis /= np.linalg.norm(y_axis)
    normal = np.cross(x_axis, y_axis)

    rays = np.c_[(points - centre) / scale, np.ones(len(points))]
    depth = rays @ normal
    if np.any(depth < 0.25):  # düzlem neredeyse yandan görülüyorsa güvenilmez
        return points
    plane = np.stack([rays @ x_axis, rays @ y_axis], axis=1) / depth[:, None]
    return plane * scale + centre


def _rotation(angles):
    yaw, tilt, roll = angles
    cy, sy, ct, st, cr, sr = (f(a) for a in (yaw, tilt, roll) for f in (np.cos, np.sin))
    around_y = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    around_x = np.array([[1, 0, 0], [0, ct, -st], [0, st, ct]])
    around_z = np.array([[cr, -sr, 0], [sr, cr, 0], [0, 0, 1]])
    return around_z @ around_x @ around_y


def _project(rays, angles):
    """Kamerayı döndürünce noktaların görüneceği yer; düzlem yan dönerse None."""
    turned = rays @ _rotation(angles).T
    if np.any(turned[:, 2] < 0.2):
        return None
    return turned[:, :2] / turned[:, 2:]


def _grid_score(rays):
    """Noktalar ne kadar düz satır ve dik sütunlara oturuyor?"""
    distance = np.linalg.norm(rays[:, None, :2] - rays[None, :, :2], axis=2)
    np.fill_diagonal(distance, np.inf)
    near = np.argsort(distance, axis=1)[:, :2].ravel()
    own = np.repeat(np.arange(len(rays)), 2)
    a, b = np.triu_indices(len(rays), 1)

    def score(angles, sigma):
        moved = _project(rays, angles)
        if moved is None:
            return 0.0
        pitch = np.median(np.hypot(*(moved[own] - moved[near]).T))
        dx = np.abs(moved[a, 0] - moved[b, 0]) / pitch
        dy = np.abs(moved[a, 1] - moved[b, 1]) / pitch
        rows = np.exp(-((dy[dx < 30] / sigma) ** 2)).sum()
        columns = np.exp(-((dx[(dy > 0.6) & (dy < 2.6)] / sigma) ** 2)).sum()
        # Küçük ceza: eşit durumda daha az döndürülmüş çözüm seçilir.
        return (rows + 3 * columns) / len(rays) * (1 - 0.03 * (angles[0] ** 2 + angles[1] ** 2))

    return score


def _climb(score, angles, sigma, step):
    best = score(angles, sigma)
    while step > np.radians(0.4):
        moved = False
        for axis in range(3):
            for delta in (step, -step):
                trial = angles.copy()
                trial[axis] += delta
                if abs(trial[axis]) > 1.1:
                    continue
                value = score(trial, sigma)
                if value > best:
                    angles, best, moved = trial, value, True
        if not moved:
            step /= 2
    return angles, best


def rectify_by_dots(image, points):
    """Kamera açısını, noktaları en düzgün ızgaraya oturtan açı olarak arar."""
    centre = np.array([image.shape[1], image.shape[0]]) / 2
    scale = FOCAL * max(image.shape)
    rays = np.c_[(points - centre) / scale, np.ones(len(points))]
    score = _grid_score(rays)
    roll = -np.radians(deskew(points, dot_pitch(points))[1])
    starts = [
        np.array([np.radians(yaw), np.radians(tilt), r])
        for yaw in (-40, -20, 0, 20, 40)
        for tilt in (-25, 0, 25)
        for r in (roll, roll + 0.15, roll - 0.15, 0.0)
    ]
    # Kabadan inceye: az adayla devam ederek süreyi sınırlı tut.
    starts.sort(key=lambda angles: -score(angles, 0.3))
    coarse = [_climb(score, angles, 0.3, np.radians(8))[0] for angles in starts[:6]]
    coarse.sort(key=lambda angles: -score(angles, 0.15))
    angles, _ = max((_climb(score, a, 0.12, np.radians(3)) for a in coarse[:3]),
                    key=lambda found: found[1])
    moved = _project(rays, angles)
    return points if moved is None else moved * scale + centre
