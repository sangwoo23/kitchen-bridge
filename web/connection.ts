import {browserPantry} from './fridge.mjs'
import {book} from './book.mjs'
import {localBook} from './browser-store.mjs'
import {canonicalVideo, importKind} from './paste.mjs'

export type Account = {
  mode:'browser'|'cloud'|'spring'
  id?:string
  name?:string
  email?:string
  verified?:boolean
  ai?:boolean
  allowed?:boolean
  youtube?:boolean
  video?:boolean
  remaining?:number
  link?:string
}
export const isSpring=true
let token='', userId='', restoring:Promise<any>|undefined
const rememberKey='kb-remember-id'
function remembered():string {try{return localStorage.getItem(rememberKey)||''}catch{return ''}}
function remember(id:string){try{if(id)localStorage.setItem(rememberKey,id);else localStorage.removeItem(rememberKey)}catch{}}
const text=(ko:string,ja:string)=>document.documentElement.lang==="ja"?ja:ko
const json=(body:unknown)=>({method:'POST',body:JSON.stringify(body)})
async function send(path:string,opts:any,lang:string,access=''){
  return fetch('/api/'+path,{...opts,cache:'no-store',credentials:'same-origin',
    headers:{'Content-Type':'application/json','Accept-Language':lang,...opts.headers,...(access?{Authorization:'Bearer '+access}:{})}})
}
async function value(res:Response){
  if(!res.ok)throw Error((await res.json().catch(()=>null))?.message||'HTTP '+res.status)
  return res.status===204||res.status===202?null:res.json()
}
function restore(){
  if(!restoring)restoring=(async()=>{
    const id=remembered()
    if(!id || (userId && userId!==id))return null
    const res=await send('auth/refresh',{...json({}),headers:{'X-KB-Session':'renew'}},document.documentElement.lang)
    if(res.status===401){if(remembered()===id)remember('');return null}
    const auth=await value(res)
    if(String(auth.user.id)!==id || remembered()!==id || (userId && userId!==id))return null
    userId=id;token=auth.accessToken
    return auth
  })().finally(()=>{restoring=undefined})
  return restoring
}
function account(auth:any):Account {
  return {mode:'spring',id:String(auth.user.id),name:auth.user.displayName,email:auth.user.email,verified:auth.user.verified}
}
export async function identify():Promise<Account>{
  const auth=await restore()
  return auth?{...account(auth),...await features()}:{mode:'browser'}
}
async function api(path:string,opts:any={},lang=document.documentElement.lang){
  const prior=token, owner=userId
  let res=await send(path,opts,lang,prior)
  if(res.status===401 && prior){
    // Only retry a rejected bearer, never uncertain writes after a timeout.
    if(owner!==userId)throw Error(text('계정이 변경됐어요.','アカウントが変更されました。'))
    const retry=(token && token!==prior) || await restore()
    if(retry && owner===userId && token)res=await send(path,opts,lang,token)
    if(res.status===401 && owner===userId)window.dispatchEvent(new Event('kb-expired'))
  }
  if(prior && owner!==userId)throw Error(text('계정이 변경됐어요.','アカウントが変更されました。'))
  return value(res)
}
export async function accountAction(action:string,data:any={}){
  const path='auth/'+action
  if(action==='options')return value(await send(path,{},document.documentElement.lang))
  if(action==='password/request'||action==='password/reset')return value(await send(path,json(data),document.documentElement.lang))
  const result=await api(path,action==='account'?{...json(data),method:'DELETE'}:json(data))
  if(['account','logout','password/change'].includes(action)){
    if(userId===remembered())remember('')
    token='';userId=''
  }
  return result
}
export async function connect(a:Account,path:string,opts:any={},lang='ko'){
 if(a.mode==='browser')return book(localBook,path,opts.method,opts.body?JSON.parse(opts.body):{})
 if(opts.method==='DELETE')return api('recipes'+path+'?expectedVersionNo='+JSON.parse(opts.body).expectedVersionNo,{method:'DELETE'},lang)
 return api('recipes'+path,opts,lang)
}
export async function features(){
 const flags=await api('features')
 return {video:flags.video===true,ai:flags.ai===true, allowed:flags.allowed===true, youtube:flags.youtube===true, remaining:flags.remaining as number}
}
export async function login(email:string,password:string,displayName?:string,keep=false,expectedId?:string):Promise<Account>{
 const lang=document.documentElement.lang
 if(displayName)await value(await send('auth/signup',json({email,password,displayName}),lang))
 const auth=await value(await send('auth/login',json({email,password,remember:keep}),lang))
 if(expectedId && expectedId!==String(auth.user.id)){
   await send('auth/logout',json({}),lang,auth.accessToken)
   throw Error(text('같은 계정으로 로그인해 주세요.','同じアカウントでログインしてください。'))
 }
 token=auth.accessToken;userId=String(auth.user.id);remember(keep?userId:'')
 return {...account(auth),...await features()}
}
export async function extract(input:string,lang:string, video=false){
 const kind=importKind(input)
 if(kind!=='youtube' && kind!=='text') throw Error(lang==='ja'?'YouTubeの動画URLかテキストを入力してください。':'YouTube 영상 링크 하나 또는 텍스트를 넣어 주세요.')
 const body=kind==='youtube'?{url:canonicalVideo(input)}:{text:input}
 if(video&&kind!=='youtube') throw Error('YouTube URL')
 return api('extractions/'+(video?'video':kind),{method:'POST',body:JSON.stringify(body)},lang)
}
export async function pantry(account:Account, method:'GET'|'PUT'|'DELETE', data:any, lang:string) {
  if(account.mode==='browser') return browserPantry(method,data)
  if(method==='PUT') await api('pantry',{method,body:JSON.stringify(data)},lang)
  if(method==='DELETE') await api('pantry/'+encodeURIComponent(data.id),{method},lang)
  return api('pantry',{},lang)
}
export async function recommend(dish:any,index:number,lang:string){
  const {name,ingredients,steps}=dish
  return api('pantry/suggestions',{method:'POST',body:JSON.stringify({name,ingredients,steps,index})},lang)
}

// Personal data export uses the same authenticated, owner-scoped endpoints as the editor.
// Refuse a partial file if a concurrent edit changes the version list.
export async function exportBook(owner:Account,lang:string){
  const check=()=>{if(!userId || userId!==owner.id)throw Error(text('다시 로그인해 주세요.','再ログインしてください。'))}
  check()
  const recipes:any[]=[], seen=new Set()
  const changed=()=>Error(text('저장 내용이 바뀌었어요. 다시 시도해 주세요.','保存内容が変わりました。もう一度お試しください。'))
  let count:number|undefined
  for(let page=0;;page++){
    check()
    const list=await api('recipes?size=25&page='+page,{},lang)
    count??=list.totalItems
    if(count!==list.totalItems)throw changed()
    for(const item of list.items){
      check()
      if(seen.has(item.id))throw changed()
      seen.add(item.id)
      const path='recipes/'+item.id
      const {version,...recipe}=await api(path,{},lang)
      check()
      const history=await api(path+'/versions',{},lang)
      if(item.currentVersionNo!==recipe.currentVersionNo || history.length!==recipe.currentVersionNo ||
         version.versionNo!==recipe.currentVersionNo)throw changed()
      recipes.push({...recipe,history})
    }
    if(page+1>=list.totalPages)break
  }
  if(recipes.length!==count)throw changed()
  check()
  const stock=await api('pantry',{},lang)
  check()
  return {format:'kitchen-bridge-1',exportedAt:new Date().toISOString(),recipes,pantry:stock}
}
