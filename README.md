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

1. `detect.py`: gri ton, aydınlatma düzeltme, eşikleme, kontur süzme → nokta merkezleri
2. `layout.py`: eğiklik düzeltme, satır ve hücre ızgarasını oturtma
3. `alphabet.py`: hücre desenleri → Türkçe metin (büyük harf, sayı, noktalama, â î û)

Tablo kaynakları: MEB "Görme Engellilere Okuma Yazma Öğretim Kılavuzu" ve liblouis `tr.ctb`.

## Durum ve bilinen sınırlar

Yalnızca **yapay olarak üretilmiş, düz yuvarlak noktalı** görüntülerle denendi.
Gerçek fotoğraflarla doğruluk ölçülmedi.

- Kabartma görünümünü taklit eden (yarı parlak, yarı gölgeli) denemede okuma **başarısız** oldu,
  üstelik güven skoru yüksek kaldı. Sıradaki en önemli iş bu.
- Perspektif düzeltme yok: hafif bozulma okunuyor, belirgin bozulmada metin yanlış çıkıyor.
- Eğiklik 45 dereceden küçük olmalı.
- Çok kısa veya seyrek metinde (ör. yalnız "aaaa" ya da "...") ızgara yanlış kestirilebilir.
- Tek yüzlü Braille varsayılır; hece kısaltmaları (kısaltmalı yazı) desteklenmez.

## Sonraki adımlar

1. Gerçek Braille fotoğrafları toplayıp doğru metinleriyle kaydetmek (geliştirme / test ayrı).
2. Kabartma noktalar için ışık-gölge çiftlerini birleştirmek.
3. Perspektif düzeltme.
4. Mobil uygulamayla arayüzü kesinleştirmek (ör. REST servisi).
