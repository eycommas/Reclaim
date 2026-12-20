<p align="center">
  <img src="docs/lucidroid-icon.png" width="128" alt="LUCIDroid" />
</p>

<h1 align="center">LUCIDroid</h1>

<p align="center">
  Telefonunu sen kullan, o seni kullanmasın.<br/>
  <a href="https://github.com/eycommas/DetoxDroid/releases/latest">Son sürümü indir</a>
</p>

LUCIDroid, açık kaynaklı dijital detoks uygulaması
[DetoxDroid](https://github.com/flxapps/DetoxDroid)'in bir fork'u. Uygulamaların dikkat çeken,
manipülatif özelliklerini söker ve sakin bir telefonu varsayılan hâle getirir: daha az renk, daha
az bildirim, daha az dikkat dağıtan uygulama. Bir zamanlayıcı başlatıp onu bozmamaya çalışmak yerine
detoks hep açıktır. İhtiyacın olduğunda bilinçli olarak duraklatırsın, süre bitince kendiliğinden
geri döner.

## DetoxDroid'den farkı

**Shizuku ile uygulama gizleme.** DetoxDroid kilitlenen bir uygulamayı ya engelleme ekranının
arkasına koyar, ya Shizuku ile askıya alıp başlatıcıda griye çevirir, ya da device owner yetkisiyle
tamamen gizler. Device owner için telefondaki bütün hesapları silmek ve bilgisayardan adb komutu
vermek gerekir. LUCIDroid dördüncü bir mod ekler: **Hide (Shizuku)**. Kilit devreye girdiğinde
uygulama `pm disable-user` ile başlatıcıdan tamamen kaybolur. Duraklattığında, kural bittiğinde ya
da modu değiştirdiğinde `pm enable` ile verileri olduğu gibi geri gelir. Hesap silmek, bilgisayar
ya da device owner gerekmez, Shizuku yeterli.

Güvenlik için:

- Gizlenen uygulamaların listesi komut çalışmadan önce kaydedilir. Shizuku o anda kapalıysa geri
  açma her 15 dakikada bir yeniden denenir.
- Başlatıcılar, kullanılan klavye, varsayılan telefon ve SMS uygulaması, Ayarlar, Sistem Arayüzü ve
  Shizuku hiçbir zaman gizlenmez. Bunlar giderse telefondan geri dönüş yolu kalmaz.
- Senin elle devre dışı bıraktığın uygulamalara dokunulmaz, geri açılırken de açılmazlar.
- Shizuku çalışmıyorsa (örneğin yeniden başlatmadan sonra) kilit, engelleme ekranına geçer.
- Bir sorun çıkarsa uygulama her zaman elle geri açılabilir: `pm enable <paket.adı>`.

Gizlenen bir uygulama geri geldiğinde ana ekrandaki yeri ve widget'ları sıfırlanabilir. Bu,
`disable-user` yönteminin doğasından gelir (Amarok ve Hail'de de aynıdır).

## Özellikler

1. **Uygulamaları sıkıcı yap:** Seçtiğin uygulamalar gri, karartılmış ve bulanık görünür. İstisna
   koyduğun uygulamalar renkli kalır.
2. **Varsayılan Rahatsız Etmeyin:** LUCIDroid çalıştığı sürece açık kalır.
3. **Sonsuz kaydırmayı kır:** Uzun kaydırma oturumlarını fark eder, böler ve o akışı bir süre kilitler.
4. **Uygulamaları kilitle:** Açılmadan önce bekletme, engelleme ekranı, askıya alma, Shizuku ile
   gizleme ya da device owner ile gizleme. Günlük süre bütçesi ve zamanlama ile.
5. **Duraklatma düğmesi:** Hızlı Ayarlar, asistan ya da donanım tuşundan. Kendiliğinden devam eder,
   iki duraklatma arasında en az bir süre bırakır.
6. **Acil fren:** Kaydığını fark ettiğin an için. Belirli bir süre boyunca çıkış yollarını kapatır.
7. **Taahhüt şifresi:** Seçili ayarları bir parolanın arkasına kilitler.
8. **Minimal başlatıcı ve ekran süresi widget'ları**

## Kurulum

1. [Releases](https://github.com/eycommas/DetoxDroid/releases/latest) sayfasından son APK'yı indir.
2. Telefonunda resmi DetoxDroid kuruluysa önce ayarlarını dışa aktar, kilit modunu "Engelle"ye
   çevir (askıya alınmış uygulamalar serbest kalsın), sonra kaldır. İki uygulama aynı paket adını
   kullanır ama farklı anahtarlarla imzalanmıştır, yan yana kurulamazlar.
3. APK'yı kur, istendiğinde erişilebilirlik hizmetine izin ver.
4. Gerçek gri ekran ve Shizuku ile gizleme için uygulamanın içindeki Shizuku kurulum sihirbazını
   izle. Bilgisayar gerekmez, kablosuz hata ayıklama yeterli. Shizuku her yeniden başlatmadan sonra
   tekrar başlatılmalıdır.

Sonraki sürümler aynı anahtarla imzalanır ve üzerine kurulur. APK'yı yalnızca bu deponun Releases
sayfasından indir: imza anahtarı depoda açıkça durduğu için başka bir yerden gelen "güncelleme"ye
güvenme.

## Derleme

Depoya `master` dalına yapılan her push, GitHub Actions ile `fossDebug` APK'sını derler ve yeni bir
release olarak yayımlar. Yerel olarak:

```
./gradlew assembleFossDebug
```

## Lisans ve teşekkür

LUCIDroid, [flxapps](https://github.com/flxapps) tarafından geliştirilen
[DetoxDroid](https://github.com/flxapps/DetoxDroid) üzerine kuruludur ve aynı
[GPL-3.0](LICENSE) lisansıyla dağıtılır. Uygulamanın neredeyse tamamı onun emeğidir. DetoxDroid
işine yarıyorsa orijinal projeyi [desteklemeyi](https://ko-fi.com/flxapps) düşün. Shizuku ile
gizleme yöntemi [Amarok](https://github.com/deltazefiro/Amarok-Hider) ve
[Hail](https://github.com/aistra0528/Hail)'den esinlenmiştir.

Bu fork'taki hatalar için orijinal projeye değil, bu depoya
[issue](https://github.com/eycommas/DetoxDroid/issues) aç.
