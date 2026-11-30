import { getYT, mapSong, send } from "../lib/yt.js";

// GET /api/home -> daftar lagu awal (rekomendasi beranda YT Music; fallback ke pencarian)
export default async function handler(req, res) {
  try {
    const yt = await getYT();
    let items = [];
    try {
      const sections = await yt.getHomeSections();
      for (const sec of sections || []) {
        for (const c of sec.contents || []) {
          const m = c && c.videoId ? mapSong(c) : null;
          if (m) items.push(m);
        }
        if (items.length >= 20) break;
      }
    } catch (_) { /* pakai fallback */ }
    if (items.length < 5) {
      const songs = await yt.searchSongs("lagu populer indonesia");
      items = songs.map(mapSong).filter(Boolean);
    }
    const seen = new Set();
    items = items.filter((t) => (seen.has(t.id) ? false : (seen.add(t.id), true))).slice(0, 25);
    send(res, 200, { items }, 600);
  } catch (e) {
    send(res, 500, { error: String(e?.message || e) });
  }
}
