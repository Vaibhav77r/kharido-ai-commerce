insert into brands values ('Pulse');
update products set brand='Pulse',mrp=price+500 where id=1;
insert into brands values ('Orbit');
update products set brand='Orbit',mrp=price+500 where id=2;
insert into brands values ('Studio');
update products set brand='Studio',mrp=price+500 where id=3;
insert into brands values ('Air');
update products set brand='Air',mrp=price+500 where id=4;
insert into brands values ('Type');
update products set brand='Type',mrp=price+500 where id=5;
insert into brands values ('Glide');
update products set brand='Glide',mrp=price+500 where id=6;
insert into brands values ('Evergreen');
update products set brand='Evergreen',mrp=price+500 where id=7;
insert into brands values ('Metro');
update products set brand='Metro',mrp=price+500 where id=8;
insert into brands values ('Boom');
update products set brand='Boom',mrp=price+500 where id=9;
insert into brands values ('Monitor');
update products set brand='Monitor',mrp=price+500 where id=10;
insert into brands values ('Slate');
update products set brand='Slate',mrp=price+500 where id=11;
insert into brands values ('Focus');
update products set brand='Focus',mrp=price+500 where id=12;
insert into brands values ('Apple');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (13,'AirPods Max','Audio','Apple',44900,62899,24,'The Apple AirPods Max in Silver are premium over-ear headphones with high-fidelity audio, adaptive EQ, and active noise cancellation. Experience immersive sound in style.','Type: Electronics · Over-ear headphones
Warranty: No warranty
Model: MOB-APP-APP-101',cast(current_date+7 as timestamp));
insert into photos values (13,0,'/catalog/101-0.webp');
insert into variants values(13,'Silver',24);
insert into reviews(product,author,stars,body) values (13,'Henry Adams',5,'Excellent quality!');
insert into reviews(product,author,stars,body) values (13,'Elijah Cruz',4,'Very happy with my purchase!');
insert into reviews(product,author,stars,body) values (13,'William Lopez',4,'Would buy again!');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (14,'Apple Watch Series 4','Wearables','Apple',19999,24999,24,'The Apple Watch Series 4 in Gold is a stylish and advanced smartwatch with features like heart rate monitoring, fitness tracking, and a beautiful Retina display.','Type: Electronics · Smartwatches
Warranty: 6 months warranty
Model: MOB-APP-APP-106',cast(current_date+7 as timestamp));
insert into photos values (14,0,'/catalog/106-0.webp');
insert into photos values (14,1,'/catalog/106-1.webp');
insert into photos values (14,2,'/catalog/106-2.webp');
insert into variants values(14,'Small strap',12);
insert into variants values(14,'Large strap',12);
insert into reviews(product,author,stars,body) values (14,'Chloe Morales',3,'Very unhappy with my purchase!');
insert into reviews(product,author,stars,body) values (14,'Ava Harrison',4,'Fast shipping!');
insert into reviews(product,author,stars,body) values (14,'Nicholas Bailey',4,'Would buy again!');
insert into categories values ('Electronics');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (15,'Apple iPhone 13 Pro','Electronics','Apple',48999,81299,24,'The iPhone 13 Pro is a cutting-edge smartphone with a powerful camera system, high-performance chip, and stunning display. It offers advanced features for users who demand top-notch technology.','Type: Smartphones · Apple
Warranty: 3 year warranty
Model: SMA-APP-IPH-123',cast(current_date+7 as timestamp));
insert into photos values (15,0,'/catalog/123-0.webp');
insert into photos values (15,1,'/catalog/123-1.webp');
insert into photos values (15,2,'/catalog/123-2.webp');
insert into variants values(15,'128 GB',12);
insert into variants values(15,'256 GB',12);
insert into reviews(product,author,stars,body) values (15,'Christian Perez',5,'Would buy again!');
insert into reviews(product,author,stars,body) values (15,'Liam Gonzalez',3,'Not worth the price!');
insert into reviews(product,author,stars,body) values (15,'Tristan Scott',5,'Very satisfied!');
insert into categories values ('Fashion');
insert into brands values ('Puma');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (16,'Puma Future Rider','Fashion','Puma',3399,3999,24,'The Puma Future Rider Trainers offer a blend of retro style and modern comfort. Perfect for casual wear, these trainers provide a fashionable and comfortable option for everyday use.','Type: Footwear · Casual shoes
Warranty: 5 year warranty
Model: MEN-PUM-PUM-090',cast(current_date+7 as timestamp));
insert into photos values (16,0,'/catalog/90-0.webp');
insert into photos values (16,1,'/catalog/90-1.webp');
insert into photos values (16,2,'/catalog/90-2.webp');
insert into variants values(16,'UK 7',8);
insert into variants values(16,'UK 8',8);
insert into variants values(16,'UK 9',8);
insert into reviews(product,author,stars,body) values (16,'Jackson Morales',5,'Highly impressed!');
insert into reviews(product,author,stars,body) values (16,'Sophia Jones',1,'Very disappointed!');
insert into reviews(product,author,stars,body) values (16,'Logan Torres',5,'Very pleased!');
insert into categories values ('Beauty');
insert into brands values ('Gucci');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (17,'Gucci Bloom Eau de','Beauty','Gucci',6799,9199,24,'Gucci Bloom by Gucci is a floral and captivating fragrance, with notes of tuberose, jasmine, and Rangoon creeper. It''s a modern and romantic scent.','Type: Fragrances · Perfumes
Warranty: 6 months warranty
Model: FRA-GUC-GUC-010',cast(current_date+7 as timestamp));
insert into photos values (17,0,'/catalog/10-0.webp');
insert into photos values (17,1,'/catalog/10-1.webp');
insert into photos values (17,2,'/catalog/10-2.webp');
insert into variants values(17,'Standard',24);
insert into reviews(product,author,stars,body) values (17,'Cameron Perez',1,'Very dissatisfied!');
insert into reviews(product,author,stars,body) values (17,'Daniel Cook',5,'Very happy with my purchase!');
insert into reviews(product,author,stars,body) values (17,'Addison Wright',4,'Highly impressed!');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (18,'Apple MacBook Pro 14 Inch Space Grey','Workspace','Apple',154900,216899,24,'The MacBook Pro 14 Inch in Space Grey is a powerful and sleek laptop, featuring Apple''s M1 Pro chip for exceptional performance and a stunning Retina display.','Type: Laptops · Apple
Warranty: 3 year warranty
Model: LAP-APP-APP-078',null);
insert into photos values (18,0,'/catalog/78-0.webp');
insert into photos values (18,1,'/catalog/78-1.webp');
insert into photos values (18,2,'/catalog/78-2.webp');
insert into variants values(18,'Standard',24);
insert into reviews(product,author,stars,body) values (18,'Hazel Evans',5,'Very happy with my purchase!');
insert into reviews(product,author,stars,body) values (18,'Christopher West',5,'Very happy with my purchase!');
insert into reviews(product,author,stars,body) values (18,'Aubrey Garcia',4,'Very satisfied!');
insert into brands values ('Nike');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (19,'Nike Air Jordan 1 Red And Black','Fashion','Nike',9499,11899,24,'The Nike Air Jordan 1 in Red and Black is an iconic basketball sneaker known for its stylish design and high-performance features, making it a favorite among sneaker enthusiasts and athletes.','Type: Footwear · Athletic shoes
Warranty: 1 year warranty
Model: MEN-NIK-NIK-088',cast(current_date+7 as timestamp));
insert into photos values (19,0,'/catalog/88-0.webp');
insert into photos values (19,1,'/catalog/88-1.webp');
insert into photos values (19,2,'/catalog/88-2.webp');
insert into variants values(19,'UK 7',8);
insert into variants values(19,'UK 8',8);
insert into variants values(19,'UK 9',8);
insert into reviews(product,author,stars,body) values (19,'Elena Long',5,'Highly impressed!');
insert into reviews(product,author,stars,body) values (19,'Addison Wright',4,'Very happy with my purchase!');
insert into reviews(product,author,stars,body) values (19,'Mason Wright',1,'Waste of money!');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (20,'HomePod mini','Audio','Apple',7999,13299,24,'The Apple HomePod Mini in Cosmic Grey is a compact smart speaker that delivers impressive audio and integrates seamlessly with the Apple ecosystem for a smart home experience.','Type: Electronics · Smart speakers
Warranty: 3 months warranty
Model: MOB-APP-APP-103',cast(current_date+7 as timestamp));
insert into photos values (20,0,'/catalog/103-0.webp');
insert into variants values(20,'Standard',24);
insert into reviews(product,author,stars,body) values (20,'Max Russell',5,'Great product!');
insert into reviews(product,author,stars,body) values (20,'Isaac Lawrence',3,'Would not buy again!');
insert into reviews(product,author,stars,body) values (20,'Avery Carter',4,'Very pleased!');
insert into categories values ('Home & Living');
insert into brands values ('Nest');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (21,'Plant Pot','Home & Living','Nest',799,899,24,'The Plant Pot is a stylish container for your favorite plants. With a sleek design, it complements your indoor or outdoor garden, adding a modern touch to your plant display.','Type: Home decor · Plant accessories
Warranty: Lifetime warranty
Model: HOM-BRD-PLA-046',cast(current_date+7 as timestamp));
insert into photos values (21,0,'/catalog/46-0.webp');
insert into photos values (21,1,'/catalog/46-1.webp');
insert into photos values (21,2,'/catalog/46-2.webp');
insert into variants values(21,'Standard',24);
insert into reviews(product,author,stars,body) values (21,'Vivian Carter',4,'Fast shipping!');
insert into reviews(product,author,stars,body) values (21,'Ella Adams',5,'Very satisfied!');
insert into reviews(product,author,stars,body) values (21,'Liam Smith',3,'Poor quality!');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (22,'Apple Airpods','Audio','Apple',9999,13499,24,'The Apple Airpods offer a seamless wireless audio experience. With easy pairing, high-quality sound, and Siri integration, they are perfect for on-the-go listening.','Type: Electronics · Wireless earphones
Warranty: 3 year warranty
Model: MOB-APP-APP-100',null);
insert into photos values (22,0,'/catalog/100-0.webp');
insert into photos values (22,1,'/catalog/100-1.webp');
insert into photos values (22,2,'/catalog/100-2.webp');
insert into variants values(22,'Standard',24);
insert into reviews(product,author,stars,body) values (22,'Christopher West',3,'Would not buy again!');
insert into reviews(product,author,stars,body) values (22,'Emma Wilson',5,'Great product!');
insert into reviews(product,author,stars,body) values (22,'Xavier Wright',4,'Excellent quality!');
insert into brands values ('Annibale Colombo');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (23,'Annibale Colombo Sofa','Home & Living','Annibale Colombo',42999,60199,24,'The Annibale Colombo Sofa is a sophisticated and comfortable seating option, featuring exquisite design and premium upholstery for your living room.','Type: Furniture · Sofas
Warranty: Lifetime warranty
Model: FUR-ANN-ANN-012',null);
insert into photos values (23,0,'/catalog/12-0.webp');
insert into photos values (23,1,'/catalog/12-1.webp');
insert into photos values (23,2,'/catalog/12-2.webp');
insert into variants values(23,'Standard',24);
insert into reviews(product,author,stars,body) values (23,'Christian Perez',3,'Very unhappy with my purchase!');
insert into reviews(product,author,stars,body) values (23,'Lillian Bishop',5,'Fast shipping!');
insert into reviews(product,author,stars,body) values (23,'Lillian Simmons',1,'Poor quality!');
insert into brands values ('Fashion Timepieces');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (24,'Brown Leather Belt Watch','Wearables','Fashion Timepieces',1599,1999,24,'The Brown Leather Belt Watch is a stylish timepiece with a classic design. Featuring a genuine leather strap and a sleek dial, it adds a touch of sophistication to your look.','Type: Watches · Leather watches
Warranty: 1 year warranty
Model: MEN-FAS-BRO-093',null);
insert into photos values (24,0,'/catalog/93-0.webp');
insert into photos values (24,1,'/catalog/93-1.webp');
insert into photos values (24,2,'/catalog/93-2.webp');
insert into variants values(24,'Small strap',12);
insert into variants values(24,'Large strap',12);
insert into reviews(product,author,stars,body) values (24,'James Garcia',1,'Very unhappy with my purchase!');
insert into reviews(product,author,stars,body) values (24,'Avery Barnes',4,'Fast shipping!');
insert into reviews(product,author,stars,body) values (24,'David Martinez',4,'Would buy again!');
insert into brands values ('Oppo');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (25,'Oppo F19 Pro Plus','Electronics','Oppo',16999,28199,24,'The Oppo F19 Pro Plus is a feature-rich smartphone with a focus on camera capabilities. It boasts advanced photography features and a powerful performance for a premium user experience.','Type: Smartphones · Oppo
Warranty: 3 year warranty
Model: SMA-OPP-OPP-126',null);
insert into photos values (25,0,'/catalog/126-0.webp');
insert into photos values (25,1,'/catalog/126-1.webp');
insert into photos values (25,2,'/catalog/126-2.webp');
insert into variants values(25,'128 GB',12);
insert into variants values(25,'256 GB',12);
insert into reviews(product,author,stars,body) values (25,'Emily Johnson',5,'Very happy with my purchase!');
insert into reviews(product,author,stars,body) values (25,'Jaxon Barnes',5,'Highly recommended!');
insert into reviews(product,author,stars,body) values (25,'Nova Cooper',4,'Would buy again!');
insert into brands values ('Huawei');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (26,'Huawei Matebook X Pro','Workspace','Huawei',55990,66099,24,'The Huawei Matebook X Pro is a slim and stylish laptop with a high-resolution touchscreen display, offering a premium experience for users on the go.','Type: Laptops
Warranty: No warranty
Model: LAP-HUA-HUA-080',null);
insert into photos values (26,0,'/catalog/80-0.webp');
insert into photos values (26,1,'/catalog/80-1.webp');
insert into photos values (26,2,'/catalog/80-2.webp');
insert into variants values(26,'Standard',24);
insert into reviews(product,author,stars,body) values (26,'Evan Wright',4,'Very satisfied!');
insert into reviews(product,author,stars,body) values (26,'Hunter Gordon',4,'Very happy with my purchase!');
insert into reviews(product,author,stars,body) values (26,'William Gonzalez',1,'Not worth the price!');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (27,'Boxed Blender','Home & Living','Nest',2399,3199,24,'The Boxed Blender is a powerful and compact blender perfect for smoothies, shakes, and more. Its convenient design and multiple functions make it a versatile kitchen appliance.','Type: Kitchen appliances · Blenders
Warranty: 5 year warranty
Model: KIT-BRD-BOX-051',cast(current_date+7 as timestamp));
insert into photos values (27,0,'/catalog/51-0.webp');
insert into photos values (27,1,'/catalog/51-1.webp');
insert into photos values (27,2,'/catalog/51-2.webp');
insert into variants values(27,'Standard',24);
insert into reviews(product,author,stars,body) values (27,'Ella Adams',5,'Very pleased!');
insert into reviews(product,author,stars,body) values (27,'Ruby Andrews',5,'Would buy again!');
insert into reviews(product,author,stars,body) values (27,'Aurora Lawson',5,'Very happy with my purchase!');
insert into categories values ('Sports');
insert into brands values ('Arena');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (28,'Cricket Helmet','Sports','Arena',1299,1799,24,'The Cricket Helmet is a protective headgear worn by cricket players, especially batsmen and wicketkeepers. It provides protection against fast bowling and bouncers.','Type: Sports equipment · Cricket
Warranty: Lifetime warranty
Model: SPO-BRD-CRI-144',null);
insert into photos values (28,0,'/catalog/144-0.webp');
insert into photos values (28,1,'/catalog/144-1.webp');
insert into photos values (28,2,'/catalog/144-2.webp');
insert into variants values(28,'Standard',24);
insert into reviews(product,author,stars,body) values (28,'Henry Turner',5,'Great value for money!');
insert into reviews(product,author,stars,body) values (28,'Maya Reed',4,'Excellent quality!');
insert into reviews(product,author,stars,body) values (28,'Avery Perez',4,'Very pleased!');
insert into brands values ('Dell');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (29,'New DELL XPS 13 9300 Laptop','Workspace','Dell',89999,112499,24,'The New DELL XPS 13 9300 Laptop is a compact and powerful device, featuring a virtually borderless InfinityEdge display and high-end performance for various tasks.','Type: Laptops
Warranty: 2 year warranty
Model: LAP-DEL-DEL-082',cast(current_date+7 as timestamp));
insert into photos values (29,0,'/catalog/82-0.webp');
insert into photos values (29,1,'/catalog/82-1.webp');
insert into photos values (29,2,'/catalog/82-2.webp');
insert into variants values(29,'Standard',24);
insert into reviews(product,author,stars,body) values (29,'Charlotte Lopez',3,'Poor quality!');
insert into reviews(product,author,stars,body) values (29,'Alice Smith',4,'Very satisfied!');
insert into reviews(product,author,stars,body) values (29,'Ava Taylor',2,'Disappointing product!');
insert into brands values ('Fashion Shades');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (30,'Black Sun Glasses','Fashion','Fashion Shades',999,1699,24,'The Black Sun Glasses are a classic and stylish choice, featuring a sleek black frame and tinted lenses. They provide both UV protection and a fashionable look.','Type: Eyewear · Sunglasses
Warranty: No warranty
Model: SUN-FAS-BLA-154',null);
insert into photos values (30,0,'/catalog/154-0.webp');
insert into photos values (30,1,'/catalog/154-1.webp');
insert into photos values (30,2,'/catalog/154-2.webp');
insert into variants values(30,'Standard',24);
insert into reviews(product,author,stars,body) values (30,'Jonathan Pierce',3,'Would not recommend!');
insert into reviews(product,author,stars,body) values (30,'Owen Fisher',2,'Disappointing product!');
insert into reviews(product,author,stars,body) values (30,'Samantha Martinez',4,'Very happy with my purchase!');
insert into brands values ('Urban Chic');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (31,'White Faux Leather Backpack','Lifestyle','Urban Chic',1699,1999,24,'The White Faux Leather Backpack is a trendy and practical backpack for the modern woman. With a sleek white design and ample storage space, it''s perfect for both casual and on-the-go styles.','Type: Fashion accessories · Backpacks
Warranty: 2 year warranty
Model: WOM-URB-WHI-175',null);
insert into photos values (31,0,'/catalog/175-0.webp');
insert into photos values (31,1,'/catalog/175-1.webp');
insert into photos values (31,2,'/catalog/175-2.webp');
insert into variants values(31,'Standard',24);
insert into reviews(product,author,stars,body) values (31,'Ava Harrison',4,'Awesome product!');
insert into reviews(product,author,stars,body) values (31,'Liam Garcia',1,'Not as described!');
insert into reviews(product,author,stars,body) values (31,'Cameron Perez',5,'Great value for money!');
insert into brands values ('Heshe');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (32,'Heshe Women''s Leather Bag','Lifestyle','Heshe',2599,3499,24,'The Heshe Women''s Leather Bag is a luxurious and high-quality leather bag for the sophisticated woman. With a timeless design and durable craftsmanship, it''s a versatile accessory.','Type: Fashion accessories · Leather bags
Warranty: 5 year warranty
Model: WOM-HES-HES-173',null);
insert into photos values (32,0,'/catalog/173-0.webp');
insert into photos values (32,1,'/catalog/173-1.webp');
insert into photos values (32,2,'/catalog/173-2.webp');
insert into variants values(32,'Standard',24);
insert into reviews(product,author,stars,body) values (32,'Hunter Gordon',5,'Excellent quality!');
insert into reviews(product,author,stars,body) values (32,'Mason Parker',4,'Awesome product!');
insert into reviews(product,author,stars,body) values (32,'William Gonzalez',4,'Awesome product!');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (33,'House Showpiece Plant','Home & Living','Nest',499,699,24,'The House Showpiece Plant is an artificial plant that brings a touch of nature to your home without the need for maintenance. It adds greenery and style to any space.','Type: Home decor · Artificial plants
Warranty: 1 year warranty
Model: HOM-BRD-HOU-045',null);
insert into photos values (33,0,'/catalog/45-0.webp');
insert into photos values (33,1,'/catalog/45-1.webp');
insert into photos values (33,2,'/catalog/45-2.webp');
insert into variants values(33,'Standard',24);
insert into reviews(product,author,stars,body) values (33,'Natalie Harris',5,'Very happy with my purchase!');
insert into reviews(product,author,stars,body) values (33,'Max Russell',1,'Poor quality!');
insert into reviews(product,author,stars,body) values (33,'Nolan Gonzalez',5,'Very pleased!');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (34,'Microwave Oven','Home & Living','Nest',8299,10399,24,'The Microwave Oven is a versatile kitchen appliance for quick and efficient cooking, reheating, and defrosting. Its compact size makes it suitable for various kitchen setups.','Type: Kitchen appliances · Microwaves
Warranty: 1 year warranty
Model: KIT-BRD-MIC-066',null);
insert into photos values (34,0,'/catalog/66-0.webp');
insert into photos values (34,1,'/catalog/66-1.webp');
insert into photos values (34,2,'/catalog/66-2.webp');
insert into variants values(34,'Standard',24);
insert into reviews(product,author,stars,body) values (34,'Nora Russell',3,'Very dissatisfied!');
insert into reviews(product,author,stars,body) values (34,'Alice Smith',4,'Fast shipping!');
insert into reviews(product,author,stars,body) values (34,'Ethan Fletcher',2,'Very disappointed!');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (35,'Baseball Glove','Sports','Arena',1899,3199,24,'The Baseball Glove is a protective glove worn by baseball players. It is designed to catch and field the baseball, providing players with comfort and control during the game.','Type: Sports equipment · Baseball
Warranty: Lifetime warranty
Model: SPO-BRD-BAS-139',null);
insert into photos values (35,0,'/catalog/139-0.webp');
insert into photos values (35,1,'/catalog/139-1.webp');
insert into photos values (35,2,'/catalog/139-2.webp');
insert into variants values(35,'Standard',24);
insert into reviews(product,author,stars,body) values (35,'Hazel Gardner',1,'Very unhappy with my purchase!');
insert into reviews(product,author,stars,body) values (35,'Scarlett Wright',4,'Great value for money!');
insert into reviews(product,author,stars,body) values (35,'Nathan Reed',3,'Would not recommend!');
insert into brands values ('Samsung');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (36,'Samsung Galaxy Tab S8 Plus Grey','Electronics','Samsung',39999,47199,24,'The Samsung Galaxy Tab S8 Plus in Grey is a high-performance Android tablet by Samsung. With a large AMOLED display, powerful processor, and S Pen support, it''s ideal for productivity and entertainment.','Type: Electronics · Tablets
Warranty: 3 months warranty
Model: TAB-SAM-SAM-160',null);
insert into photos values (36,0,'/catalog/160-0.webp');
insert into photos values (36,1,'/catalog/160-1.webp');
insert into photos values (36,2,'/catalog/160-2.webp');
insert into variants values(36,'128 GB',12);
insert into variants values(36,'256 GB',12);
insert into reviews(product,author,stars,body) values (36,'Christopher West',5,'Highly impressed!');
insert into reviews(product,author,stars,body) values (36,'Owen Sullivan',2,'Disappointing product!');
insert into reviews(product,author,stars,body) values (36,'Aria Roberts',2,'Very disappointed!');
insert into brands values ('Calvin Klein');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (37,'Calvin Klein CK One','Beauty','Calvin Klein',2999,3999,24,'CK One by Calvin Klein is a classic unisex fragrance, known for its fresh and clean scent. It''s a versatile fragrance suitable for everyday wear.','Type: Fragrances · Perfumes
Warranty: 1 week warranty
Model: FRA-CAL-CAL-006',null);
insert into photos values (37,0,'/catalog/6-0.webp');
insert into photos values (37,1,'/catalog/6-1.webp');
insert into photos values (37,2,'/catalog/6-2.webp');
insert into variants values(37,'Standard',24);
insert into reviews(product,author,stars,body) values (37,'Layla Young',2,'Very disappointed!');
insert into reviews(product,author,stars,body) values (37,'Daniel Cook',4,'Fast shipping!');
insert into reviews(product,author,stars,body) values (37,'Jacob Cooper',3,'Not as described!');
insert into brands values ('Classic Wear');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (38,'Man Plaid Shirt','Fashion','Classic Wear',1299,1799,24,'The Man Plaid Shirt is a timeless and versatile men''s shirt with a classic plaid pattern. Its comfortable fit and casual style make it a wardrobe essential for various occasions.','Type: Clothing · Men''s shirts
Warranty: 1 week warranty
Model: MEN-CLA-PLA-085',null);
insert into photos values (38,0,'/catalog/85-0.webp');
insert into photos values (38,1,'/catalog/85-1.webp');
insert into photos values (38,2,'/catalog/85-2.webp');
insert into variants values(38,'S',6);
insert into variants values(38,'M',6);
insert into variants values(38,'L',6);
insert into variants values(38,'XL',6);
insert into reviews(product,author,stars,body) values (38,'Aubrey Wagner',3,'Disappointing product!');
insert into reviews(product,author,stars,body) values (38,'Evan Reed',4,'Awesome product!');
insert into reviews(product,author,stars,body) values (38,'Evelyn Gonzalez',2,'Very disappointed!');
insert into brands values ('Street');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (39,'Girl Summer Dress','Fashion','Street',1399,1699,24,'The Girl Summer Dress is a cute and breezy dress designed for warm weather. With playful patterns and lightweight fabric, it''s perfect for keeping cool and stylish during the summer.','Type: Clothing · Girls'' dresses
Warranty: Lifetime warranty
Model: TOP-BRD-GIR-163',null);
insert into photos values (39,0,'/catalog/163-0.webp');
insert into photos values (39,1,'/catalog/163-1.webp');
insert into photos values (39,2,'/catalog/163-2.webp');
insert into variants values(39,'S',6);
insert into variants values(39,'M',6);
insert into variants values(39,'L',6);
insert into variants values(39,'XL',6);
insert into reviews(product,author,stars,body) values (39,'Mason Pearson',5,'Excellent quality!');
insert into reviews(product,author,stars,body) values (39,'Aubrey Garcia',4,'Great product!');
insert into reviews(product,author,stars,body) values (39,'Charlotte Davis',4,'Very satisfied!');
insert into brands values ('Fashion Co.');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (40,'Women''s Wrist Watch','Wearables','Fashion Co.',2799,4599,24,'The Women''s Wrist Watch is a versatile and fashionable timepiece for everyday wear. With a comfortable strap and a simple yet elegant design, it complements various styles.','Type: Watches · Women''s watches
Warranty: 1 year warranty
Model: WOM-FAS-WOM-194',null);
insert into photos values (40,0,'/catalog/194-0.webp');
insert into photos values (40,1,'/catalog/194-1.webp');
insert into photos values (40,2,'/catalog/194-2.webp');
insert into variants values(40,'Small strap',12);
insert into variants values(40,'Large strap',12);
insert into reviews(product,author,stars,body) values (40,'Harper Kelly',4,'Very happy with my purchase!');
insert into reviews(product,author,stars,body) values (40,'Gabriel Bailey',5,'Highly recommended!');
insert into reviews(product,author,stars,body) values (40,'Natalie Price',5,'Fast shipping!');
insert into brands values ('Fashion Trends');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (41,'Blue & Black Check Shirt','Fashion','Fashion Trends',1299,1499,24,'The Blue & Black Check Shirt is a stylish and comfortable men''s shirt featuring a classic check pattern. Made from high-quality fabric, it''s suitable for both casual and semi-formal occasions.','Type: Clothing · Men''s shirts
Warranty: 3 year warranty
Model: MEN-FAS-BLU-083',null);
insert into photos values (41,0,'/catalog/83-0.webp');
insert into photos values (41,1,'/catalog/83-1.webp');
insert into photos values (41,2,'/catalog/83-2.webp');
insert into variants values(41,'S',6);
insert into variants values(41,'M',6);
insert into variants values(41,'L',6);
insert into variants values(41,'XL',6);
insert into reviews(product,author,stars,body) values (41,'Logan Lee',1,'Waste of money!');
insert into reviews(product,author,stars,body) values (41,'Zachary Lee',5,'Very satisfied!');
insert into reviews(product,author,stars,body) values (41,'Aurora Rodriguez',4,'Fast shipping!');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (42,'iPad Mini 2021 Starlight','Electronics','Apple',42999,57999,24,'The iPad Mini 2021 in Starlight is a compact and powerful tablet from Apple. Featuring a stunning Retina display, powerful A-series chip, and a sleek design, it offers a premium tablet experience.','Type: Electronics · Tablets
Warranty: 2 year warranty
Model: TAB-APP-IPA-159',null);
insert into photos values (42,0,'/catalog/159-0.webp');
insert into photos values (42,1,'/catalog/159-1.webp');
insert into photos values (42,2,'/catalog/159-2.webp');
insert into variants values(42,'128 GB',12);
insert into variants values(42,'256 GB',12);
insert into reviews(product,author,stars,body) values (42,'Eleanor Collins',4,'Highly impressed!');
insert into reviews(product,author,stars,body) values (42,'Leo Rivera',5,'Very happy with my purchase!');
insert into reviews(product,author,stars,body) values (42,'Carter Rivera',4,'Would buy again!');
insert into brands values ('Olay');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (43,'Olay Ultra Moisture Shea Butter Body Wash','Beauty','Olay',499,699,24,'Olay Ultra Moisture Shea Butter Body Wash is a luxurious body wash that hydrates and nourishes your skin with the moisturizing power of shea butter. Enjoy a rich lather and silky-smooth skin.','Type: Personal care · Body wash
Warranty: 1 year warranty
Model: SKI-OLA-OLA-119',null);
insert into photos values (43,0,'/catalog/119-0.webp');
insert into photos values (43,1,'/catalog/119-1.webp');
insert into photos values (43,2,'/catalog/119-2.webp');
insert into variants values(43,'Standard',24);
insert into reviews(product,author,stars,body) values (43,'Abigail Rivera',4,'Very satisfied!');
insert into reviews(product,author,stars,body) values (43,'Hunter Gordon',4,'Great value for money!');
insert into reviews(product,author,stars,body) values (43,'Zoe Bennett',4,'Very pleased!');
insert into brands values ('Knoll');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (44,'Knoll Saarinen Executive Conference Chair','Home & Living','Knoll',16999,21199,24,'The Knoll Saarinen Executive Conference Chair is a modern and ergonomic chair, perfect for your office or conference room with its timeless design.','Type: Furniture · Office chairs
Warranty: 2 year warranty
Model: FUR-KNO-KNO-014',null);
insert into photos values (44,0,'/catalog/14-0.webp');
insert into photos values (44,1,'/catalog/14-1.webp');
insert into photos values (44,2,'/catalog/14-2.webp');
insert into variants values(44,'Standard',24);
insert into reviews(product,author,stars,body) values (44,'Ella Cook',2,'Waste of money!');
insert into reviews(product,author,stars,body) values (44,'Clara Berry',2,'Very dissatisfied!');
insert into reviews(product,author,stars,body) values (44,'Elena Long',5,'Would buy again!');
insert into brands values ('Dolce & Gabbana');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (45,'Dolce Shine Eau de','Beauty','Dolce & Gabbana',5299,8799,24,'Dolce Shine by Dolce & Gabbana is a vibrant and fruity fragrance, featuring notes of mango, jasmine, and blonde woods. It''s a joyful and youthful scent.','Type: Fragrances · Perfumes
Warranty: 3 year warranty
Model: FRA-DOL-DOL-009',null);
insert into photos values (45,0,'/catalog/9-0.webp');
insert into photos values (45,1,'/catalog/9-1.webp');
insert into photos values (45,2,'/catalog/9-2.webp');
insert into variants values(45,'Standard',24);
insert into reviews(product,author,stars,body) values (45,'Mateo Bennett',4,'Would buy again!');
insert into reviews(product,author,stars,body) values (45,'Nolan Gonzalez',4,'Highly recommended!');
insert into reviews(product,author,stars,body) values (45,'Aurora Lawson',5,'Very happy with my purchase!');
insert into brands values ('Realme');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (46,'Realme C35','Electronics','Realme',11999,14199,24,'The Realme C35 is a budget-friendly smartphone with a focus on providing essential features for everyday use. It offers a reliable performance and user-friendly experience.','Type: Smartphones · Realme
Warranty: 3 year warranty
Model: SMA-REA-REA-128',null);
insert into photos values (46,0,'/catalog/128-0.webp');
insert into photos values (46,1,'/catalog/128-1.webp');
insert into photos values (46,2,'/catalog/128-2.webp');
insert into variants values(46,'128 GB',12);
insert into variants values(46,'256 GB',12);
insert into reviews(product,author,stars,body) values (46,'Penelope King',4,'Great product!');
insert into reviews(product,author,stars,body) values (46,'Asher Scott',2,'Very unhappy with my purchase!');
insert into reviews(product,author,stars,body) values (46,'Henry Adams',4,'Highly impressed!');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (47,'Electric Stove','Home & Living','Nest',3199,4299,24,'The Electric Stove provides a portable and efficient cooking solution. Ideal for small kitchens or as an additional cooking surface for various culinary needs.','Type: Kitchen appliances · Cooktops
Warranty: 2 year warranty
Model: KIT-BRD-ELE-056',null);
insert into photos values (47,0,'/catalog/56-0.webp');
insert into photos values (47,1,'/catalog/56-1.webp');
insert into photos values (47,2,'/catalog/56-2.webp');
insert into variants values(47,'Standard',24);
insert into reviews(product,author,stars,body) values (47,'Ava Harris',1,'Would not recommend!');
insert into reviews(product,author,stars,body) values (47,'Liam Smith',2,'Very dissatisfied!');
insert into reviews(product,author,stars,body) values (47,'Christian Perez',4,'Very pleased!');
insert into brands values ('Vivo');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (48,'Vivo X21','Electronics','Vivo',24999,34999,24,'The Vivo X21 is a premium smartphone with a focus on cutting-edge technology. It features an in-display fingerprint sensor, a high-resolution display, and advanced camera capabilities.','Type: Smartphones · Vivo
Warranty: 1 year warranty
Model: SMA-VIV-VIV-136',null);
insert into photos values (48,0,'/catalog/136-0.webp');
insert into photos values (48,1,'/catalog/136-1.webp');
insert into photos values (48,2,'/catalog/136-2.webp');
insert into variants values(48,'128 GB',12);
insert into variants values(48,'256 GB',12);
insert into reviews(product,author,stars,body) values (48,'Liam Gonzalez',4,'Very pleased!');
insert into reviews(product,author,stars,body) values (48,'Aurora Barnes',4,'Fast shipping!');
insert into reviews(product,author,stars,body) values (48,'Evelyn Walker',2,'Not as described!');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (49,'Tennis Racket','Sports','Arena',1799,2199,24,'The Tennis Racket is an essential piece of equipment used in the sport of tennis. It features a frame with strings and a grip, allowing players to hit the tennis ball.','Type: Sports equipment · Tennis
Warranty: 5 year warranty
Model: SPO-BRD-TEN-152',null);
insert into photos values (49,0,'/catalog/152-0.webp');
insert into variants values(49,'Standard',24);
insert into reviews(product,author,stars,body) values (49,'Mason Parker',3,'Poor quality!');
insert into reviews(product,author,stars,body) values (49,'Gabriel Bailey',5,'Highly impressed!');
insert into reviews(product,author,stars,body) values (49,'Lincoln Kelly',5,'Highly recommended!');
insert into brands values ('Off White');
insert into products(id,name,category,brand,price,mrp,stock,details,specs,deal_until) values (50,'Sports Sneakers Off White & Red','Fashion','Off White',2499,4099,24,'The Sports Sneakers in Off White and Red combine style and functionality, making them a fashionable choice for sports enthusiasts. The red and off-white color combination adds a bold and energetic touch.','Type: Footwear · Athletic shoes
Warranty: 1 week warranty
Model: MEN-OFF-SPO-091',null);
insert into photos values (50,0,'/catalog/91-0.webp');
insert into photos values (50,1,'/catalog/91-1.webp');
insert into photos values (50,2,'/catalog/91-2.webp');
insert into variants values(50,'UK 7',8);
insert into variants values(50,'UK 8',8);
insert into variants values(50,'UK 9',8);
insert into reviews(product,author,stars,body) values (50,'Sadie Morales',4,'Would buy again!');
insert into reviews(product,author,stars,body) values (50,'Julian Newton',5,'Fast shipping!');
insert into reviews(product,author,stars,body) values (50,'Logan Lee',5,'Awesome product!');
