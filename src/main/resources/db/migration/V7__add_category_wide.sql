-- Kampanya gibi öne çıkarılmak istenen kategorilerin menüde iki kart
-- genişliğinde gösterilebilmesi için. Varsayılan false: mevcut kategoriler etkilenmez.
alter table categories add column is_wide boolean not null default false;
