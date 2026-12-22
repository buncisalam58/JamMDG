# JWS Digital Masjid

## Struktur
- `.github/workflows/build-apk.yml` : build APK otomatis
- `app/src/main/java/id/jws/masjid/` : MainActivity (layar, boot, mati malam), Server (web server, jadwal)
- `app/src/main/assets/` : display.html (tampilan TV), bo.html (Back Office)

## Build lewat GitHub
1. Buat repository baru, unggah **isi** folder `jws` (termasuk folder `.github`). Jika folder `.github` tidak ikut terunggah, buat lewat Add file > Create new file.
2. Tab Actions > Build APK > Run workflow.
3. Unduh artifact `jws-apk`, ekstrak, dapat file APK.

## Pasang di STB
1. Salin APK ke flashdisk, izinkan "sumber tidak dikenal", pasang, buka.
2. Android 10+: aktifkan "Tampil di atas aplikasi lain" agar auto-start berjalan.
3. Matikan screensaver/sleep bawaan STB. Atur zona waktu (WIB) dan jam otomatis.

## Back Office (HP/Laptop, satu Wi-Fi)
Buka alamat yang tampil di running text, mis. `http://192.168.1.50:8080/admin`. PIN awal **1234**, segera ganti.
Gunakan hanya di Wi-Fi pengurus (koneksi HTTP tidak terenkripsi).

## Sebelum dipakai jamaah
- Cocokkan jadwal dengan jadwal resmi Kemenag untuk daerah Anda, sesuaikan koordinat dan koreksi menit.
- Tanggal Hijriah dihitung secara aritmetik, sesuaikan lewat koreksi hari.
- Uji mati malam dan nyala pukul 03.00 di STB yang dipakai.
- Live: isi ID video YouTube live (bagian setelah `v=`). Kosong/offline = slide dilewati.
