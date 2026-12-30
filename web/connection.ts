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
 return {ai:flags.ai===true, allowed:flags.allowed===true, youtube:flags.youtube===true, remaining:flags.remaining as number}
}
export async function login(email:string,password:string,displayName?:string):Promise<Account>{
 const post=(obj:object)=>({method:'POST',body:JSON.stringify(obj)})
 token=''
 if(displayName)await api('auth/signup',post({email,password,displayName}),document.documentElement.lang)
 const auth=await api('auth/login',post({email,password}),document.documentElement.lang)
 token=auth.accessToken
 return {mode:'spring',id:String(auth.user.id),name:auth.user.displayName,...await features()}
}
export async function extract(input:string,lang:string){
 const kind=importKind(input)
 if(kind!=='youtube' && kind!=='text') throw Error(lang==='ja'?'YouTubeの動画URLかテキストを入力してください。':'YouTube 영상 링크 하나 또는 텍스트를 넣어 주세요.')
 const body=kind==='youtube'?{url:canonicalVideo(input)}:{text:input}
 return api('extractions/'+kind,{method:'POST',body:JSON.stringify(body)},lang)
}
