import test from 'node:test'
import assert from 'node:assert/strict'

async function client(handler) {
  const values=new Map()
  Object.defineProperty(globalThis,'localStorage',{configurable:true,value:{
    getItem:k=>values.get(k),setItem:(k,v)=>values.set(k,v),removeItem:k=>values.delete(k)
  }})
  globalThis.document={documentElement:{lang:'ko'}}
  globalThis.window=new EventTarget()
  const auth=(id=1,accessToken='first')=>Response.json({user:{id},accessToken})
  globalThis.fetch=async (path,opts)=>{
    assert.equal(opts.credentials,'same-origin')
    if(path==='/api/auth/login')return auth(JSON.parse(opts.body).email==='b'?2:1)
    if(path==='/api/features')return Response.json({allowed:false})
    if(path==='/api/auth/logout')return new Response(null,{status:204})
    return handler(path,opts,auth)
  }
  const api=await import('./connection.ts?case='+Math.random())
  return {api,values}
}
test('an opt-in reload remembers only an id, and logout removes it',async()=>{
  const {api,values}=await client((path,opts,auth)=>{
    assert.equal(path,'/api/auth/refresh')
    assert.equal(opts.headers['X-KB-Session'],'renew')
    return auth(1,'renewed')
  })
  await api.login('a','sample')
  assert.equal((await api.identify()).mode,'browser')
  await api.login('a','sample',undefined,true)
  assert.deepEqual([...values.values()],['1'])
  assert.equal((await api.identify()).id,'1')
  await api.accountAction('logout')
  assert.equal(values.size,0)
})
test('concurrent 401s renew once, never replay an uncertain write',async()=>{
  let refresh=0,writes=0
  const {api}=await client(async(path,opts,auth)=>{
    if(path.endsWith('refresh')){
      refresh++
      await new Promise(r=>setImmediate(r))
      return auth(1,'renewed')
    }
    if(opts.method==='POST'){writes++;return new Response(null,{status:503})}
    if(opts.headers.Authorization==='Bearer first')return new Response(null,{status:401})
    return Response.json({items:[]})
  })
  const user=await api.login('a','sample',undefined,true)
  await Promise.all([api.connect(user,''),api.connect(user,'')])
  assert.equal(refresh,1)
  await assert.rejects(api.connect(user,'',{method:'POST'}),/503/)
  assert.equal(writes,1)
})
test('reject a different identity on refresh and prompt the original owner',async()=>{
  let prompts=0,calls=0
  const {api}=await client((path,opts,auth)=>{
    if(path.endsWith('refresh'))return auth(2,'other')
    calls++
    return new Response(null,{status:401})
  })
  window.addEventListener('kb-expired',()=>prompts++)
  const user=await api.login('a','sample',undefined,true)
  await assert.rejects(api.connect(user,''),/401/)
  assert.equal(calls,1)
  assert.equal(prompts,1)
})
test('export includes version history and pantry, no account metadata or credentials',async()=>{
  const {api}=await client(path=>Response.json(path.includes('?')?
    {items:[{id:3,currentVersionNo:2}],totalPages:1,totalItems:1}:path.endsWith('versions')?
    [{versionNo:2},{versionNo:1}]:path.endsWith('pantry')?[{name:'면'}]:
    {id:3,currentVersionNo:2,version:{versionNo:2}}))
  const user=await api.login('a','sample')
  const file=await api.exportBook(user,'ko')
  assert.equal(file.recipes[0].history.length,2)
  assert.equal(file.pantry[0].name,'면')
  assert.doesNotMatch(JSON.stringify(file),/first|sample|email|accessToken/)
  await assert.rejects(api.exportBook({...user,id:'2'},'ko'))
})
