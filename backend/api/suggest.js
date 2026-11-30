import { getYT, send } from "../lib/yt.js";

// GET /api/suggest?q=kat  -> saran pencarian real-time
export default async function handler(req, res) {
  try {
    const q = String(req.query?.q || "").trim();
    if (!q) return send(res, 200, { items: [] });
    const yt = await getYT();
    const items = await yt.getSearchSuggestions(q);
    send(res, 200, { items: (items || []).slice(0, 8) }, 120);
  } catch (e) {
    send(res, 500, { error: String(e?.message || e) });
  }
}
