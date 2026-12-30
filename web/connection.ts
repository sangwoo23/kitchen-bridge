import {browserPantry} from './fridge.mjs'
import {book} from './book.mjs'
import {localBook} from './browser-store.mjs'
import {canonicalVideo, importKind} from './paste.mjs'

export type Account = {
  mode:'browser'|'cloud'|'spring'
  id?:string
  name?:string
  ai?:boolean
  allowed?:boolean
  youtube?:boolean
  video?:boolean
  remaining?:number
  link?:string
}
export const isSpring=true
let token=''
export async function identify():Promise<Account>{return {mode:'browser'}}
async function api(path:string,opts:any={},lang='ko'){
 const res=await fetch('/api/'+path,{...opts,cache:'no-store',headers:{'Content-Type':'application/json','Accept-Language':lang,...(token?{Authorization:'Bearer '+token}:{})}})
 if(!res.ok)throw Error((await res.json().catch(()=>null))?.message||'HTTP '+res.status)
 return res.status===204?null:res.json()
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
export async function login(email:string,password:string,displayName?:string):Promise<Account>{
 const post=(obj:object)=>({method:'POST',body:JSON.stringify(obj)})
 token=''
 if(displayName)await api('auth/signup',post({email,password,displayName}),document.documentElement.lang)
 const auth=await api('auth/login',post({email,password}),document.documentElement.lang)
 token=auth.accessToken
 return {mode:'spring',id:String(auth.user.id),name:auth.user.displayName,...await features()}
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
