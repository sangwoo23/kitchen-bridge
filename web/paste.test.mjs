import { test } from "node:test";
import assert from "node:assert/strict";
import { parseLines } from "./paste.mjs";
test("paste keeps uncertain measures and step order", () => {
  const a = parseLines("파스타 120g\n塩 少々\n마늘 1.5쪽\n1. 삶기\n2. 섞기");
  assert.deepEqual(
    a.ingredients.map((x) => x.quantity),
    [120, null, 1.5],
  );
  assert.deepEqual(a.steps, ["삶기", "섞기"]);
});
