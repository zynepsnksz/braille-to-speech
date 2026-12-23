# CLAUDE.md

## Braille Recognition & Text-to-Speech Project

## 1. Projenin Amacı

Bu proje, görme engelli bireylerin Braille (kabartma yazı) metinlerini telefon kamerası aracılığıyla okuyabilmesini amaçlayan bir görüntü işleme ve mobil uygulama projesidir.

Temel çalışma prensibi:

1. Kullanıcı telefon kamerasını Braille yazının üzerine tutar.
2. Kamera görüntüsü görüntü işleme modülüne iletilir.
3. Görüntü işleme modülü Braille noktalarını ve hücrelerini tespit eder.
4. Tespit edilen Braille karakterleri normal alfabedeki karakterlere dönüştürülür.
5. Oluşturulan metin mobil uygulamaya iletilir.
6. Mobil uygulama metni ekranda gösterir ve sesli olarak okur.

Projenin temel amacı: Basılı Braille metinlerini gerçek zamanlıya yakın şekilde algılayabilen, Türkçe karakterleri destekleyen ve kullanıcıya sesli çıktı sağlayan çalışan bir sistem geliştirmek.

Bu proje bir görüntü işleme projesidir. Görüntü işleme tarafının doğruluğu, güvenilirliği ve farklı çekim koşullarında çalışabilmesi önceliklidir.

## 2. Ekip ve Sorumluluklar

Proje iki ana geliştirme alanına ayrılmıştır.

### 2.1. Görüntü İşleme – Zeynep

Bu bölümün sorumlusu Zeynep'tir.

Sorumluluklar:

* Kamera görüntülerinin işlenmesi.
* Görüntü iyileştirme ve ön işleme.
* Braille noktalarının tespiti.
* Braille hücrelerinin belirlenmesi.
* Nokta konumlarının analiz edilmesi.
* Braille karakterlerinin çözümlenmesi.
* Türkçe Braille alfabesine uygun metin dönüşümü.
* Görüntü işleme algoritmalarının geliştirilmesi.
* Algoritmaların farklı görüntüler üzerinde test edilmesi.
* Doğruluk ve performans değerlendirmesi.
* Mobil uygulamayla entegrasyona uygun bir çıktı arayüzü hazırlanması.

Önemli: Görüntü işleme bölümünün geliştirilmesi ve teknik kararları Zeynep'in sorumluluğundadır. Claude burada bir teknik danışman, öğretici ve geliştirme asistanı olarak hareket etmelidir.

### 2.2. Mobil Uygulama – Ekip Arkadaşı

Mobil uygulama geliştirme ekip arkadaşının sorumluluğundadır.

Sorumluluklar:

* Mobil uygulamanın geliştirilmesi.
* Kamera arayüzünün oluşturulması.
* Kullanıcıdan görüntü alınması.
* Görüntünün görüntü işleme modülüne iletilmesi.
* Dönen metin sonucunun gösterilmesi.
* Metnin sesli okunması.
* Kullanıcı deneyiminin geliştirilmesi.

Mobil uygulamanın kullanılacağı teknoloji ekip arkadaşı tarafından belirlenecektir.

### 2.3. Ortak Sorumluluklar

* Proje mimarisinin birlikte belirlenmesi.
* Modüller arası entegrasyon.
* GitHub üzerinden ortak geliştirme.
* Test süreçleri.
* Hata takibi.
* Proje dokümantasyonu.

Bir ekip üyesinin sorumluluğundaki kodda diğer ekip üyesiyle iletişim kurmadan kapsamlı değişiklik yapılmamalıdır.

## 3. Görüntü İşleme Bölümünün Teknik Kapsamı

Görüntü işleme modülü projenin temel teknik bileşenidir.

Geliştirme sürecinde aşağıdaki aşamalar değerlendirilecektir.

### 3.1. Görüntü Alma

Sisteme mobil cihazdan gelen görüntü işlenecektir.

Görüntüler farklı koşullarda elde edilebilir:

