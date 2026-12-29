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
