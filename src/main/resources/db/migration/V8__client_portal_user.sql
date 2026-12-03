-- A client can have one portal login (an app_user with role CLIENT).
ALTER TABLE client ADD COLUMN portal_user_id BIGINT UNIQUE REFERENCES app_user (id);
