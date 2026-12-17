# Değişiklikler

## 1.1.0

1.16.5 – 1.21.x arası Spigot / Paper / Purpur sunucularında çalışır. Eski jar'ı silip yenisini koymanız yeterli; mevcut `config.yml` aynen çalışır.

### Düzeltilen hatalar
- **Veritabanı hiç açılmıyordu.** Jar içindeki SQLite paketi yeniden adlandırıldığı için native kütüphane yüklenemiyor, hiçbir mute kaydedilmiyordu. Artık sunucunun kendi SQLite sürücüsü kullanılıyor (jar 13 MB → ~50 KB).
- **`/muteler gui` açılmıyordu.** `plugin.yml` içinde `api-version` yoktu.
- **"sık sık" yazan oyuncu 1 gün mute yiyordu.** Filtre `ı` ile `i` harfini aynı sayıyordu.
- GUI'de yalnızca ilk sayfa geçişi çalışıyor, sonraki tıklamalar boşa gidiyordu.
- 1.21'de değişen `InventoryView` yüzünden oluşabilecek GUI hatası giderildi.
- İlk mutesi hâlâ devam eden oyuncu geçmişte görünmüyordu; artık "Devam Ediyor" olarak listeleniyor.
- Süresi dolan mute geçmişe iki kez yazılabiliyor, yeni atılan mute yanlışlıkla silinebiliyordu.
- `/mute` çok büyük sürede hata veriyor, `abc10mxyz` gibi bozuk süreleri kabul ediyordu.
- `muteplugin.notify` yetkisi olmayan yetkili, attığı mute için hiçbir yanıt görmüyordu.
- `no-permission` ve `already-muted-replace` mesajları config'den okunmuyordu.
- Aynı ismi kullanmış iki oyuncu varsa `/unmute` yanlış kişiyi seçebiliyordu.
- Türkçe dilli sunucularda tab tamamlama `I/ı/İ/i` harflerinde bozuluyordu.
- Tarih biçimlendirme birden çok thread'den güvensiz kullanılıyordu.
- AI: kullanılan model kaldırıldığı için her istek hata verirdi; `n` harfi içeren kelimeler tanınmıyordu.

### Optimizasyon
- Aktif muteler bellekte tutulur: sohbet ve tab tamamlama veritabanına hiç gitmez.
- Tüm disk işlemleri arka planda, sırayla ve transaction ile yapılır; sunucu thread'i beklemez.
- Yasaklı kelime desenleri her mesajda değil, açılışta bir kez derlenir.
- AI yalnızca yerel filtre bir şey bulamazsa sorulur; API hata verirse bir süre denenmez.

### Yeni ayar
- `ai.model` (varsayılan `claude-haiku-5-5`)
