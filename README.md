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

## Catatan v2.5.0
- Suara Game Space baru: riser sinematik -> impact bass + power chord + kilau (stereo, ~2 dtk). Ada tombol "Tes suara" di Pengaturan.

## Catatan v2.5.1
- Suara Game Space gaya "gaming boot": drone gelap + riser, glitch digital, impact berat, bel metalik, laser zap, dan akord brass (~2,8 dtk).

## Catatan v2.6.0
- Game Space kini layar penuh **landscape** ala Xarena: kiri status & mode (Auto Boost / Performa / Cooler), tengah daftar game + pemutar, kanan panel **Musik** real-time.
- Musik: pencarian real-time + saran pencarian lewat backend `backend/` (paket npm `ytmusic-api`). Deploy ke Vercel, lalu tempel URL-nya di Game Space -> ikon gear di panel Musik. Musik tetap jalan saat game dibuka (service latar depan).
- Animasi loading pertama baru (warp bintang + cincin orbit + progress), tanpa foto.
- Semua foto di APK dihapus (avatar, foto latar, ikon foto). Ikon launcher kini vektor logo N; latar bawaan = luar angkasa beranimasi (wallpaper custom di Tampilan tetap bisa dipakai).

## Catatan v2.6.1
- Game Space ditata ulang seperti referensi: bar atas (baterai, jam, CPU/RAM/suhu, mode), daftar game di kiri, game terpilih + tombol MULAI besar, panel musik di kanan.
- Intro loading terowongan hyperspace neon (juga dipakai di loading pertama aplikasi).

## Catatan v2.6.3
- Musik kini scrape langsung ke YouTube Music (InnerTube) di dalam app: tanpa server, langsung jalan. Server /backend jadi opsional.
- Loading ala video: terowongan neon -> kilat -> wordmark GAME SPACE.

## Catatan v2.6.4
- Menu Musik dipisah: panel geser dari kanan (ikon musik di bar atas / ketuk bar pemutar). Layar utama bersih seperti video.
- Pemutaran: scrape URL audio langsung (MediaPlayer), IFrame hanya cadangan.

## Catatan v2.7.0
- Tata letak mengikuti video: daftar game kiri (+ Tambah game), judul watermark besar, bubble "Halo, Player", tombol MULAI hex, tab bawah Lobi Game / Performa (Game Space Center dengan gauge), ikon musik & mode di kanan bawah.
