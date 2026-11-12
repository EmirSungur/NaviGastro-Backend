-- Düşük puanda müşteriye gösterilen hazır sebepler ("Yemek soğuktu"...). Yönetici ayarlardan düzenler.
-- NULL = özelleştirilmemiş (uygulama varsayılan altı sebebi gösterir); [] = hiç sebep gösterme.
-- Her öğe {id, tr, en, ru, de} düz metin alanlarıdır.
alter table settings add column feedback_reasons jsonb;
