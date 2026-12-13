# A55 Performance Diagnostic

Samsung Galaxy A55 için root gerektirmeyen, hafif Android performans teşhis uygulaması.

## Özellikler
- Cihaz modeli, Android sürümü ve işlemci çekirdek sayısı
- Sistem RAM toplamı ve kullanılabilir RAM
- Dahili depolama toplamı ve kullanılabilir alan
- Pil seviyesi, sağlık durumu ve pil sıcaklığı (Android'in sağladığı değerler)
- Android termal durumu (desteklenen sürümlerde)
- Uygulama ekrandayken kare süreleri ve uzun kare sayısı
- Kontrollü 3 saniyelik CPU testi ve test süresince RAM örneklemesi
- 16 MB geçici dosyayla dahili depolama okuma/yazma hızı ve SHA-256 doğrulaması
- Test dosyası otomatik silinir; kişisel dosyalar okunmaz
- İsteğe bağlı JSON raporu paylaşımı

## Sınırlar ve gizlilik
- Root istemez.
- Telefon ayarlarını değiştirmez ve uygulama kapatmaz.
- RAM temizleyici veya CPU hızlandırıcı değildir.
- Android'in erişime izin vermediği sistem bilgileri raporda "erişilemiyor" olarak gösterilir.
- Ölçümler cihazın o andaki durumunu gösterir; tek başına arıza teşhisi değildir.
- Veriler cihazda işlenir. Uygulama ağ izni istemez ve sunucuya veri göndermez.

## Derleme
GitHub Actions, `main` dalına gönderilen her commit için Debug APK oluşturur. APK, başarılı workflow çalışmasının **Artifacts** bölümünden indirilebilir.

Yerel derleme için Android SDK ve Gradle 8.9 gerekir:
```bash
gradle assembleDebug
gradle testDebugUnitTest
```

Paket: `com.egemen.a55diagnostic`
