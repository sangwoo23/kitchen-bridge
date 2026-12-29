import {book} from './book.mjs'
import {localBook} from './browser-store.mjs'
export type Account={mode:'browser'|'cloud'|'spring',name?:string,ai?:boolean,link?:string}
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
export async function login(email:string,password:string,displayName?:string):Promise<Account>{
 const post=(obj:object)=>({method:'POST',body:JSON.stringify(obj)})
 token=''
 if(displayName)await api('auth/signup',post({email,password,displayName}),document.documentElement.lang)
 const auth=await api('auth/login',post({email,password}),document.documentElement.lang)
 token=auth.accessToken
 const features=await api('features')
 return {mode:'spring',name:auth.user.displayName,ai:features.ai}
}
export async function extract(input:string,lang:string){
 const url=/^https?:\/\//i.test(input)
 return api('extractions/'+(url?'youtube':'text'),{method:'POST',body:JSON.stringify(url?{url:input}:{text:input})},lang)
}
