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

1. `sign.py`: koyu levha üzerindeki açık renk noktalar (kapı levhaları). `plate.py` eğik çekimi
   levhanın kenarlarından ve noktaların dizilişinden düzeltir; aday okumalardan en tutarlısı seçilir
2. `detect.py`: diğer görüntülerde düz noktalar leke, kabartma noktalar parlak + gölge çifti olarak bulunur
3. `perspective.py` + `layout.py`: satırları ayırma, satır bazında eğim ve yatıklık düzeltme, hücre ve sütun atama
4. `alphabet.py`: hücre desenleri → Türkçe metin (büyük harf, sayı, noktalama, â î û)

Tablo kaynakları: MEB "Görme Engellilere Okuma Yazma Öğretim Kılavuzu" ve liblouis `tr.ctb`.

## Durum ve bilinen sınırlar

**Henüz son kullanıcıya hazır değil.**

### Kapı levhaları (gerçek fotoğraf)

Ayar da bu fotoğraflar üzerinde yapıldığı için sonuçlar **iyimserdir**; hiç görülmemiş fotoğraflarla
ayrıca ölçülmelidir. Fotoğraflar kişisel ad içerdiği için depoda yoktur.

| Fotoğraf grubu | Karakter hatası, önce | Karakter hatası, şimdi |
|---|---|---|
| İlk set (yakın çekim) | %79–84 | %3–8 |
| İkinci set, 27 fotoğraf (çoğu çok yandan) | %43 | %13 |

- Karşılaştırma basılı yazıyla yapılır. Bazı levhalarda kabartma yazı basılı yazıdan **farklıdır**
  (yanlış bölüm veya soyad). Kabartmanın gerçek içeriğine göre ikinci setin hatası %9'dur.
- İncelenen levhaların kabartmasında Türkçe harf kullanılmamıştır (ö yerine o, ş yerine s).
- Çok yandan, uzaktan veya yansımalı çekimlerde bazı satırlar hâlâ okunamaz.

### Kitap ve el yazısı sayfaları

[Angelina veri setinin](https://github.com/IlyaOvodov/AngelinaDataset) (CC BY 4.0, Ilya Ovodov)
49 doğrulama görüntüsünde (bunlar üzerinde de ayar yapıldı):

| Ölçüt | Sonuç |
|---|---|
| Nokta duyarlılığı | %97 |
| Hücre hata oranı, yalnız etiketli alanda | %23 (el yazısı alt kümesinde %4) |
| Hücre hata oranı, tüm sayfada | %54 |
| Süre | görüntü başına ortalama 1–1,5 s (bu bilgisayarda) |

"Etiketli alan" ölçümü etiket kutularının dışındaki noktaları atar; gerçek kullanımda bu bilgi yoktur.
Ölçmek için:
`python tools/evaluate.py veri/AngelinaDataset-master/books/val.txt veri/AngelinaDataset-master/handwritten/val.txt`

### Diğer sınırlar

- Kabartma sayfalarda ışığın görüntünün **üstünden** geldiği varsayılır.
- Eğiklik 45 dereceden küçük olmalı.
- Çok kısa veya seyrek metinde ızgara yanlış kestirilebilir.
- Çift yüzlü sayfalarda arka yüz noktaları karışabilir; kısaltmalı yazı desteklenmez.
- Levha okuma süresi telefonda henüz ölçülmedi (bilgisayarda yaklaşık 0,5 s).

## Sonraki adımlar

1. Ayarda kullanılmamış levha fotoğraflarıyla başarıyı ölçmek.
2. Mobil cihazda süreyi ve güven eşiğini denemek.
3. Kitap sayfalarında satır ve hücre hatalarını azaltmak; ışık yönünü otomatik doğrulamak.
