// Plain text importer. Never guesses weights or calls an external service.
export function parseLines(text) {
  const ingredients = [],
    steps = [];
  let directions = false;
  for (let raw of text.split(/\r?\n/)) {
    const s = raw.trim().replace(/^[•*-]\s*/, "");
    if (!s || /^(?:재료|材料|ingredients)\s*[:：]?$/i.test(s)) continue;
    if (/^(?:방법|조리법|만드는 법|作り方|手順|steps)\s*[:：]?$/i.test(s)) {
      directions = true;
      continue;
    }
    if (/^\d+[.)、]\s*/.test(s) && !/^\d+\.\d/.test(s)) directions = true;
    if (directions) {
      steps.push(s.replace(/^\d+[.)、]\s*/, ""));
      continue;
    }
    const m = s.match(
      /^(.+?)\s+(\d+(?:\.\d{1,4})?)\s*([a-zA-Z가-힣個本杯枚片合袋丁]+)?$/u,
    );
    if (m && Number(m[2]) > 0)
      ingredients.push({
        name: m[1],
        quantity: Number(m[2]),
        unit: m[3] || "",
        note: "",
      });
    else ingredients.push({ name: s, quantity: null, unit: "", note: "" });
  }
  return { ingredients, steps };
}

// A pasted URL must never become an ingredient or be sent as arbitrary text.
export function importKind(value) {
  const s = value.trim();
  if (!s) return "empty";
  if (!/^(?:https?:\/\/|(?:[a-z]+\.)?youtube\.com\/|(?:www\.)?youtu\.be\/)/i.test(s)) return "text";
  try {
    if (/\s/.test(s)) return "invalid";
    const u = new URL(/^https?:\/\//i.test(s) ? s : "https://" + s);
    const short = ["youtu.be", "www.youtu.be"].includes(u.hostname);
    if (u.username || u.password || u.port || (!short && !["www.youtube.com", "youtube.com", "m.youtube.com", "music.youtube.com"].includes(u.hostname))) return "invalid";
    const id = short ? u.pathname.slice(1) : u.pathname === "/watch" ? u.searchParams.get("v") :
      u.pathname.match(/^\/(?:shorts|embed|live)\/([\w-]+)\/?$/)?.[1];
    return /^[\w-]{11}$/.test(id || "") ? "youtube" : "invalid";
  } catch { return "invalid"; }
}

export function canonicalVideo(value) {
  if (importKind(value) !== "youtube") throw new Error("Invalid YouTube URL");
  const s = value.trim();
  const u = new URL(/^https?:\/\//i.test(s) ? s : "https://" + s);
  const id = u.pathname === "/watch" ? u.searchParams.get("v") : u.pathname.split("/").filter(Boolean).at(-1);
  return "https://www.youtube.com/watch?v=" + id;
}
