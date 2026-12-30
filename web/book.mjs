import { ApiError, validateContent, scaleRecipe } from "./domain.mjs";
const bad = (s, code = 400) => {
  throw new ApiError(s, code);
};
const missing = () => bad("레시피를 찾지 못했어요. / 見つかりません。", 404);
const conflict = () =>
  bad(
    "다른 창에서 수정됐어요. 새로고침해 주세요. / 更新して再度お試しください。",
    409,
  );
export function safeSource(s) {
  if (!s) return "";
  try {
    const u = new URL(s);
    if (
      typeof s === "string" &&
      s.length <= 2048 &&
      ["https:", "http:"].includes(u.protocol) &&
      !u.username &&
      !u.password
    )
      return u.href;
  } catch {}
  return "";
}
function clean(source) {
  const c = validateContent(source);
  return {
    name: c.name,
    category: c.category,
    servings: c.servings ?? null,
    ingredients: c.ingredients.map(({ name, unit, quantity, note }) => ({
      name,
      unit: unit || "",
      quantity: quantity ?? null,
      note: note || "",
    })),
    steps: c.steps,
    changeNote: c.changeNote || "",
  };
}
function view(row, index = 0) {
  const { versions, ...rest } = row;
  return { ...rest, version: versions[index] };
}
export async function book(store, path, method = "GET", data = {}) {
  const [id, action, num, sub, extra] = path
    .split("?")[0]
    .split("/")
    .filter(Boolean);
  if (!id && method === "GET") {
    const rows = await store.list();
    const items = rows.map((r) => {
      const v = r.versions[0];
      return {
        id: r.id,
        image: "custom",
        createdAt: r.createdAt,
        updatedAt: v.createdAt,
        currentVersionNo: r.currentVersionNo,
        name: v.name,
        category: v.category,
        ingredients: v.ingredients,
        servings: v.servings,
      };
    });
    return { items, totalPages: 1 };
  }
  const now = new Date().toISOString();
  if (!id && method === "POST") {
    const { sourceUrl, sourceText } = data;
    if (sourceUrl && !safeSource(sourceUrl))
      bad("URL을 확인해 주세요. / URLを確認してください。");
    if (
      sourceText != null &&
      (typeof sourceText !== "string" || sourceText.length > 30000)
    )
      bad("원문은 30,000자 이내로 입력해 주세요。 / 原文は3万文字以内です。");
    const row = {
      id: crypto.randomUUID(),
      createdAt: now,
      currentVersionNo: 1,
      sourceType: sourceText && data.sourceType === "TEXT" ? "TEXT" : "MANUAL",
      sourceUrl: safeSource(sourceUrl) || null,
      sourceText: sourceText || null,
      image: "custom",
      versions: [{ ...clean(data.content), createdAt: now, versionNo: 1 }],
    };
    if (!(await store.put(row, 0)))
      bad("저장 공간이 가득 찼어요. / 保存容量の上限です。", 409);
    return view(row);
  }
  if (!id || extra || !/^[0-9a-f-]{36}$/.test(id)) missing();
  const row = await store.read(id);
  if (!row) missing();
  if (!action && method === "GET") return view(row);
  if (!action && method === "DELETE") {
    if (!(await store.remove(id, data.expectedVersionNo))) conflict();
    return null;
  }
  if (action === "scale" && !num && method === "POST")
    return scaleRecipe(row.versions[0], data);
  if (action === "versions" && !num && method === "GET") return row.versions;
  let content;
  if (action === "versions" && sub === "restore" && method === "POST") {
    const prev = row.versions.find((v) => v.versionNo === Number(num));
    if (!prev) missing();
    content = { ...prev, changeNote: "v" + prev.versionNo + " ↺" };
  } else if (!action && method === "PUT") content = data.content;
  else missing();
  if (row.currentVersionNo !== data.expectedVersionNo) conflict();
  row.currentVersionNo++;
  row.versions.unshift({
    ...clean(content),
    createdAt: now,
    versionNo: row.currentVersionNo,
  });
  if (!(await store.put(row, data.expectedVersionNo))) conflict();
  return view(row);
}
export function checkSize(row) {
  if (new TextEncoder().encode(JSON.stringify(row)).length > 900000)
    bad(
      "버전 저장 한도에 도달했어요. 새 레시피로 저장해 주세요. / 新規レシピとして保存してください。",
      413,
    );
}
