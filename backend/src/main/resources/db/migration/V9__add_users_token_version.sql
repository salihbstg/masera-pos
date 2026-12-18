-- Şifre değişince artar; JWT'deki tokenVersion claim'i bu değerle eşleşmezse token reddedilir.
-- Mevcut kullanıcılar 0 ile başlar: hesapları ve şifreleri etkilenmez.
ALTER TABLE users
    ADD COLUMN token_version INTEGER NOT NULL DEFAULT 0;
