# Görüntü işleme modülü bağlantısı

Zeynep'in `braille_reader` modülü telefonun içinde çalışıyor (**Ayarlar > Bu telefon**, varsayılan).
Python kodu [Chaquopy](https://chaquo.com/chaquopy/) ile APK'ya gömülür.

    Kamera/galeri -> ImagePreparer -> DeviceRecognizer.kt -> app_bridge.py -> braille_reader

## Modülün yeni sürümünü almak

1. Depodaki `braille_reader/*.py` dosyaları `app/src/main/python/braille_reader/` üzerine kopyalanır.
   Buradaki kopya elle düzeltilmez; değişiklik modülün kendi deposunda yapılır.
2. Köprü testleri çalıştırılır (komut `app/src/test/python/test_app_bridge.py` başında).
3. Uygulama derlenir.

`read_braille(image) -> dict` imzası ve sözlük alanları aynı kaldıkça uygulamada değişiklik gerekmez.

Telefondaki sürümler: Python 3.10, numpy 1.23.3, opencv-python 4.5.1.48. Modülün `requirements.txt` dosyası
OpenCV 4.8+ ister, ancak Android paketi yok; bugünkü kod 4.5 ile çalışıyor. **Yeni kod daha yeni OpenCV
özelliği kullanırsa telefonda çalışmaz.**

### Modülün deposunda henüz olmayan düzeltmeler (0.3.1)

Yeni sürüm kopyalanmadan önce bunlar modülün deposuna da alınmalı, yoksa kaybolur:

- `detect.py`, `merge_duplicates`: aynı noktanın çift bulunan merkezleri birleştirilir. Aksi halde nokta
  aralığı yanlış ölçülüyor ve bütün ızgara bozuluyordu.
- `layout.py`, hücre adımı araması 2,2-2,9 d yerine 2,2-3,3 d: hücre arası geniş yazılar için.
- `layout.py`, `find_top`: yalnız iki nokta sırası dolu satırda dolu sıralar üst iki sıra sayılır
  (a-j harfleri). Önceden bir sıra aşağıda sayılıyordu.

12 AngelinaDataset fotoğrafında toplam hata değişmedi (etiketli alanda kitap %31, el yazısı %4); kazanç
yalnızca yukarıdaki durumlarda.

## Köprünün eklediği davranış

- **Yön:** Güven 0,75 altındaysa sayfa dört yönde okunur, güveni en yüksek olan seçilir.
- **Ret:** Güven 0,40 altındaysa metin gösterilmez, "bulunamadı" denir. Modül Braille olmayan görüntüde de
  `success: true` ve anlamsız metin döndürebiliyor (rastgele görüntüde 0,32).
- Başarılı sonuçta modülün `message` alanı yerine uygulamanın kendi uyarıları söylenir.

Eşikler AngelinaDataset'ten yalnızca 12 fotoğrafla seçildi. 11'inde doğru yön en yüksek güveni aldı
(0,47 ile 0,69), birinde almadı (0,27). Daha çok fotoğrafla yeniden ayarlanmalı.

## Zeynep ile konuşulacaklar

- Gerçek fotoğraflarda güven hep 0,70 altında kaldı; uygulama bu yüzden her gerçek sayfada uyarı verir.
- Işığın üstten geldiği varsayımı: görmeyen kullanıcı ışığın yönünü bilemeyebilir.
- Braille olmayan görüntüyü modülün kendisi reddedebilir mi?

## Diğer seçenek: sunucu

Modül bir bilgisayarda çalıştırılmak istenirse **Ayarlar > Sunucu** seçilir. Modülün hazır bir sunucusu yok;
yazılırsa aşağıdaki sözleşmeye uymalı.
### `POST /recognize`

`multipart/form-data`, tek alan:

| Alan | İçerik |
|---|---|
| `image` | `page.jpg`, `image/jpeg` |

Fotoğraf hakkında bilinmesi gerekenler:

- Uzun kenar en çok 2400 piksel, JPEG kalitesi 92. Küçük noktalar kayboluyorsa
  `ImagePreparer.kt` içinden artırılabilir.
- Uygulama kırpma, kontrast, gri ton gibi hiçbir ön işleme yapmaz.
- EXIF yönü uygulanmıştır. Ancak telefon masaya paralel tutulduğunda yön algılayıcısı güvenilir
  değildir; **sayfa 90 ya da 180 derece dönük gelebilir**. Modül bunu hesaba katmalı.

### Yanıt (HTTP 200, UTF-8 JSON)

```json
{
  "success": true,
  "text": "Merhaba dünya",
  "confidence": 0.94,
  "characters": [
    { "char": "M", "confidence": 0.97 }
  ],
  "message": null
}
```

| Alan | Tür | Zorunlu | Uygulamanın davranışı |
|---|---|---|---|
| `success` | boolean | evet | `false` ise `message` gösterilir ve söylenir |
| `text` | string | başarıda evet | Boşsa "Braille yazı bulunamadı" sayılır |
| `confidence` | 0 ile 1 arası sayı | hayır | 0,70 altında kullanıcı sesli uyarılır |
| `characters` | dizi | hayır | `confidence` 0,60 altındaysa harf işaretlenir |
| `message` | string | hayır | Olduğu gibi gösterilir ve söylenir; Türkçe olmalı |

- `characters` içindeki `char` değerleri yan yana gelince, boşluklar dışında `text` ile **aynı** olmalı. Değilse yanlış harfi işaretlememek için liste yok sayılır.
- 0,60 ve 0,70 eşikleri başlangıç değeridir, ölçüme dayanmaz. Yeri: `BrailleRecognizer.kt`.
- Yazı bulunamaması hata değildir: HTTP 200 ile `success: false` dönülmeli.
- 200-299 dışındaki kodlar "sunucu hata verdi" diye bildirilir.
- Bağlantı için 5, yanıt için 30 saniye beklenir.

### `GET /health`

Ayarlardaki "Bağlantıyı dene" düğmesi içindir. Herhangi bir 2xx yanıt yeterlidir.

### Adres

- Emülatörden bu bilgisayara: `10.0.2.2:8000`
- Gerçek telefondan: aynı Wi-Fi'deki bilgisayarın yerel adresi, ör. `192.168.1.20:8000`.
  Sunucu `0.0.0.0` üzerinde dinlemeli ve Windows güvenlik duvarı izin vermeli.
- `http://` yalnızca debug sürümünde çalışır. Yayın sürümü `https://` ister.

### Modül gelmeden denemek

`araclar/sahte-sunucu.js` bu sözleşmeyi taklit eder. Görüntüyü çözmez, sabit yanıt verir.

```powershell
node araclar/sahte-sunucu.js
```
