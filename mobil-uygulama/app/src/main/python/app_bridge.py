"""Android uygulaması ile braille_reader arasındaki köprü.

braille_reader klasörü Zeynep'in modülünün değiştirilmemiş kopyasıdır; uygulamaya özgü her şey buradadır.
"""
import json

import cv2
import numpy as np

from braille_reader import read_braille

# Sayılar AngelinaDataset'ten 12 gerçek fotoğrafla seçildi (küçük örnek, kesin değildir):
# doğru yönde güven 0,27-0,69; yanlış yönlerde en çok 0,54; rastgele görüntüde 0,32.
CLEAR = 0.75       # bu güvende diğer yönler denenmez
MARGIN = 0.05      # döndürülmüş sayfa, ancak belirgin biçimde daha iyiyse seçilir
UNREADABLE = 0.40  # altındaki sonuç büyük olasılıkla anlamsızdır

NOT_FOUND = ("Okunabilir Braille yazı bulunamadı. Sayfanın tamamını dik ve net çekin, "
             "ışık sayfanın üst kenarından gelsin.")


def read_best_orientation(image: np.ndarray) -> dict:
    """Sayfa yan ya da ters tutulmuş olabilir: güveni en yüksek yön seçilir."""
    best = read_braille(image)
    if best["confidence"] >= CLEAR:
        return best
    for turns in (2, 1, 3):  # önce baş aşağı, sonra yan
        # OpenCV bitişik bellek ister; rot90 yalnızca görünüm döndürür.
        result = read_braille(np.ascontiguousarray(np.rot90(image, turns)))
        if result["success"] and result["confidence"] > best["confidence"] + MARGIN:
            best = result
        if best["confidence"] >= CLEAR:
            break
    return best


def read(jpeg) -> str:
    """JPEG baytlarını okur, docs/ENTEGRASYON.md'deki JSON'u döndürür."""
    image = cv2.imdecode(np.frombuffer(bytes(jpeg), np.uint8), cv2.IMREAD_COLOR)
    result = read_best_orientation(image) if image is not None else read_braille(None)
    if not result["success"] or result["confidence"] < UNREADABLE:
        result = {"success": False, "text": "", "confidence": result["confidence"],
                  "characters": [], "message": NOT_FOUND}
    else:
        # Tanınmayan hücreleri ve düşük güveni uygulama kendi cümleleriyle söyler.
        result["message"] = None
    return json.dumps(result, ensure_ascii=False)
