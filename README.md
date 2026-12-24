# braille-to-speech

Braille yazısını kameradan okuyup Türkçe metne ve sese dönüştürmeyi amaçlayan proje.
Depoda görüntü işleme modülünün ilk prototipi ve [Android uygulaması](mobil-uygulama/README.md) var.
Uygulama modülün bir kopyasını kullanır; güncelleme adımları
[entegrasyon notlarında](mobil-uygulama/docs/ENTEGRASYON.md).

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
2. `perspective.py` + `layout.py`: perspektif düzeltme, satırları ayırma, satır bazında eğim düzeltme, hücre ve sütun atama
3. `alphabet.py`: hücre desenleri → Türkçe metin (büyük harf, sayı, noktalama, â î û)

Tablo kaynakları: MEB "Görme Engellilere Okuma Yazma Öğretim Kılavuzu" ve liblouis `tr.ctb`.

## Durum ve bilinen sınırlar

**Henüz son kullanıcıya hazır değil.**
[Angelina veri setinin](https://github.com/IlyaOvodov/AngelinaDataset) (CC BY 4.0, Ilya Ovodov)
49 doğrulama görüntüsünde (ayarlar da bunlar üzerinde yapıldığı için sonuçlar iyimser):

| Ölçüt | Sonuç |
|---|---|
| Nokta duyarlılığı | %97 |
| Hücre hata oranı, yalnız etiketli alanda | %23 (el yazısı alt kümesinde %4) |
| Hücre hata oranı, tüm sayfada | %54 |
| Süre | görüntü başına ortalama 2,4 s (bu bilgisayarda) |

"Etiketli alan" ölçümü etiket kutularının dışındaki noktaları atar; gerçek kullanımda bu bilgi yoktur.
Tüm sayfa sayısı, etiketlenmemiş bölgelerden okunan hücreleri de hata sayar.
Ölçmek için: `python tools/evaluate.py veri/AngelinaDataset-master/books/val.txt`

- Kabartmada ışığın görüntünün **üstünden** geldiği varsayılır (noktaların üst yanı parlak).
  Ters tutulan veya alttan aydınlatılan fotoğraf yanlış okunur.
- Eğiklik 45 dereceden küçük olmalı.
- Perspektif düzeltme (`perspective.py`) yapay eğik sayfalarda işe yarıyor; gerçek görüntülerde
  ölçülebilir bir kazanç sağlamadı. Gerçek eğik fotoğraflarla henüz sınanmadı.
- Çok kısa veya seyrek metinde (ör. yalnız "aaaa" ya da "...") ızgara yanlış kestirilebilir.
- Çift yüzlü sayfalarda arka yüz noktaları bir miktar karışabilir; kısaltmalı yazı desteklenmez.
- Türkçe metinle gerçek fotoğraf testi henüz yapılmadı.

## Sonraki adımlar

1. Kitap sayfalarında satır ve hücre hatalarını azaltmak; ışık yönünü otomatik doğrulamak.
2. Türkçe Braille fotoğrafları toplamak.
3. Gerçek eğik fotoğraflarla perspektif testi ve hızlandırma.
4. Mobil uygulamayla arayüzü kesinleştirmek (ör. REST servisi).
