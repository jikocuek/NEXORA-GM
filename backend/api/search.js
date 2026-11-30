import { getYT, mapSong, send } from "../lib/yt.js";

// GET /api/search?q=kata+kunci
export default async function handler(req, res) {
  try {
    const q = String(req.query?.q || "").trim();
    if (!q) return send(res, 200, { items: [] });
    const yt = await getYT();
    const songs = await yt.searchSongs(q);
    send(res, 200, { items: songs.map(mapSong).filter(Boolean).slice(0, 30) }, 60);
  } catch (e) {
    send(res, 500, { error: String(e?.message || e) });
  }
}
