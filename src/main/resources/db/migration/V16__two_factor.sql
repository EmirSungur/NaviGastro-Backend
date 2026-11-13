-- İki aşamalı doğrulama (TOTP). Gizli anahtar uygulama anahtarıyla şifreli saklanır; kurtarma kodlarının yalnızca özeti tutulur.
ALTER TABLE users ADD COLUMN totp_secret text;
ALTER TABLE users ADD COLUMN totp_enabled boolean NOT NULL DEFAULT false;
ALTER TABLE users ADD COLUMN totp_recovery_codes jsonb NOT NULL DEFAULT '[]'::jsonb;
-- Aynı kodun ikinci kez kullanılmasını (tekrar saldırısı) önlemek için son kullanılan 30 sn'lik adım
ALTER TABLE users ADD COLUMN totp_last_step bigint;
