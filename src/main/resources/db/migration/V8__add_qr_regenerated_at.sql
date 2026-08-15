-- QR kodu yenileme hakkını ayda 1 ile sınırlamak için son yenileme zamanı tutulur.
-- null: hiç yenilenmemiş, yani ilk hak kullanılabilir durumda.
alter table settings add column qr_regenerated_at timestamptz;
