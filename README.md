# braille-to-speech

Braille yazısını kameradan okuyup Türkçe metne ve sese dönüştürmeyi amaçlayan proje.
Bu depoda şu an **görüntü işleme modülünün ilk prototipi** var; mobil uygulama henüz yok.

## Kurulum ve kullanım

```powershell
pip install -r requirements.txt
python -m braille_reader goruntu.jpg
python -m pytest
```

```python
from braille_reader import read_braille, read_braille_file
```

Çıktı: `success`, `text`, `confidence`, `characters` (`char`, `dots`, `line`, `confidence`), `message`.
`confidence` ölçülmüş bir doğruluk olasılığı değil, noktaların ızgaraya uyumundan hesaplanan sezgisel skordur.

## Nasıl çalışır

1. `detect.py`: düz noktalar leke olarak, kabartma noktalar parlak + gölge çifti olarak bulunur
2. `layout.py`: eğiklik düzeltme, satır ve hücre ızgarasını oturtma
3. `alphabet.py`: hücre desenleri → Türkçe metin (büyük harf, sayı, noktalama, â î û)

Tablo kaynakları: MEB "Görme Engellilere Okuma Yazma Öğretim Kılavuzu" ve liblouis `tr.ctb`.

## Durum ve bilinen sınırlar

**Gerçek görüntülerde henüz kullanılabilir değil.**
[Angelina veri setinin](https://github.com/IlyaOvodov/AngelinaDataset) (CC BY 4.0, Ilya Ovodov)
49 doğrulama görüntüsünde (ayarlar da bunlar üzerinde yapıldığı için sonuçlar iyimser):

| Ölçüt | Sonuç |
|---|---|
| Nokta duyarlılığı | %79 (el yazısı alt kümesinde %99) |
| Hücre hata oranı, yalnız etiketli alanda | %60 (el yazısı alt kümesinde %24) |

"Etiketli alan" ölçümü etiket kutularının dışındaki noktaları atar; gerçek kullanımda bu bilgi yoktur.
Ölçmek için: `python tools/evaluate.py veri/AngelinaDataset-master/books/val.txt`

- En büyük sorun noktaları satır ve hücrelere oturtma adımı.
- Perspektif düzeltme yok; eğiklik 45 dereceden küçük olmalı.
- Kabartma tespiti, sayfada ışığın tek yönden geldiğini varsayar.
- Çok kısa veya seyrek metinde (ör. yalnız "aaaa" ya da "...") ızgara yanlış kestirilebilir.
- Tek yüzlü Braille varsayılır; hece kısaltmaları (kısaltmalı yazı) desteklenmez.
- Türkçe metinle gerçek fotoğraf testi henüz yapılmadı.

## Sonraki adımlar

1. Satır ve hücre ızgarasını iyileştirmek.
2. Türkçe Braille fotoğrafları toplamak.
3. Perspektif düzeltme.
4. Mobil uygulamayla arayüzü kesinleştirmek (ör. REST servisi).
