import { test } from "node:test";
import assert from "node:assert/strict";
import { validateContent, scaleRecipe, positive } from "./domain.mjs";
const recipe = {
  versionNo: 2,
  name: "Test",
  category: "Main",
  servings: 2,
  ingredients: [
    { name: "Chicken", quantity: 400, unit: "g" },
    { name: "Salt", quantity: null, unit: null, note: "pinch" },
    { name: "Butter", quantity: 20, unit: "g" },
  ],
  steps: ["Cook"],
};
test("portion scale keeps unknown amounts and never mutates original", () => {
  const before = JSON.stringify(recipe),
    x = scaleRecipe(recipe, { targetServings: 3 });
  assert.equal(x.factor, 1.5);
  assert.equal(x.ingredients[0].quantity, 600);
  assert.equal(x.ingredients[2].quantity, 30);
  assert.equal(x.ingredients[1].quantity, null);
  assert.equal(x.ingredients[1].note, "pinch");
  assert.equal(JSON.stringify(recipe), before);
  assert.equal(x.sourceVersionNo, 2);
});
test("ingredient scaling returns proportional servings", () => {
  const x = scaleRecipe(recipe, { ingredientIndex: 0, targetQuantity: 300 });
  assert.equal(x.servings, 1.5);
  assert.equal(x.ingredients[2].quantity, 15);
});
test("HALF_UP rounds fractions to four decimal places", () => {
  const x = scaleRecipe(
    {
      ...recipe,
      servings: 3,
      ingredients: [
        { name: "A", quantity: 1, unit: "g" },
        { name: "B", quantity: 0.0001, unit: "g" },
      ],
    },
    { targetServings: 5 },
  );
  assert.equal(x.ingredients[0].quantity, 1.6667);
  assert.equal(x.ingredients[1].quantity, 0.0002);
});
test("reject ambiguous, zero, negative, missing and excessive scales", () => {
  for (const r of [
    {},
    { targetServings: 0 },
    { targetServings: -1 },
    { targetServings: 2, ingredientIndex: 0, targetQuantity: 10 },
    { ingredientIndex: 1, targetQuantity: 1 },
    { ingredientIndex: 99, targetQuantity: 1 },
    { ingredientIndex: 0 },
    { targetServings: 0.00001 },
    { targetServings: 1e12 },
  ])
    assert.throws(() => scaleRecipe(recipe, r));
  assert.throws(() =>
    scaleRecipe({ ...recipe, servings: null }, { targetServings: 2 }),
  );
  assert.throws(() =>
    scaleRecipe(
      { ...recipe, ingredients: [{ name: "x", quantity: 0.0001 }] },
      { targetServings: 0.0001 },
    ),
  );
});
test("content validation trims strings and preserves recipe language", () => {
  const x = validateContent({
    ...recipe,
    name: " テスト ",
    ingredients: [{ name: " 塩 ", quantity: null, note: "少々" }],
  });
  assert.equal(x.name, "テスト");
  assert.equal(x.ingredients[0].name, "塩");
  assert.equal(x.ingredients[0].note, "少々");
  assert.throws(() => validateContent({ ...recipe, name: " " }));
  assert.throws(() =>
    validateContent({ ...recipe, ingredients: [{ name: "x", quantity: 0 }] }),
  );
  assert.equal(positive(0.0000001), false);
});
