-- Yabancı anahtar sütunlarında indeks yoktu: kategori/etiket/alerjen silinirken Postgres bağlı tabloyu baştan sona tarıyordu.
CREATE INDEX IF NOT EXISTS products_category_idx ON products (category_id);
CREATE INDEX IF NOT EXISTS product_tags_tag_idx ON product_tags (tag_id);
CREATE INDEX IF NOT EXISTS product_allergens_allergen_idx ON product_allergens (allergen_id);
