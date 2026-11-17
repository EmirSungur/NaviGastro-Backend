-- Bir ürün birden çok kategoride olabilir; biri "ana kategori"dir. Fiyat yalnızca ana kategoride düzenlenir,
-- yan kategorilerde aynı fiyat salt okunur gösterilir.
alter table products add column primary_category_id uuid references categories(id) on delete set null;

-- Mevcut ürünlerde ana kategori: ürünün kategorileri arasında en çok ürünü olan (eşitlikte sırası en önde olan).
update products p
set primary_category_id = pick.category_id
from (
  select distinct on (pc.product_id) pc.product_id, pc.category_id
  from product_categories pc
  join (select category_id, count(*) as n from product_categories group by category_id) cnt
    on cnt.category_id = pc.category_id
  join categories c on c.id = pc.category_id
  order by pc.product_id, cnt.n desc, c.sort_order asc, c.id
) pick
where pick.product_id = p.id;
