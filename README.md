# NEXORA – Game Booster & Performance (Non-Root, Shizuku)

## Fitur (semua berjalan lewat Shizuku)
- Beranda: skor performa, CPU/RAM/Suhu live, Boost Sekarang, status permission
- Game Space: deteksi game, favorit, Auto Boost + Performance Mode saat game dibuka
- Monitor: CPU, RAM, suhu, baterai real-time + Pemantau Game (profil per game & peringatan suhu)
- Tools: Performance Mode, Memory Cleaner, Cooler Mode, Touch Optimizer, Mode Fokus (DND),
  Bersihkan Cache, Pemantau Game, Pengecualian app, Reset

## Build di GitHub
Push folder ini ke repo -> tab Actions -> "Build NEXORA APK" -> unduh artifact NEXORA-debug-apk.

## Pemakaian
1. Install & start Shizuku (Wireless debugging / ADB).
2. Buka NEXORA -> ketuk banner Permission -> izinkan di dialog Shizuku.
3. Izin notifikasi diberikan otomatis lewat Shizuku.

## Catatan v2.3.0
- Fitur FPS monitor & overlay dihapus. Pemantau Game (profil per game, peringatan suhu) tetap ada tanpa overlay.
- Status Shizuku tersimpan; putus sesaat (mis. pindah WiFi <-> data seluler) tidak memutus aplikasi — otomatis tersambung lagi.
- Game Space didesain ulang; animasi loading disatukan.

## Catatan v2.4.0
- Fitur baru: DPI layar real-time (Tools / Pengaturan), suara Game Space saat membuka game (bisa dimatikan di Pengaturan).
- Performance Mode: perintah ditambah (hemat daya, baterai adaptif, Game Mode) dan hasilnya dicek balik dari sistem (dialog laporan).
- Lebih ringan: loop latar dihemat (layar mati / tanpa profil tidak memeriksa), transisi tab lebih ringan, build tidak debuggable.
- Tampilan baru: kartu bertepi gradient, lencana ikon, gauge beranimasi.
