"""Only for CI's disposable PostgreSQL on loopback. No third-party calls."""
import json, secrets, os, urllib.request, urllib.error
base = 'http://127.0.0.1:' + str(int(os.environ.get('PORT','8080'))) + '/api/'
client = urllib.request.build_opener(urllib.request.ProxyHandler({}))

def call(method, path, data=None, access=None, expected=200):
    headers={'Content-Type':'application/json'}
    if access:
        headers['Authorization']='Bearer '+access
    req=urllib.request.Request(base+path, json.dumps(data).encode() if data else None, headers, method=method)
    try:
        res=client.open(req,timeout=15)
    except urllib.error.HTTPError as error:
        res=error
    assert res.code==expected,(method,path,res.code)
    if res.status==200 or res.status==201:
        return json.load(res)

def user():
    account={'email':secrets.token_hex(8)+'@example.test','password':secrets.token_urlsafe(22)}
    call('POST','auth/signup',{**account,'displayName':'QA'},expected=201)
    return call('POST','auth/login',account)['accessToken'], account

assert call('GET','health')['status']=='ok'
a,login=user()
b,_=user()
dish={'name':'파스타','servings':2,'ingredients':[{'name':'면','quantity':180,'unit':'g'}],'steps':['삶기']}
path='recipes/'+str(call('POST','recipes',{'sourceType':'MANUAL','content':dish},a,201)['id'])
call('GET',path,access=b,expected=404)
call('GET','recipes',expected=401)
assert call('POST',path+'/scale',{'targetServings':3},a)['ingredients'][0]['quantity']==270
stock=call('PUT','pantry',{'name':'ペンネ','quantity':250,'unit':'g'},a)
call('DELETE','pantry/'+str(stock['id']),access=b,expected=404)
assert not call('GET','pantry',access=b)
change={'content':{**dish,'name':'更新'},'expectedVersionNo':1}
assert call('PUT',path,change,a)['currentVersionNo']==2
call('PUT',path,change,a,409)
assert call('GET',path+'/versions/1',access=a)['version']['name']=='파스타'
call('DELETE',path+'?expectedVersionNo=2',access=a,expected=204)
call('DELETE','auth/account',{'password':login['password'],'confirmed':True},a,204)
call('GET','pantry',access=a,expected=401)
call('POST','auth/login',login,expected=401)
call('GET','recipes',access=b)
print('PostgreSQL readiness, owner isolation, versions, conversion, erasure, revocation passed')
