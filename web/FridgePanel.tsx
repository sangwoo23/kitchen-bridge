import { useEffect, useRef, useState } from "react";
import { ArrowRight, Check, ChevronLeft, Pencil, Plus, Refrigerator, Sparkles, Trash2 } from "lucide-react";
import { pantry, recommend, type Account } from "./connection";
import { recommendationCards, nameKey, shortage, swapPreview } from "./fridge.mjs";

type Stock = {id:number|string, name:string, quantity:number|null, unit:string, outside?:boolean};
type Option = {stockId:number|null, item:Stock, name:string, quantity:number|null, unit:string, reason:string, caution:string};
type Props = {
  account:Account, lang:string, dish?:any, closeButton:React.ReactNode,
  apply:(content:any)=>void, refresh:()=>Promise<void>, onBusy:(busy:boolean)=>void,
};
const display = (item:any) => item?.quantity==null ? "" : [item.quantity,item.unit].filter(Boolean).join(" ");
const limits = {type:"number", inputMode:"decimal", min:"0.0001", max:"999999999999", step:"0.0001"} as const;

export function Fridge({account,lang,dish,apply,refresh,closeButton,onBusy}:Props) {
  const t=(ko:string,ja:string)=>lang==="ja"?ja:ko;
  const [items,setItems]=useState<Stock[]>([]);
  const [loading,setLoading]=useState(true),[working,setWorking]=useState(false);
  const [error,setError]=useState(""),[notice,setNotice]=useState("");
  const [name,setName]=useState(""),[qty,setQty]=useState(""),[unit,setUnit]=useState("");
  const [removeId,setRemoveId]=useState<string|number|null>(null);
  const [manage,setManage]=useState(!dish),[index,setIndex]=useState(0);
  const [choices,setChoices]=useState<Option[]|null>(null);
  const [picked,setPicked]=useState<Stock|null>(null),[amount,setAmount]=useState(""),[measure,setMeasure]=useState("");
  const [serves,setServes]=useState(String(dish?.servings??""));
  const firstInput=useRef<HTMLInputElement>(null), detail=useRef<HTMLFormElement>(null);
  const same=items.find(item=>nameKey(item.name)===nameKey(name));
  const selected=dish?.ingredients[index];
  const candidates=selected ? items.filter(s=>nameKey(s.name)!==nameKey(selected.name)) : [];
  const suffix=t("인분","人分");
  useEffect(()=>{
    let current=true;
    pantry(account,"GET",null,lang).then(data=>{if(current)setItems(data)})
      .catch(e=>{if(current)setError(e.message)}).finally(()=>{if(current)setLoading(false)});
    return ()=>{current=false};
  },[account.id,lang]);

  function reset(){
    setChoices(null);setPicked(null);setError("");setNotice("");setRemoveId(null);
  }
  function wait(active:boolean){setWorking(active);onBusy(active)}
  async function change(method:"PUT"|"DELETE",entry:any){
    if(working||loading)return;
    wait(true);
    reset();
    try{
      const updated=await pantry(account,method,entry,lang);
      setItems(updated);
      setNotice(entry.name+t(method==="PUT"?" 저장 완료":" 삭제 완료",method==="PUT"?" を保存しました":" を削除しました"));
      if(method==="PUT"||same?.id===entry.id){setName("");setQty("");setUnit("");}
      if(method==="PUT")firstInput.current?.focus();
    }catch(e:any){setError(e.message)}
    finally{wait(false)}
  }

  async function ask(){
    if(working||!account.ai||!account.remaining)return;
    reset();wait(true);
    try{
      const result=await recommend(dish,index,lang);
      setChoices(recommendationCards(result,candidates,selected.name));
    }catch(e:any){setError(e.message)}
    finally{await refresh();wait(false)}
  }
  function choose(stock:Stock, option?:Option){
    setPicked(stock);
    setMeasure(option?.unit || stock.unit || selected?.unit || "");
    setAmount(option ? String(option.quantity??"") :
      (stock.unit && nameKey(stock.unit)===nameKey(selected?.unit||"") ? String(selected?.quantity??"") : ""));
    setError("");
    requestAnimationFrame(()=>detail.current?.scrollIntoView({block:"nearest",behavior:"smooth"}));
  }
  let preview:any=null;
  if(picked && (!dish.servings || serves.trim())) {
    try{preview=swapPreview(dish,index,{name:picked.name,quantity:amount?Number(amount):null,unit:measure.trim()},dish.servings?Number(serves):null)}
    catch{preview=null}
  }
  const result=preview?.ingredients[index];
  const missing=preview && picked?shortage(result,picked):null;
  const stockText=(item:Stock)=>display(item)||t("수량 미등록","数量なし");
  return <>
    <div className="modal-heading">
      <div><small className="pantry-title"><Refrigerator size={17}/>{t("내 냉장고","冷蔵庫")} · {items.length}/80</small>
        <h2>{manage?t("보유 재료 관리","食材の管理"):t("재료 바꾸기","食材の置き換え")}</h2></div>
      {closeButton}
    </div>
    <div className="pantry-content">
      {dish&&<button type="button" className="fridge-link" disabled={working} onClick={()=>{reset();setManage(!manage)}}>
        {manage?<ChevronLeft size={16}/>:<Plus size={16}/>}{manage?t("대체 재료 고르기로 돌아가기","置き換えに戻る"):t("보유 재료 추가·수정","食材の追加・編集")}
      </button>}
      {error&&<div role="alert" className="error">{error}</div>}
      {loading?<p role="status">{t("재료를 불러오고 있어요…","読み込み中…")}</p>:manage?<>
        <p className="pantry-hint">{account.mode==="browser"
          ?t("이 브라우저에만 저장돼요. 로그인한 계정의 냉장고와는 별개예요.","このブラウザだけに保存します。ログイン後の冷蔵庫とは別です。")
          :t("이 계정에서만 볼 수 있어요. 같은 재료를 입력하면 보유량을 변경해요.","このアカウント専用です。同じ食材を入れると数量を更新します。")}</p>
        <form className="stock-entry" onSubmit={e=>{e.preventDefault();if(name.trim())change("PUT",{name:name.trim(),quantity:qty?Number(qty):null,unit:unit.trim()})}}>
          <label>{t("재료명","食材名")}<input ref={firstInput} maxLength={80} placeholder={t("예) 우유","例）牛乳")} required value={name} onChange={e=>setName(e.target.value)}/></label>
          <label>{t("보유량","数量")}<input {...limits} placeholder={t("선택","任意")} value={qty} onChange={e=>setQty(e.target.value)}/></label>
          <label>{t("단위","単位")}<input maxLength={20} list="stock-units" value={unit} placeholder="g, ml" onChange={e=>setUnit(e.target.value)}/></label>
          <button disabled={working||!name.trim()} className="button dark">{same?<Check size={16}/>:<Plus size={16}/>}{same?t("수정","更新"):t("추가","追加")}</button>
        </form>
        <datalist id="stock-units">{["g","kg","ml","L",t("개","個"),t("쪽","片"),t("장","枚"),t("큰술","大さじ")].map(v=><option key={v} value={v}/>)}</datalist>
        <div className="pantry-notice" role="status">{notice}</div>
        {!items.length?<div className="fridge-empty">{t("재료 이름만으로도 등록할 수 있어요.","名前だけでも登録できます。")}</div>:
        <ul className="stock-items">{items.map(item=><li key={item.id}>
          <div><strong>{item.name}</strong><small>{stockText(item)}</small></div>
          {removeId===item.id?<div className="stock-tools">
            <button type="button" onClick={()=>setRemoveId(null)}>{t("취소","キャンセル")}</button>
            <button type="button" className="stock-delete" disabled={working} onClick={()=>change("DELETE",item)}>{t("삭제 확정","削除する")}</button>
          </div>:<div className="stock-tools">
            <button disabled={working} type="button" aria-label={item.name+t(" 수량 수정"," の数量を編集")} onClick={()=>{setName(item.name);setQty(String(item.quantity??""));setUnit(item.unit);setNotice("");setRemoveId(null);firstInput.current?.focus()}}><Pencil size={17}/></button>
            <button disabled={working} type="button" aria-label={item.name+t(" 삭제"," を削除")} onClick={()=>setRemoveId(item.id)}><Trash2 size={17}/></button>
          </div>}
        </li>)}</ul>}
        {dish&&items.length>0&&<button className="button outline fridge-wide" disabled={working} onClick={()=>{reset();setManage(false)}}>{t("대체 재료 고르기","代わりの食材を選ぶ")}<ArrowRight size={16}/></button>}
      </>:<>
        <label className="swap-label">{t("바꾸고 싶은 재료","置き換えたい食材")}
          <select disabled={working} value={index} onChange={e=>{reset();setIndex(Number(e.target.value))}}>{dish.ingredients.map((i:any,n:number)=>
            <option key={n} value={n}>{i.name} {display(i)}</option>)}</select>
        </label>
        {!candidates.length&&!account.ai?<div className="fridge-empty">
          <p>{t("냉장고에 대체할 재료를 먼저 추가해 주세요.","代わりに使う食材を冷蔵庫に登録してください。")}</p>
          <button className="button dark" onClick={()=>{reset();setManage(true)}}><Plus size={16}/>{t("재료 등록","食材を登録")}</button>
        </div>:<>
          {account.ai?<div className="recommend-box">
            <strong className="stock-priority">{candidates.length ?
              t("냉장고 재료를 먼저 찾고, 맞는 게 없으면 다른 재료를 추천해요.","冷蔵庫の食材を優先し、合うものがなければ他の食材を提案します。") :
              t("냉장고에 다른 재료가 없어도 대체 재료를 추천받을 수 있어요.","冷蔵庫に他の食材がなくても代わりの食材を提案できます。")}</strong>
            <button className="button dark" disabled={working||!account.remaining} onClick={ask}>
              <Sparkles size={16}/>{working?t("후보를 찾고 있어요…","候補を検索中…"):t("AI 대체 추천","AIで候補を探す")}</button>
            <span>{t("오늘 남은 요청 ","本日の残り ")}{account.remaining??0}{t("회","回")}</span>
            <small>{t("누르면 요리명·재료·단계와 보유 재료를 OpenAI로 보내요. 요청 1회가 차감되며 사용료가 발생할 수 있어요.","料理名・材料・手順と登録食材をOpenAIに送ります。利用枠を1回分使い、料金がかかる場合があります。")}</small>
          </div>:<p className="pantry-hint">{t("보유 재료를 직접 고를 수 있어요. AI 추천은 허용된 계정 전용이에요.","登録食材から手動で選べます。AI提案は許可されたアカウント限定です。")}</p>}
          {choices?.length===0&&<p role="status">{t("적합한 대체 재료를 찾지 못했어요.","適する候補がありません。")}</p>}
          {choices?.map(c=><button type="button" className="stock-choice" key={c.item.id}
            aria-pressed={picked?.id===c.item.id} disabled={working} onClick={()=>choose(c.item,c)}>
            <strong>{c.item.outside ? t("없을 경우 재료: ("+c.name+")","冷蔵庫にない場合の候補（"+c.name+"）")
              : t("냉장고 재료 · ","冷蔵庫の食材 · ")+c.name} · {display(c)||t("수량 직접 입력","数量を入力")}</strong>
            <span>{c.reason}</span><small>{c.caution}</small>
          </button>)}
          {candidates.length>0&&<label className="swap-label">{t("냉장고에서 직접 선택","冷蔵庫から選ぶ")}
            <select disabled={working} value={picked?.outside?"":picked?.id??""} onChange={e=>{
              const item=candidates.find(i=>String(i.id)===e.target.value);if(item)choose(item);else setPicked(null);
            }}><option value="">{t("재료를 골라 주세요","食材を選択")}</option>{candidates.map(i=><option key={i.id} value={i.id}>{i.name} · {stockText(i)}</option>)}</select>
          </label>}
          {picked&&<form ref={detail} className="swap-review" onSubmit={e=>{
            e.preventDefault();if(!preview||working)return;
            apply({...preview,changeNote:(selected.name+" → "+picked.name).slice(0,500)});
          }}>
            <strong>{selected.name} → {picked.name}</strong>
            <p>{dish.servings?dish.servings+suffix+" · ":""}{t("대체량을 확인해 주세요. 목표 인분을 바꾸면 전체 재료를 다시 계산해요.","置き換える量を確認してください。人数を変えると全材料を再計算します。")}</p>
            <div className="swap-fields">
              <label>{t("기준 대체량","基本の数量")}<input {...limits} placeholder={t("미정","未定")} value={amount} onChange={e=>setAmount(e.target.value)}/></label>
              <label>{t("단위","単位")}<input maxLength={20} placeholder="g, ml" value={measure} onChange={e=>setMeasure(e.target.value)}/></label>
              {dish.servings!=null&&<label>{t("목표 인분","作る人数")}<input {...limits} required value={serves} onChange={e=>setServes(e.target.value)}/></label>}
            </div>
            <div className="swap-result" aria-live="polite">
              <span>{t("필요량","必要量")} <b>{display(result)||t("직접 확인","要確認")}</b> · {picked.outside ? t("별도 준비","別途用意") : t("보유량 ","在庫 ")+stockText(picked)}</span>
              {missing!=null&&missing>0&&<strong>{missing} {measure} {t("부족","不足")}</strong>}
              {!picked.outside&&missing===null&&result?.quantity!=null&&<small>{t("수량이나 단위를 확인해 주세요.","数量・単位をご確認ください。")}</small>}
              {preview&&<details><summary>{t("변경 후 재료 보기","変更後の材料を見る")}</summary>
                {preview.ingredients.map((i:any,k:number)=><div key={k}>{i.name} {display(i)}</div>)}</details>}
            </div>
            <p>{t("재고는 차감되지 않아요. 조리 단계와 알레르기 정보를 확인한 뒤 편집 화면에서 저장하세요.","在庫は減りません。手順とアレルギー情報を確認してから編集画面で保存してください。")}</p>
            <button className="button primary fridge-wide" disabled={!preview||working}>{t("레시피에 적용하고 검토","反映して確認")}<ArrowRight size={16}/></button>
          </form>}
        </>}
      </>}
    </div>
  </>;
}
