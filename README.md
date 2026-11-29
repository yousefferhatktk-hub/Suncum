# Sunucu Paneli

Ubuntu sunucularını Windows'tan SSH ile yöneten masaüstü programı.

Bu depo programın sürümlerini yayınlamak için kullanılır. Program açılışta ve 6 saatte bir
`surum.json` dosyasına bakar; yeni sürüm varsa `surumler/` klasöründeki kurulum dosyasını
indirir, SHA-256 özetini doğrular ve kendini günceller.

## Kurulum

`surumler/` klasöründeki en yeni `SunucuPanel-Kurulum-X.Y.Z.exe` dosyasını indirip çalıştırın.
