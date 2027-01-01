package com.kitchenbridge.auth;

import com.kitchenbridge.common.AppException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Locale;

@Service
public class AccountActions {
    private final JdbcTemplate db;
    private final EntityManager entityManager;
    private final TransactionTemplate tx;
    private final PasswordEncoder passwords;
    private final LoginSessions sessions;
    private final AccountMail mail;

    public AccountActions(JdbcTemplate db, EntityManager entityManager, TransactionTemplate tx,
                          PasswordEncoder passwords, LoginSessions sessions, AccountMail mail) {
        this.db=db; this.entityManager=entityManager; this.tx=tx;
        this.passwords=passwords; this.sessions=sessions; this.mail=mail;
    }
    boolean verified(long id) {
        return db.queryForObject("select count(*) from email_proofs where user_id=?", Long.class,id)==1;
    }
    boolean mailEnabled() { return mail.enabled(); }

    private UserAccount lock(long owner) {
        var account=entityManager.find(UserAccount.class,owner,LockModeType.PESSIMISTIC_WRITE);
        if (account==null || account.passwordHash.equals("{device-only}")) throw invalid();
        return account;
    }
    private AppException invalid() { return AppException.badRequest("error.mailCode"); }

    record Delivery(String email,String code) {}
    // Queue before account lookup. A reset request always has the same public response.
    public void request(Long actor, String address, Locale lang) {
        if (!mail.enabled()) throw AppException.unavailable("error.mailOff");
        boolean reset = actor==null;
        mail.enqueue(() -> {
            Delivery delivery = tx.execute(status -> {
                Long id=reset ? db.query("select id from user_accounts where email=?", (rs,n)->rs.getLong(1),address)
                        .stream().findFirst().orElse(null) : actor;
                if (id==null) return null;
                UserAccount user = lock(id);
                if (verified(id)!=reset) return null;
                String purpose=reset?"reset":"verify";
                Instant now=Instant.now();
                db.update("delete from mail_challenges where expires_at<=current_timestamp");
                if (db.queryForObject("select count(*) from mail_challenges where user_id=? and purpose=? and expires_at>?",
                        Long.class,id,purpose,Timestamp.from(now.plusSeconds(840)))>0) return null;
                db.update("delete from mail_challenges where user_id=? and purpose=?",id,purpose);
                String code=LoginSessions.randomKey();
                db.update("insert into mail_challenges(user_id,purpose,digest,expires_at) values(?,?,?,?)",
                        id,purpose,LoginSessions.digest(code),Timestamp.from(now.plusSeconds(900)));
                return new Delivery(user.email,code);
            });
            if (delivery!=null) mail.send(delivery.email(),delivery.code(),reset,lang);
        });
    }
    private void consume(long id,String purpose,String code) {
        if (db.update("delete from mail_challenges where user_id=? and purpose=? and digest=? and expires_at>current_timestamp",
                id,purpose,LoginSessions.digest(code))!=1) throw invalid();
    }
    @Transactional
    public void verify(long id,String code) {
        lock(id);
        consume(id,"verify",code);
        db.update("insert into email_proofs(user_id,verified_at) values(?,current_timestamp)",id);
    }
    @Transactional
    public void reset(String code,String password) {
        AuthController.checkSize(password);
        long id=db.query("select user_id from mail_challenges where purpose='reset' and digest=?",
                (rs,n)->rs.getLong(1),LoginSessions.digest(code)).stream().findFirst().orElseThrow(this::invalid);
        var user=lock(id);
        if(!verified(id)) throw invalid();
        consume(id,"reset",code);
        user.passwordHash=passwords.encode(password);
        sessions.revokeAll(id);
        db.update("delete from mail_challenges where user_id=?",id);
    }
    @Transactional
    public void change(long id,String current,String password) {
        AuthController.checkSize(current);
        AuthController.checkSize(password);
        var user=lock(id);
        if(!passwords.matches(current,user.passwordHash)) throw AppException.badRequest("error.badCredentials");
        user.passwordHash=passwords.encode(password);
        sessions.revokeAll(id);
        db.update("delete from mail_challenges where user_id=?",id);
    }
    @Transactional
    public void erase(long id,String password) {
        AuthController.checkSize(password);
        var user=lock(id);
        if (!passwords.matches(password,user.passwordHash)) throw AppException.badRequest("error.badCredentials");
        // Wait for in-flight version writers, then include even previously soft-deleted recipes.
        db.queryForList("select id from recipes where owner_id=? order by id for update",Long.class,id);
        String versions="select v.id from recipe_versions v join recipes r on r.id=v.recipe_id where r.owner_id=?";
        db.update("delete from ingredients where version_id in ("+versions+")",id);
        db.update("delete from recipe_steps where version_id in ("+versions+")",id);
        db.update("delete from recipe_versions where recipe_id in (select id from recipes where owner_id=?)",id);
        db.update("delete from recipes where owner_id=?",id);
        db.update("delete from pantry_items where owner_id=?",id);
        db.update("delete from guest_credentials where user_id=?",id);
        // FK cascade removes sessions and verification state in the same transaction.
        entityManager.remove(user);
        entityManager.flush();
    }
}
