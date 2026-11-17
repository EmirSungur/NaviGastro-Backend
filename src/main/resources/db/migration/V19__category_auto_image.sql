-- Kategori görseli kategorideki ilk ürünlerin fotoğraflarından otomatik oluşturulabilir (ör. Kampanyalı Ürünler).
alter table categories add column auto_image boolean not null default false;
