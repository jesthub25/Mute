# MutePlugin

Minecraft sunucuları için mute yönetimi: süreli mute, otomatik küfür filtresi, sayfalı geçmiş GUI'si ve isteğe bağlı Claude AI denetimi.

**Uyumluluk:** Spigot / Paper / Purpur 1.16.5 – 1.21.x, Java 8 ve üzeri

## Kurulum

1. [Releases](../../releases/latest) sayfasından `MutePlugin-x.y.z.jar` dosyasını indirin.
2. `plugins` klasörüne koyup sunucuyu yeniden başlatın.
3. Ayarlar: `plugins/MutePlugin/config.yml` (değişiklikler yeniden başlatınca geçerli olur).

## Komutlar

| Komut | Açıklama | Yetki |
|---|---|---|
| `/mute <oyuncu> <süre> <sebep>` | Çevrimiçi oyuncuyu susturur (`30s`, `10m`, `2h`, `1d12h`) | `muteplugin.mute` |
| `/unmute <oyuncu>` | Muteyi kaldırır (oyuncu çevrimdışı olabilir) | `muteplugin.unmute` |
| `/mutesebep <oyuncu>` | Aktif mutenin ayrıntılarını gösterir | `muteplugin.sebep` |
| `/muteler gui <oyuncu>` | Mute geçmişini GUI ile gösterir | `muteplugin.gecmis` |

Diğer yetkiler: `muteplugin.notify` (bildirimleri görür), `muteplugin.bypass` (mute sisteminden muaf), `muteplugin.admin` (hepsi). Tümü varsayılan olarak OP'lerdedir.

## Derleme

```
mvn package
```

JDK 17 veya üzeri gerekir; jar `target/` içinde oluşur. Her push'ta GitHub Actions birim testlerini çalıştırır ve plugini 1.16.5 – 1.21.11 arası gerçek sunucularda botlarla dener. GitHub'da `v1.1.0` gibi bir etiketle release açıldığında, testler geçerse jar ve sürüm notları otomatik eklenir.
