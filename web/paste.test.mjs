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
import { importKind, canonicalVideo } from "./paste.mjs";
test("normalizes a single public YouTube link and drops tracking parameters", () => {
  for (const entry of ["https://www.youtube.com/watch?v=abcDEF123_-&t=20", "youtu.be/abcDEF123_-?si=example", "https://m.youtube.com/shorts/abcDEF123_-"]) {
    assert.equal(importKind(entry), "youtube");
    assert.equal(canonicalVideo(entry), "https://www.youtube.com/watch?v=abcDEF123_-");
  }
});
test("never treat an unrelated link as an ingredient or a paid prompt", () => {
  for (const value of ["https://example.org/test","https://youtube.com.invalid/watch?v=abcDEF123_-","https://youtu.be/short","https://www.youtube.com/"]) {
    assert.equal(importKind(value), "invalid");
    assert.throws(() => canonicalVideo(value));
  }
  assert.equal(importKind("파스타 150 g"), "text");
  assert.equal(importKind("   "), "empty");
});
