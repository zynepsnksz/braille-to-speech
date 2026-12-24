# Braille Okuyucu: mobil uygulama

Braille sayfanın fotoğrafını çeker, Zeynep'in görüntü işleme modülüyle telefonun içinde okur, Türkçe
metni gösterir ve seslendirir. İnternet gerekmez. Kotlin ve Jetpack Compose ile yazıldı. En düşük Android 9 (API 28).

> **Okuma henüz son kullanıcıya hazır değil.** Yapay Braille sayfaları doğru okunuyor. Gerçek fotoğraflarda
> modülün kendi ölçümünde hücre hata oranı tüm sayfada %54 (yalnız etiketli alanda %23); gerçek Türkçe
> Braille fotoğrafıyla henüz denenmedi. Bağlantının ayrıntıları: [docs/ENTEGRASYON.md](docs/ENTEGRASYON.md)

## Çalıştırma

Derlemek için bilgisayarda **Python 3.10** kurulu olmalı (`winget install Python.Python.3.10`). İlk derleme
OpenCV ve numpy'nin Android paketlerini indirir.

Android Studio'da **File > Open** ile bu klasörü (`mobil-uygulama`) açın, eşitleme bitince Run'a basın.

Komut satırından:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`

## Kullanım

- Ekranın altındaki büyük düğme ya da **ses kısma tuşu** fotoğraf çeker.
- Metin otomatik okunur, okunan kelime sarı işaretlenir. Emin olunamayan harfler altı çizili gösterilir.
- Durum ve hatalar sesli söylenir. TalkBack açıkken bunları TalkBack okur, uygulama ayrıca konuşmaz;
  metin için "Sesli oku" düğmesi kullanılır.
- Işık sayfanın **üst kenarından** gelmeli; modül kabartmayı buna göre ayırt eder.
- Kamera olmadan denemek için `araclar/ornek-braille-sayfa.jpg` telefona atılıp **Galeriden seç** ile açılır.

## Yapı

| Yer (`app/src/main/java/com/brailleokuyucu/app/`) | Görevi |
|---|---|
| `recognition/` | Modülle tek sınır: arayüz, telefondaki modül, REST istemcisi, örnek mod, JSON okuma |
| `image/` | Fotoğrafı döndürme ve küçültme |
| `speech/` | Türkçe seslendirme, kelime takibi, kaldığı yerden devam |
| `ui/` | Kamera, sonuç ve ayar ekranları |
| `MainViewModel.kt` | Ekran akışı |
| `Messages.kt` | Gösterilen ve söylenen bütün cümleler |

| Yer (`app/src/main/python/`) | Görevi |
|---|---|
| `braille_reader/` | Zeynep'in modülünün kopyası; henüz depoda olmayan üç düzeltme içerir (`docs/ENTEGRASYON.md`) |
| `app_bridge.py` | Uygulama ile modül arasındaki köprü |

Yazı tipi: Atkinson Hyperlegible Next (Braille Institute, OFL; lisans `docs/` içinde).
