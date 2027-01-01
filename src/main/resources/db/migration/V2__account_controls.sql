-- Additive only. Old clients can still read the recipe tables.
CREATE TABLE login_sessions (
 sid varchar(36) primary key, user_id bigint not null references user_accounts(id) on delete cascade,
 refresh_digest varchar(64) unique, expires_at timestamp with time zone not null
);
CREATE INDEX login_owner ON login_sessions(user_id);
CREATE INDEX login_expiry ON login_sessions(expires_at);
CREATE TABLE email_proofs (
 user_id bigint primary key references user_accounts(id) on delete cascade,
 verified_at timestamp with time zone not null
);
CREATE TABLE mail_challenges (
 user_id bigint not null references user_accounts(id) on delete cascade,
 purpose varchar(12) not null, digest varchar(64) not null unique, expires_at timestamp with time zone not null,
 primary key(user_id,purpose)
);
CREATE INDEX recipe_owner_page ON recipes(owner_id, deleted_at, id);
CREATE INDEX ingredient_version_position ON ingredients(version_id, "position");
