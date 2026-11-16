-- Bir ürün birden fazla kategoride bulunabilir: products.category_id -> product_categories.
create table product_categories (
  product_id  uuid not null references products(id) on delete cascade,
  category_id uuid not null references categories(id) on delete cascade,
  primary key (product_id, category_id)
);

create index product_categories_category_idx on product_categories (category_id);

insert into product_categories (product_id, category_id)
select id, category_id from products where category_id is not null;

-- Kolonla birlikte ona bağlı bileşik FK ve indeksler de düşer.
alter table products drop column category_id;

create index products_restaurant_sort_idx on products (restaurant_id, sort_order);
create index products_public_menu_idx on products (restaurant_id, sort_order) where is_active = true;