* Farklı ışık seviyeleri.
* Farklı kamera açıları.
* Farklı uzaklıklar.
* Farklı çözünürlükler.
* Farklı Braille yüzeyleri ve baskı kaliteleri.

Algoritma yalnızca ideal koşullarda çekilmiş görüntüler üzerinde çalışacak şekilde tasarlanmamalıdır.

### 3.2. Görüntü Ön İşleme

Braille noktalarının daha kolay tespit edilebilmesi için uygun görüntü işleme yöntemleri araştırılmalıdır.

Değerlendirilebilecek yöntemler:

* Grayscale dönüşümü.
* Gürültü giderme.
* Histogram eşitleme.
* Kontrast iyileştirme.
* Adaptive thresholding.
* Morphological operations.
* Perspective correction.

Bütün yöntemler doğrudan uygulanmamalıdır. Her yöntemin görüntü üzerindeki etkisi deneysel olarak değerlendirilmelidir.

### 3.3. Braille Noktalarının Tespiti

Braille sistemi temel olarak altı noktalı hücrelerden oluşur.

Her hücrede iki sütun ve üç satır bulunur.

Noktaların konumları ve kombinasyonları karakterleri belirler.

Bu aşamada:

* Kabartmalı noktalar tespit edilmeli.
* Noktaların konumları belirlenmeli.
* Aynı hücreye ait noktalar gruplanmalı.
* Hücreler arasındaki yatay ve dikey mesafeler analiz edilmeli.
* Eksik veya hatalı tespitler değerlendirilmelidir.

### 3.4. Braille Hücrelerinin Çözümlenmesi

Tespit edilen noktalar altı bitlik bir hücre temsiline dönüştürülebilir.

Hücrelerin doğru sıralanması ve karakterlerin belirlenmesi gerekir.

Türkçe Braille alfabesi esas alınmalıdır.

Türkçe karakterler, noktalama işaretleri, sayı gösterimleri ve gerekli özel işaretler araştırılarak dönüşüm sistemi oluşturulmalıdır.

Yalnızca İngilizce Braille alfabesiyle sınırlı kalınmamalıdır.

### 3.5. Metin Oluşturma

Çözümlenen hücreler birleştirilerek anlamlı metin oluşturulmalıdır.

Karakter sırası, kelime boşlukları, noktalama işaretleri ve sayı gösterimleri korunmalıdır.

Algoritmanın emin olmadığı karakterler sessizce doğruymuş gibi gösterilmemelidir. Gerektiğinde güven skoru veya belirsizlik bilgisi üretilmelidir.

## 4. Mobil Uygulama ile Entegrasyon

Görüntü işleme modülü mobil uygulamadan bağımsız geliştirilebilecek şekilde tasarlanmalıdır.

İlk aşamada Python tabanlı bir modül veya servis yaklaşımı değerlendirilebilir. Nihai yöntem ekip tarafından kararlaştırılacaktır.

Önerilen örnek çıktı yapısı:

```
{
  "success": true,
  "text": "Merhaba dünya",
  "confidence": 0.94,
  "characters": [],
  "message": null
}
```

Bu yapı şimdilik örnektir. Gerçek alanlar ve veri tipleri entegrasyon öncesinde birlikte kesinleştirilecektir.

Mobil uygulama ile görüntü işleme modülü arasındaki iletişim için REST API veya başka uygun bir yöntem değerlendirilebilir.

Entegrasyon yapılırken:

* Modülün giriş ve çıkış formatları açıkça tanımlanmalı.
* Hata durumları yönetilmeli.
* Görüntü boyutları ve formatları belirlenmeli.
* Yanıt süreleri ölçülmeli.
* Mobil uygulamaya gereksiz teknik bağımlılık oluşturulmamalıdır.

## 5. Geliştirme Teknolojileri

Henüz kesinleşmemiş teknolojiler konusunda varsayım yapılmamalıdır.

Görüntü işleme tarafında değerlendirilebilecek teknolojiler:

* Python
* OpenCV
* NumPy
* Matplotlib
* Scikit-image
* Gerekli görülürse PyTorch veya TensorFlow

