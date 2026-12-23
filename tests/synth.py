"""Testler için yapay Braille görüntüsü üretir (gerçek fotoğrafın yerini tutmaz)."""
import cv2
import numpy as np


def render(lines, pitch=20, angle=0.0, noise=0.0, shading=0, radius=None):
    """lines: her biri nokta kümeleri listesi olan satırlar."""
    radius = radius or int(pitch * 0.3)
    margin = 6 * pitch
    width = int(2 * margin + 2.4 * pitch * max(len(line) for line in lines))
    height = int(2 * margin + 4 * pitch * len(lines))
    image = np.full((height, width), 220, np.float32)
    for row, line in enumerate(lines):
        for k, dots in enumerate(line):
            for dot in dots:
                column, level = divmod(dot - 1, 3)
                x = margin + 2.4 * pitch * k + column * pitch
                y = margin + 4 * pitch * row + level * pitch
                cv2.circle(image, (round(x), round(y)), radius, 60, -1, cv2.LINE_AA)
    if angle:
        matrix = cv2.getRotationMatrix2D((width / 2, height / 2), angle, 1.0)
        # Köşelerdeki yazı kırpılmasın diye tuval döndürülen boyuta büyütülür.
        cos, sin = abs(matrix[0, 0]), abs(matrix[0, 1])
        size = (int(width * cos + height * sin), int(width * sin + height * cos))
        matrix[:, 2] += (size[0] - width) / 2, (size[1] - height) / 2
        image = cv2.warpAffine(image, matrix, size, borderValue=220)
        width = size[0]
    image -= np.linspace(0, shading, width, dtype=np.float32)
    if noise:
        image += np.random.default_rng(0).normal(0, noise, image.shape)
    return np.clip(image, 0, 255).astype(np.uint8)


def emboss(flat, offset=5):
    """Düz nokta görüntüsünü üstten ışık almış kabartmaya benzetir: üstü parlak, altı gölgeli."""
    dots = np.clip(220 - flat.astype(np.float32), 0, None) / 160
    size = (flat.shape[1], flat.shape[0])
    light = cv2.warpAffine(dots, np.float32([[1, 0, 0], [0, 1, -offset]]), size)
    shadow = cv2.warpAffine(dots, np.float32([[1, 0, 0], [0, 1, offset]]), size)
    return np.clip(180 + 70 * light - 70 * shadow, 0, 255).astype(np.uint8)
