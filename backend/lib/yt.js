import YTMusic from "ytmusic-api";

// Instance dipakai ulang antar request selama function masih "hangat".
let ready = null;
export function getYT() {
  if (!ready) {
    const yt = new YTMusic();
    ready = yt.initialize().then(() => yt).catch((e) => { ready = null; throw e; });
  }
  return ready;
}

function pickThumb(list) {
  if (!Array.isArray(list) || !list.length) return "";
  const best = [...list].sort((a, b) => (b.width || 0) - (a.width || 0))[0];
  let u = best?.url || "";
  // thumbnail googleusercontent bisa diminta lebih besar
  if (u.includes("=w") && u.includes("-h")) u = u.replace(/=w\d+-h\d+.*$/, "=w512-h512-l90-rj");
  return u;
}

export function mapSong(s) {
  if (!s || !s.videoId) return null;
  return {
    id: s.videoId,
    title: s.name || "Tanpa judul",
    artist: s.artist?.name || s.artists?.map?.((a) => a.name).join(", ") || "",
    album: s.album?.name || "",
    duration: typeof s.duration === "number" ? s.duration : 0,
    thumb: pickThumb(s.thumbnails),
  };
}

export function send(res, status, body, cacheSeconds = 0) {
  res.statusCode = status;
  res.setHeader("Content-Type", "application/json; charset=utf-8");
  res.setHeader("Access-Control-Allow-Origin", "*");
  if (cacheSeconds) res.setHeader("Cache-Control", `s-maxage=${cacheSeconds}, stale-while-revalidate=${cacheSeconds * 4}`);
  res.end(JSON.stringify(body));
}
