export class ApiError extends Error {
  constructor(message, status = 400) {
    super(message);
    this.status = status;
  }
}
export function positive(n) {
  return (
    typeof n === "number" &&
    Number.isFinite(n) &&
    n > 0 &&
    n < 1e12 &&
    Number(n.toFixed(4)) === n
  );
}
export function validateContent(c) {
  if (!c || typeof c.name !== "string" || !c.name.trim() || c.name.length > 150)
    throw new ApiError(
      "레시피 이름을 입력해 주세요. / レシピ名を入力してください。",
    );
  if (c.servings != null && !positive(c.servings))
    throw new ApiError(
      "인분은 0보다 큰 수, 소수점 4자리까지 입력해 주세요. / 分量を確認してください。",
    );
  if (
    c.category != null &&
    (typeof c.category !== "string" || c.category.length > 80)
  )
    throw new ApiError("카테고리를 확인해 주세요.");
  if (
    !Array.isArray(c.ingredients) ||
    c.ingredients.length > 100 ||
    !Array.isArray(c.steps) ||
    c.steps.length > 100
  )
    throw new ApiError("재료와 조리 단계를 확인해 주세요.");
  for (const i of c.ingredients) {
    if (
      !i ||
      typeof i.name !== "string" ||
      !i.name.trim() ||
      i.name.length > 150 ||
      (i.quantity != null && !positive(i.quantity)) ||
      (i.unit != null && (typeof i.unit !== "string" || i.unit.length > 40)) ||
      (i.note != null && (typeof i.note !== "string" || i.note.length > 500))
    )
      throw new ApiError(
        "재료명과 수량을 확인해 주세요. / 材料名と数量を確認してください。",
      );
  }
  if (
    c.steps.some(
      (s) => typeof s !== "string" || !s.trim() || s.length > 2000,
    ) ||
    (c.changeNote != null &&
      (typeof c.changeNote !== "string" || c.changeNote.length > 500))
  )
    throw new ApiError("조리 단계를 확인해 주세요.");
  return {
    ...c,
    name: c.name.trim(),
    category: (c.category || "").trim(),
    ingredients: c.ingredients.map((i) => ({ ...i, name: i.name.trim() })),
    steps: c.steps.map((s) => s.trim()),
  };
}
// Decimal arithmetic mirrors Spring BigDecimal HALF_UP at four decimal places.
const decimal = (n) => {
  const [whole, fraction = ""] = String(n).split(".");
  return BigInt(whole) * 10000n + BigInt(fraction.padEnd(4, "0"));
};
export function scaleRecipe(v, r) {
  const byServings = r.targetServings != null,
    byIngredient = r.ingredientIndex != null || r.targetQuantity != null;
  if (byServings === byIngredient)
    throw new ApiError(
      "계산 기준을 하나만 선택해 주세요. / 計算基準を一つ選んでください。",
    );
  let numerator, denominator;
  if (byServings) {
    if (!positive(r.targetServings) || !positive(v.servings))
      throw new ApiError("인분을 확인해 주세요.");
    numerator = decimal(r.targetServings);
    denominator = decimal(v.servings);
  } else {
    if (
      !Number.isInteger(r.ingredientIndex) ||
      !v.ingredients[r.ingredientIndex] ||
      !positive(r.targetQuantity) ||
      !positive(v.ingredients[r.ingredientIndex].quantity)
    )
      throw new ApiError("수량이 있는 재료와 목표 중량을 선택해 주세요.");
    numerator = decimal(r.targetQuantity);
    denominator = decimal(v.ingredients[r.ingredientIndex].quantity);
  }
  const scaled = (n) => {
    if (n == null) return null;
    const a = decimal(n) * numerator;
    const q = (a * 2n + denominator) / (2n * denominator);
    const x = Number(
      String(q / 10000n) + "." + String(q % 10000n).padStart(4, "0"),
    );
    if (!positive(x))
      throw new ApiError(
        "계산 가능한 범위를 초과했습니다. / 計算可能な範囲を超えています。",
      );
    return x;
  };
  return {
    sourceVersionNo: v.versionNo,
    factor: Number(numerator) / Number(denominator),
    servings: byServings ? r.targetServings : scaled(v.servings),
    ingredients: v.ingredients.map((i) => ({
      ...i,
      quantity: scaled(i.quantity),
    })),
    steps: v.steps,
    message: "Preview only; the saved recipe is unchanged.",
  };
}
