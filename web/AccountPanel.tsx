import {useEffect,useState,type FormEvent} from 'react'
import {login,accountAction,exportBook,type Account} from './connection'

type Mode='login'|'signup'|'home'|'verify'|'forgot'|'reset'|'change'|'erase'
type Props={lang:string,current:Account|null,onChange:(a:Account)=>void,onVerified?:()=>void,reauth?:boolean}

export function AccountPanel({lang,current,onChange,onVerified,reauth=false}:Props){
  const t=(ko:string,ja:string)=>lang==='ja'?ja:ko
  const [mode,setMode]=useState<Mode>(current?.mode==='spring'&&!reauth?'home':'login')
  const [busy,setBusy]=useState(false),[message,setMessage]=useState(''),[error,setError]=useState('')
  const [mail,setMail]=useState(false),[verified,setVerified]=useState(!!current?.verified)
  useEffect(()=>{let active=true
    accountAction('options').then(v=>{if(active)setMail(v.mail===true)}).catch(()=>{})
    return ()=>{active=false}
  },[])
  function open(next:Mode,notice=''){setMode(next);setError('');setMessage(notice)}
  async function run(task:()=>Promise<void>){
    if(busy)return
    setBusy(true);setError('');setMessage('')
    try{await task()}catch(e:any){setError(e.message||t('다시 시도해 주세요.','もう一度お試しください。'))}
    finally{setBusy(false)}
  }
  const titles:Record<Mode,string>={
    login:t('로그인','ログイン'),signup:t('회원가입','新規登録'),home:t('계정 관리','アカウント管理'),
    verify:t('이메일 인증','メールアドレスの確認'),forgot:t('재설정 코드 요청','再設定コードをリクエスト'),
    reset:t('새 비밀번호 저장','新しいパスワードを保存'),change:t('비밀번호 변경','パスワードを変更'),
    erase:t('계정 및 서버 데이터 삭제','アカウントとサーバー上のデータを削除')
  }
  const sign=mode==='login'||mode==='signup'
  const newPassword=['signup','change','reset'].includes(mode)
  const passwordLabel=t('비밀번호 8자 이상','パスワード 8文字以上')
  function submit(e:FormEvent<HTMLFormElement>){
    e.preventDefault()
    const data=new FormData(e.currentTarget)
    const read=(n:string)=>String(data.get(n)??'')
    const email=read('email').trim(),password=read('password'),code=read('code').trim()
    run(async()=>{
      if(newPassword&&new TextEncoder().encode(password).length>72)
        throw Error(t('비밀번호는 72바이트 이내로 입력해 주세요.','パスワードは72バイト以内で入力してください。'))
      if(sign){
        const a=await login(email,password,mode==='signup'?read('name'):undefined,!!data.get('remember'),reauth?current?.id:undefined)
        onChange(a);return
      }
      if(mode==='forgot'){
        await accountAction('password/request',{email})
        open('reset',t('인증된 주소라면 코드가 발송돼요. 15분 안에 입력해 주세요.','確認済みのアドレスにコードが届きます。15分以内に入力してください。'));return
      }
      if(mode==='verify'){
        await accountAction('verify',{code});setVerified(true);onVerified?.()
        open('home',t('이메일 인증이 완료됐어요.','メールアドレスを確認しました。'));return
      }
      if(mode==='reset'){
        await accountAction('password/reset',{code,password})
        open('login',t('비밀번호를 변경했어요. 다시 로그인해 주세요.','変更しました。再ログインしてください。'));return
      }
      if(mode==='change')await accountAction('password/change',{current:read('current'),password})
      if(mode==='erase'){
        await accountAction('account',{password,confirmed:data.has('confirmed')})
        try{localStorage.removeItem('kb-stars-'+current?.id)}catch{}
      }
      location.reload()
    })
  }
  const option=(next:Mode,title?:string)=><button disabled={busy} type="button" className="button outline"
      onClick={()=>open(next)}>{title||titles[next]}</button>
  return <div className="session-tools">
    {message&&<p role="status">{message}</p>}
    {error&&<p role="alert">{error}</p>}
    {mode==='home'?<>
      <strong>{current?.email}</strong>
      <p>{verified?t('인증된 이메일','確認済みのメールアドレス'):
        mail?t('비밀번호 복구를 위해 이메일을 인증해 주세요.','パスワードの再設定に備えて、メールアドレスを確認してください。'):
        t('현재 이메일 인증과 메일을 통한 비밀번호 복구는 지원하지 않아요.','現在、メールでの本人確認とパスワードの再設定はご利用いただけません。')}</p>
      {mail&&!verified&&<button className="button primary" disabled={busy} onClick={()=>run(async()=>{
        await accountAction('verify/request')
        open('verify',t('메일의 인증 코드를 15분 안에 입력해 주세요.','メールに届いたコードを15分以内に入力してください。'))
      })}>{titles.verify}</button>}
      <button className="button dark" disabled={busy} onClick={()=>run(async()=>{await accountAction('logout');location.reload()})}>
        {t('로그아웃','ログアウト')}</button>
      <button className="button outline" type="button" disabled={busy} onClick={()=>run(async()=>{
        if(!current)return
        const copy=await exportBook(current,lang)
        const file=new Blob([JSON.stringify(copy,null,2)],{type:'application/json'})
        const url=URL.createObjectURL(file), link=document.createElement('a')
        link.href=url;link.download='kitchen-bridge-'+copy.exportedAt.slice(0,10)+'.json'
        document.body.append(link);link.click();link.remove()
        setTimeout(()=>URL.revokeObjectURL(url),60000)
        setMessage(t('서버에 저장된 레시피와 수정 이력, 냉장고 재료를 파일로 내보냈어요. 안전하게 보관해 주세요.',
                     '保存したレシピ、変更履歴、冷蔵庫の食材を書き出しました。ファイルは安全に保管してください。'))
      })}>{busy?t('처리 중…','処理中…'):t('내 데이터 다운로드 (JSON)','自分のデータを保存 (JSON)')}</button>
      {option('change')}
      <button className="erase-link" type="button" disabled={busy} onClick={()=>open('erase')}>{t('회원 탈퇴','退会する')}</button>
    </>:<form key={mode} onSubmit={submit}>
      {!sign&&<h3>{titles[mode]}</h3>}
      {mode==='signup'&&<input name="name" autoComplete="nickname" required pattern=".*\S.*" placeholder={t('이름','名前')} maxLength={80}/>}
      {(sign||mode==='forgot')&&<input type="email" name="email" autoComplete="username" required maxLength={254}
        defaultValue={reauth?current?.email:''} readOnly={reauth} placeholder={t('이메일','メールアドレス')}/>}
      {(mode==='verify'||mode==='reset')&&<input name="code" required autoComplete="one-time-code" autoCapitalize="none"
         spellCheck={false} placeholder={t('메일로 받은 코드','メールに届いたコード')}/>}
      {mode==='change'&&<><p>{t('변경하면 모든 기기에서 로그아웃돼요.','変更するとすべての端末でログアウトします。')}</p>
         <input name="current" type="password" required autoComplete="current-password" placeholder={t('현재 비밀번호','現在のパスワード')}/></>}
      {mode==='erase'&&<p className="erase-note">{t('서버에 저장한 모든 레시피와 변경 기록, 냉장고 재료, 계정이 영구 삭제돼요. 브라우저에 따로 저장한 레시피는 남아요.',
        'サーバー上のレシピ、変更履歴、冷蔵庫の食材、アカウントを完全に削除します。ブラウザに別途保存したレシピは残ります。')}</p>}
      {(sign||mode==='erase'||newPassword)&&<input type="password" name="password" autoComplete={newPassword?'new-password':'current-password'}
        required minLength={8} maxLength={72} placeholder={sign?passwordLabel:mode==='erase'?t('현재 비밀번호','現在のパスワード'):t('새 비밀번호 8자 이상','新しいパスワード 8文字以上')}/>}
      {sign&&<label><input type="checkbox" name="remember"/>{t('이 기기에서 14일간 로그인 유지','この端末で14日間ログインを維持')}</label>}
      {mode==='erase'&&<label><input name="confirmed" type="checkbox" required/>{t('삭제 후 복구할 수 없음을 확인했어요.','削除後に復元できないことを確認しました。')}</label>}
      <button type="submit" className={mode==='erase'?'button erase-confirm':'button primary'} disabled={busy}>{titles[mode]}</button>
      {!reauth&&(sign?option(mode==='login'?'signup':'login'):option(['forgot','reset'].includes(mode)?'login':'home',t('취소','キャンセル')))}
      {mail&&mode==='login'&&!reauth&&option('forgot',t('비밀번호 찾기','パスワードを忘れた方'))}
      {mail&&mode==='forgot'&&option('reset',t('이미 코드가 있어요','コードをお持ちの方'))}
    </form>}
  </div>
}
