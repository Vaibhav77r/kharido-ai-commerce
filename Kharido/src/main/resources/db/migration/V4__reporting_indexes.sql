create index visits_by_date on visits(viewed,product);
create index outstanding on events(sent,attempts,id);
create index buyer_members on members(active,staff);
create index refund_queue on purchases(status,payment);
update products set name='Gucci Bloom Eau de Parfum' where id=17 and name='Gucci Bloom Eau de';