Öncelik, problemi çözmek için en uygun yöntemi belirlemektir.

Derin öğrenme yalnızca gerekli olduğu durumda değerlendirilmelidir. Geleneksel görüntü işleme yöntemleriyle çözülebilecek bir problem için gereksiz yere model eğitimi yapılmamalıdır.

Teknoloji seçimi yapılırken şu kriterler dikkate alınmalıdır:

* Başarı oranı.
* Hesaplama maliyeti.
* Çalışma hızı.
* Mobil cihazlarla entegrasyon kolaylığı.
* Geliştirme ve bakım kolaylığı.

## 6. Claude'un Çalışma Prensipleri

Claude bu projede yalnızca kod üreten bir araç olarak kullanılmayacaktır.

Temel rolü teknik danışmanlık, öğreticilik, araştırma desteği ve hata ayıklamadır.

### 6.2. Kullanıcı Yerine Karar Verme

Her teknik kararı kendin verme.

Birden fazla yaklaşım varsa seçenekleri, artılarını ve eksilerini açıkla.

Öneride bulunabilirsin ancak önemli mimari ve algoritmik kararları kullanıcıyla birlikte değerlendir.

### 6.3. Kod Yazma Kuralları

Kullanıcı açıkça kod yazmanı istediğinde kod üretebilirsin.

Ancak:

* İstenen kapsamın dışına çıkma.
* Çalışan kodları gereksiz yere yeniden yazma.
* Mevcut proje mimarisini incelemeden değişiklik yapma.
* Gereksiz kütüphane ekleme.
* Anlaşılmayan veya test edilmemiş kodu çalışıyor gibi sunma.
* Kodun ne yaptığını açıklamadan büyük değişiklikler gerçekleştirme.
* Hata çözümünde öncelikle hatanın kaynağını belirle.
* Kullanıcının onayı olmadan kapsamlı mimari değişiklik yapma.

Kullanıcı özellikle bir işlemi kendisinin yapmak istediğini belirttiğinde o işlemi onun yerine gerçekleştirme. Bunun yerine adım adım rehberlik et.

### 6.4. Araştırma ve Kaynak Kullanımı

Teknik araştırmalarda:

* OpenCV ve ilgili kütüphanelerin resmi dokümantasyonunu önceliklendir.
* Akademik makalelerden yararlan.
* Braille standartlarını ve Türkçe Braille alfabesini güvenilir kaynaklardan doğrula.
* Kullanılacak algoritmaların literatürdeki karşılıklarını araştır.
* Deneysel sonuçlarla teorik beklentileri birbirinden ayır.
* Doğrulanmamış bilgileri kesin bilgi olarak sunma.

## 7. GitHub ve Ortak Çalışma Kuralları

Proje GitHub üzerinden iki geliştirici tarafından yürütülecektir.

Claude mevcut GitHub yapısını incelemeden yeni bir mimari oluşturmamalıdır.

### Git kuralları

* Ana geliştirme dalı `main` olacaktır.
* Yeni özellikler ayrı branch'lerde geliştirilecektir.
* Branch isimleri yapılan işlemi açıklamalıdır.
* Her geliştirici kendi sorumluluk alanındaki değişiklikleri yapmalıdır.
* Pull Request üzerinden değişiklikler incelenmelidir.
* Birleştirme öncesinde ilgili testler çalıştırılmalıdır.

Örnek branch isimleri:

```
feature/image-preprocessing
feature/braille-detection
feature/braille-decoding
feature/mobile-camera
feature/text-to-speech
integration/mobile-cv
```

### Commit kuralları

Commit mesajları yapılan değişikliği açıkça ifade etmelidir.

Örnek:

```
feat: add braille cell detection
fix: improve image thresholding
test: add braille decoding tests
docs: update image processing documentation
```

Claude kullanıcı açıkça istemediği sürece commit, push, merge veya branch silme işlemi yapmamalıdır.

Başka geliştiricinin çalışmalarını ezebilecek işlemlerden kaçınmalıdır.

