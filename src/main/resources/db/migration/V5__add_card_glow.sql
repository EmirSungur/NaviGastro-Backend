-- Kart kenarlıklarındaki ambient parlama efekti — opsiyonel, admin panelinden
-- açılıp kapatılabilir. Varsayılan true: eski görünüme geri dönüş.
alter table settings add column card_glow boolean not null default true;
