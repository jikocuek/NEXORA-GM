# NEXORA Music Backend (ytmusic-api)

Endpoint:
- `GET /api/search?q=...`  -> cari lagu
- `GET /api/suggest?q=...` -> saran pencarian
- `GET /api/home`          -> lagu awal / rekomendasi

## Deploy (Vercel)
1. Push folder `backend/` sebagai root project (atau set Root Directory = `backend`).
2. Vercel otomatis memasang `ytmusic-api` dan membuat `/api/*`.
3. Salin URL hasil deploy (mis. `https://nexora-music.vercel.app`) lalu tempel di NEXORA
   -> Game Space -> ikon gear di panel Musik.

Catatan: `ytmusic-api` hanya memberi data (judul, artis, thumbnail, videoId). Pemutaran audio
dilakukan di aplikasi lewat YouTube IFrame Player memakai `videoId` tersebut.
