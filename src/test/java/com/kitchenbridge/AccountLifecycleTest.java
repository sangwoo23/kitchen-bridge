package com.kitchenbridge;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kitchenbridge.auth.AccountMail;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:controls;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.driver-class-name=org.h2.Driver","spring.datasource.username=sa","spring.datasource.password=",
        "app.jwt-secret=ephemeral-unit-tests-not-for-production-1234567890"})
@AutoConfigureMockMvc
class AccountLifecycleTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate db;
    @MockBean AccountMail mail;
    String email=UUID.randomUUID()+"@example.test";
    String password=UUID.randomUUID().toString();
    String ip=UUID.randomUUID().toString();
    String name="테스트";
    AtomicReference<String> proof=new AtomicReference<>();

    @BeforeEach void fakeMail() {
        when(mail.enabled()).thenReturn(true);
        doAnswer(a->{a.getArgument(0,Runnable.class).run();return null;}).when(mail).enqueue(any());
        doAnswer(a->{proof.set(a.getArgument(1));return null;}).when(mail).send(any(),any(),anyBoolean(),any());
    }
    ResultActions send(MockHttpServletRequestBuilder req,String bearer,Object input,int status) throws Exception {
        if(bearer!=null) req.header("Authorization","Bearer "+bearer);
        if(input!=null) req.contentType("application/json").content(mapper.writeValueAsBytes(input));
        return mvc.perform(req.with(r->{r.setRemoteAddr(ip);return r;})).andExpect(status().is(status));
    }
    JsonNode body(ResultActions r)throws Exception{return mapper.readTree(r.andReturn().getResponse().getContentAsByteArray());}
    long add() throws Exception {
        return body(send(post("/api/auth/signup"),null,Map.of("displayName",name,"email",email,"password",password),201)).path("id").asLong();
    }
    ResultActions login(boolean remember,int status)throws Exception{
        return send(post("/api/auth/login"),null,Map.of("email",email,"password",password,"remember",remember),status);
    }
    String token(ResultActions r)throws Exception{return body(r).path("accessToken").asText();}
    void refresh(Cookie cookie,int status)throws Exception {
        send(post("/api/auth/refresh").header("X-KB-Session","renew").cookie(cookie),null,null,status);
    }
    @Test void rememberLogoutAndCrossOrigin() throws Exception {
        add();
        var result=login(true,200);
        var original=token(result);
        var header=result.andReturn().getResponse().getHeader("Set-Cookie");
        assertThat(header).contains("Secure","HttpOnly","SameSite=Strict","Path=/","Max-Age=1209600");
        Cookie cookie=result.andReturn().getResponse().getCookie("__Host-kb-session");
        assertThat(cookie).isNotNull();
        send(post("/api/auth/refresh").cookie(cookie),null,null,403);
        send(post("/api/auth/refresh").cookie(cookie).header("Sec-Fetch-Site","cross-site").header("X-KB-Session","renew"),null,null,403);
        refresh(cookie,200);
        send(post("/api/auth/logout"),original,null,204);
        refresh(cookie,401);
        send(get("/api/recipes"),original,null,401);
        login(false,200).andExpect(header().string("Set-Cookie",org.hamcrest.Matchers.containsString("Max-Age=0")));
    }
    @Test void proofMustMatchAccountAndExpires()throws Exception{
        long id=add(); String owner=token(login(false,200));
        send(post("/api/auth/verify/request"),owner,null,202);
        var code=Map.of("code",proof.get());
        email="other-"+email;add();
        send(post("/api/auth/verify"),token(login(false,200)),code,400);
        db.update("update mail_challenges set expires_at=? where user_id=?",new java.sql.Timestamp(1),id);
        send(post("/api/auth/verify"),owner,code,400);
    }
    @Test void emailVerificationAndResetRevokeEveryDevice()throws Exception{
        add();
        var first=login(true,200); String bearer=token(first);
        var cookie=first.andReturn().getResponse().getCookie("__Host-kb-session");
        var second=token(login(false,200));
        send(post("/api/auth/password/request"),null,Map.of("email",email),202);
        assertThat(proof.get()).isNull();
        send(post("/api/auth/verify/request"),bearer,null,202);
        var code=Map.of("code",proof.getAndSet(null));
        send(post("/api/auth/verify"),bearer,code,204);
        send(post("/api/auth/verify"),bearer,code,400);
        send(post("/api/auth/password/request"),null,Map.of("email","missing@example.test"),202);
        assertThat(proof.get()).isNull();
        send(post("/api/auth/password/request"),null,Map.of("email",email),202);
        String updated=UUID.randomUUID().toString();
        var change=Map.of("code",proof.get(),"password",updated);
        send(post("/api/auth/password/reset"),null,change,204);
        send(post("/api/auth/password/reset"),null,change,400);
        refresh(cookie,401);
        for(String t:List.of(bearer,second)) send(get("/api/recipes"),t,null,401);
        login(false,401);
        password=updated;
        login(false,200).andExpect(jsonPath("$.user.verified").value(true));
    }
    @Test void removalRequiresConfirmationAndKeepsOtherOwners()throws Exception{
        long owner=add();String a=token(login(false,200));
        email="other-"+email;add();String b=token(login(false,200));
        for(String t:List.of(a,b)){
            send(put("/api/pantry"),t,Map.of("name","양파","quantity",1,"unit","개"),200);
            long id=body(send(post("/api/recipes"),t,Map.of("sourceType","MANUAL","content",
                    Map.of("name","Soup","ingredients",List.of(Map.of("name","onion")),"steps",List.of("Boil"))),201)).path("id").asLong();
            if(t.equals(a))send(delete("/api/recipes/"+id),a,null,204);
        }
        send(delete("/api/auth/account"),a,Map.of("password",password,"confirmed",false),400);
        send(delete("/api/auth/account"),a,Map.of("password","incorrect","confirmed",true),400);
        send(delete("/api/auth/account"),a,Map.of("password",password,"confirmed",true),204);
        assertThat(db.queryForObject("select count(*) from recipes where owner_id=?",Long.class,owner)).isZero();
        send(get("/api/recipes"),a,null,401);
        send(get("/api/recipes"),b,null,200).andExpect(jsonPath("$.totalItems").value(1));
        send(get("/api/pantry"),b,null,200).andExpect(jsonPath("$[0].name").value("양파"));
    }
    @Test void passwordChangeRequiresCurrentPasswordAndEndsSessions()throws Exception{
        add();
        String a=token(login(true,200));
        String next=UUID.randomUUID().toString();
        send(post("/api/auth/password/change"),a,Map.of("current","bad","password",next),400);
        send(post("/api/auth/password/change"),a,Map.of("current",password,"password",next),204);
        send(get("/api/recipes"),a,null,401);
        login(false,401);
        password=next;
        login(false,200);
    }
    @Test void expiredSessionCannotBeUsedWithUnexpiredJWT()throws Exception{
        long id=add();
        var signed=login(true,200);
        db.update("update login_sessions set expires_at=? where user_id=?", new java.sql.Timestamp(0), id);
        refresh(signed.andReturn().getResponse().getCookie("__Host-kb-session"),401);
        send(get("/api/recipes"),token(signed),null,401);
    }
    @Test void disabledMailAndLimitsAreExplicit()throws Exception{
        when(mail.enabled()).thenReturn(false);
        send(get("/api/auth/options"),null,null,200).andExpect(jsonPath("$.mail").value(false));
        for(int n=0;n<5;n++)send(post("/api/auth/password/request"),null,Map.of("email",email),503);
        send(post("/api/auth/password/request"),null,Map.of("email",email),429).andExpect(header().string("Retry-After","60"));
        send(post("/api/auth/login"),null,Map.of("password","a".repeat(520000)),413);
        send(get("/api/health"),null,null,200).andExpect(jsonPath("$.status").value("ok"));
    }
}
