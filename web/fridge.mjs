import { positive, scaleRecipe } from "./domain.mjs";

const storeName = "kitchen-bridge:pantry:local:v1";
export const nameKey = (value) => value.normalize("NFKC").trim().replace(/\s+/gu, " ").toLowerCase();

export function updateLocal(items, input, newId) {
  const key = nameKey(input.name);
  if (!key || input.name.length>80 || (input.quantity!=null && !positive(input.quantity)) || input.unit.length>20)
    throw Error("재료와 수량을 확인해 주세요. / 食材と分量をご確認ください。");
  const existing = items.find(i => nameKey(i.name)===key);
  if (!existing && items.length>=80) throw Error("최대 80개 / 最大80件");
  return [{...input, id:existing?.id ?? newId}, ...items.filter(i=>i.id!==existing?.id)];
}
export function browserPantry(method, data) {
  const existing = JSON.parse(localStorage.getItem(storeName) || "[]");
  if (method === "GET") return existing;
  const next = method === "PUT" ? updateLocal(existing, data, crypto.randomUUID())
    : existing.filter(i=>i.id!==data.id);
  localStorage.setItem(storeName, JSON.stringify(next));
  return next;
}

// Never infer a mass from a volume. Stock is compared, not decremented.
export function shortage(required, stock) {
  if (required.quantity==null || stock.quantity==null) return null;
  const units = {g:["g",1],kg:["g",1000],mg:["g",0.001],ml:["ml",1],l:["ml",1000]};
  const normalize = u => {
    const k = nameKey(u || "");
    return Object.hasOwn(units,k) ? units[k] : [k,1];
  };
  const [a, x] = normalize(required.unit), [b, y] = normalize(stock.unit);
  return !a || a!==b ? null : Math.max(0,Number((required.quantity-stock.quantity*y/x).toFixed(4)));
}

export function swapPreview(dish, index, replacement, target) {
  const original = dish.ingredients[index];
  if (!original || !replacement?.name || nameKey(original.name)===nameKey(replacement.name) ||
      (replacement.quantity!=null && !positive(replacement.quantity))) throw Error("invalid replacement");
  const ingredients = dish.ingredients.map((it,i) => i===index ?
      {name:replacement.name,quantity:replacement.quantity,unit:replacement.unit,note:""} : {...it});
  const base = {name:dish.name,category:dish.category||"",servings:dish.servings,ingredients,steps:[...dish.steps]};
  if (target==null || target===base.servings) return base;
  const recalculated = scaleRecipe(base,{targetServings:target});
  return {...base, servings:recalculated.servings,ingredients:recalculated.ingredients};
}

// Pair the response with current stock. A general suggestion is only a draft,
// never an inventory item, and can only appear when there are no stock matches.
export function recommendationCards(choices, candidates, original) {
  const stock = choices.flatMap(c => {
    const item = candidates.find(s=>s.id===c.stockId && s.name===c.name);
    return item ? [{...c,item}] : [];
  });
  if (stock.length) return stock;
  const known = new Set([original,...candidates.map(s=>s.name)].map(nameKey));
  return choices.filter(c=>c.stockId==null && c.name?.trim() && !known.has(nameKey(c.name)))
    .map(c=>({...c,item:{id:"outside-"+c.name, name:c.name, unit:c.unit, quantity:null, outside:true}}));
}