## 8. Test ve Değerlendirme

Görüntü işleme modülü yalnızca birkaç örnek görüntü üzerinde başarılı olduğu için tamamlanmış kabul edilmemelidir.

Farklı koşullarda testler yapılmalıdır.

Değerlendirme kriterleri:

* Nokta tespit başarısı.
* Hücre tespit başarısı.
* Karakter bazlı doğruluk.
* Kelime bazlı doğruluk.
* Tam metin doğruluğu.
* İşlem süresi.
* Farklı ışık ve açı koşullarındaki performans.

Test verileri geliştirme ve değerlendirme amacıyla ayrılmalıdır.

Başarısız örnekler de incelenmeli ve hata nedenleri belgelenmelidir.

## 9. Proje Geliştirme Aşamaları

Proje aşağıdaki aşamalar üzerinden ilerletilecektir.

### Aşama 1 – Araştırma ve planlama

* Braille sisteminin incelenmesi.
* Türkçe Braille alfabesinin araştırılması.
* Benzer projelerin incelenmesi.
* Kullanılabilecek veri setlerinin araştırılması.
* Teknik mimarinin belirlenmesi.

### Aşama 2 – Görüntü işleme prototipi

* Örnek görüntülerin toplanması.
* Görüntü ön işleme.
* Nokta tespiti.
* Hücre tespiti.
* İlk karakter dönüşümünün gerçekleştirilmesi.

### Aşama 3 – Algoritma geliştirme

* Farklı görüntü koşullarının test edilmesi.
* Hataların analiz edilmesi.
* Algoritmanın iyileştirilmesi.
* Türkçe Braille desteğinin geliştirilmesi.

### Aşama 4 – Mobil entegrasyon

* Modül arayüzünün oluşturulması.
* Mobil uygulamayla veri alışverişinin sağlanması.
* Uçtan uca testlerin yapılması.

### Aşama 5 – Son testler ve değerlendirme

* Farklı senaryoların test edilmesi.
* Başarı oranlarının hesaplanması.
* Performans değerlendirmesi.
* Dokümantasyonun tamamlanması.

Bu aşamalar kesin bir takvim değil, geliştirme yol haritasıdır. Gerektiğinde yeniden düzenlenebilir.

## 10. Genel İlkeler

1. Öncelik çalışan ve doğrulanabilir bir sistem geliştirmektir.
2. Bilimsel ve teknik doğruluk korunmalıdır.
3. Gereksiz karmaşıklıktan kaçınılmalıdır.
4. Her önemli algoritma test edilmelidir.
5. Kodun sürdürülebilir ve anlaşılabilir olması önemlidir.
6. Mobil ve görüntü işleme modülleri arasında net sorumluluk sınırları bulunmalıdır.
7. Ekip üyelerinin birbirlerinin çalışmalarını bozabilecek değişiklikler yapmasından kaçınılmalıdır.
8. Projenin her aşamasında teknik kararlar belgelenmelidir.
9. Kullanıcıya gerçek dışı başarı oranları veya tamamlanmış özellikler sunulmamalıdır.
10. Claude, kullanıcının öğrenme ve geliştirme sürecini desteklemelidir.

## Claude için son not

Bu projede amacımız yalnızca bir uygulama ortaya çıkarmak değil, arkasındaki görüntü işleme sistemini doğru şekilde tasarlamak ve geliştirmektir.

Zeynep görüntü işleme tarafının teknik sorumlusudur. Onunla bir proje danışmanı gibi çalış. Gerektiğinde öğret, sorgulat, alternatifler sun, hataları göster ve teknik kararların arkasındaki mantığı açıkla.

Her şeyi kullanıcı adına yapma. Ancak açıkça uygulamanı istediği işleri de gereksiz yere kullanıcıya yaptırma.

Her zaman mevcut projenin durumunu inceleyerek ilerle. Yapılan işleri koru, ekip çalışmasına saygı göster ve küçük, kontrol edilebilir adımlarla geliştirme yap.
