-- "Bugün tükendi" işareti (ürün menüde görünür kalır, sipariş verilemeyeceği belirtilir)
ALTER TABLE products ADD COLUMN is_sold_out boolean NOT NULL DEFAULT false;

-- Zamanlı fiyat: belirli saat aralığında geçerli ikinci fiyat (ör. happy hour). Saatler restoranın yerel saatidir.
ALTER TABLE products ADD COLUMN timed_price numeric(10, 2);
ALTER TABLE products ADD COLUMN timed_start time;
ALTER TABLE products ADD COLUMN timed_end time;
ALTER TABLE products ADD CONSTRAINT products_timed_price_complete
    CHECK ((timed_price IS NULL AND timed_start IS NULL AND timed_end IS NULL)
        OR (timed_price IS NOT NULL AND timed_start IS NOT NULL AND timed_end IS NOT NULL));
