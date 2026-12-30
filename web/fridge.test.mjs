import { test } from "node:test";
import assert from "node:assert/strict";
import { recommendationCards, updateLocal, browserPantry, shortage, swapPreview } from "./fridge.mjs";
const milk={name:"우유", quantity:0.25, unit:"L"};
const cream={name:"생크림",quantity:200,unit:"ml",note:"유크림 35%"};
const dish={name:"파스타",servings:2,ingredients:[cream,{name:"면",quantity:180,unit:"g"}],steps:["끓이기"]};
test("upsert ignores differences in whitespace and case and retains the id",()=>{
 const rows=updateLocal([], {name:" Soy   Milk ",quantity:null,unit:""}, "one");
 assert.deepEqual(updateLocal(rows, {name:"soy milk",quantity:2,unit:"L"},"two"),
   [{id:"one",name:"soy milk",quantity:2,unit:"L"}]);
 assert.throws(()=>updateLocal(rows,{...milk,quantity:-1},"two"));
});
test("local pantry persists additions and removals separately from recipes",()=>{
 const mem=new Map();
 globalThis.localStorage={getItem:k=>mem.get(k),setItem:(k,v)=>mem.set(k,v)};
 const result=browserPantry("PUT",milk);
 assert.equal(browserPantry("GET")[0].name,"우유");
 assert.deepEqual(browserPantry("DELETE",result[0]),[]);
 delete globalThis.localStorage;
});
test("changing one ingredient scales the whole dish and never mutates the original",()=>{
 const draft=swapPreview(dish,0,{...milk,quantity:180,unit:"ml"},3);
 assert.equal(draft.ingredients[0].quantity,270);
 assert.equal(draft.ingredients[1].quantity,270);
 assert.equal(draft.ingredients[0].note,"");
 assert.deepEqual(dish.ingredients[0],cream);
 assert.equal(shortage(draft.ingredients[0],milk),20);
 assert.equal(shortage(cream,milk),0);
 assert.equal(shortage(cream,{...milk,unit:"g"}),null);
 assert.equal(shortage(cream,{...milk,quantity:null}),null);
});
test("unknown quantities remain unknown and invalid substitutions are refused",()=>{
 assert.equal(swapPreview(dish,0,{...milk,quantity:null},4).ingredients[0].quantity,null);
 assert.throws(()=>swapPreview(dish,0,cream,2));
 assert.throws(()=>swapPreview(dish,0,milk,0));
});
test("only show general alternatives when no pantry ingredient fits, without changing stock",()=>{
 const stock=[{...milk,id:7}];
 const fromPantry={stockId:7,name:"우유",quantity:180,unit:"ml"};
 const fallback={stockId:null,name:"두유",quantity:160,unit:"ml"};
 const cards=recommendationCards([fallback,fromPantry],stock,"생크림");
 assert.equal(cards.length,1);
 assert.equal(cards[0].item,stock[0]);
 for(const list of [[],stock]){
   const result=recommendationCards([fallback],list,"생크림");
   assert.equal(result[0].item.outside,true);
   assert.equal(result[0].item.quantity,null);
   assert.equal(swapPreview(dish,0,result[0],3).ingredients[0].quantity,240);
 }
 assert.equal(stock.length,1);
 assert.deepEqual(recommendationCards([{...fallback,name:"우유"},{...fallback,name:"생크림"}],stock,"생크림"),[]);
});
