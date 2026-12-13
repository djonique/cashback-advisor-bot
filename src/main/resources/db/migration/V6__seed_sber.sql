-- ============================================================================
-- V6__seed_sber.sql
-- Финальное состояние справочника «Сбербанк»: банк, привязки
-- категорий, MCC-коды и исключения.
--
-- 34 MCC-категории из правил «СберСпасибо» плюс системная «Все покупки».
-- Пороговые и условные коды не добавляются в bank_excluded_mcc: этот
-- справочник блокирует MCC и в категориях, и в «Все покупки».
-- ============================================================================

-- 1. Банк.
INSERT INTO bank (name, slug, display_order)
VALUES ('Сбербанк', 'sber', 4)
ON CONFLICT (slug) DO NOTHING;

-- 2. Привязка категорий к банку.
INSERT INTO bank_category (bank_id, category_id, local_name)
SELECT b.id, c.id, v.local_name FROM (
    VALUES
    ('all_purchases',          'На все покупки'),
    ('education',              'Образование'),
    ('transport',              'Транспорт'),
    ('taxi',                   'Такси'),
    ('carsharing',             'Аренда авто'),
    ('auto_services',          'Автоуслуги'),
    ('fuel',                   'АЗС'),
    ('pharmacies',             'Аптеки'),
    ('beauty_spa',             'Салоны красоты'),
    ('cosmetics',              'Парфюмерия и косметика'),
    ('home_repair',            'Товары для дома'),
    ('entertainment',          'Хобби и развлечения'),
    ('fitness',                'Фитнес'),
    ('medical_clinics',        'Медицинские услуги'),
    ('supermarkets',           'Супермаркеты'),
    ('electronics',            'Электроника и бытовая техника'),
    ('restaurants',            'Рестораны'),
    ('fastfood',               'Фастфуд'),
    ('flowers',                'Цветы'),
    ('sport_goods',            'Спортивные товары'),
    ('clothes_shoes',          'Одежда и обувь'),
    ('books',                  'Книги'),
    ('kids_goods',             'Товары для детей'),
    ('jewelry',                'Ювелирные изделия'),
    ('vet_pets',               'Питомцы'),
    ('digital_goods',          'Цифровые товары'),
    ('fines',                  'Штрафы ГИБДД'),
    ('utilities',              'За оплату ЖКХ'),
    ('telecom',                'Связь, Интернет и ТВ'),
    ('cinema',                 'Кино и театр'),
    ('auto_parts',             'Автозапчасти'),
    ('cafes',                  'Кафе и рестораны'),
    ('impressions',            'Впечатления'),
    ('taxi_carsharing',        'Такси и каршеринг'),
    ('sport_fitness',          'Спорт и фитнес')
) AS v(category_slug, local_name)
JOIN bank b ON b.slug = 'sber'
JOIN category c ON c.slug = v.category_slug
ON CONFLICT (bank_id, category_id) DO NOTHING;

-- 3. MCC-коды по категориям.
-- Образование
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'education'
CROSS JOIN (VALUES
    ('3990'),('3991'),('8211'),('8220'),('8241'),('8244'),('8249'),('8299'),
    ('8351')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Транспорт
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'transport'
CROSS JOIN (VALUES
    ('4111'),('4131')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Такси
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'taxi'
CROSS JOIN (VALUES
    ('3990'),('4121')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Аренда авто
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'carsharing'
CROSS JOIN (VALUES
    ('3351'),('3352'),('3353'),('3354'),('3355'),('3356'),('3357'),('3358'),
    ('3359'),('3360'),('3361'),('3362'),('3363'),('3364'),('3365'),('3366'),
    ('3367'),('3368'),('3369'),('3370'),('3371'),('3372'),('3373'),('3374'),
    ('3375'),('3376'),('3377'),('3378'),('3379'),('3380'),('3381'),('3382'),
    ('3383'),('3384'),('3385'),('3386'),('3387'),('3388'),('3389'),('3390'),
    ('3391'),('3392'),('3393'),('3394'),('3395'),('3396'),('3397'),('3398'),
    ('3400'),('3401'),('3402'),('3403'),('3404'),('3405'),('3406'),('3407'),
    ('3408'),('3409'),('3410'),('3412'),('3413'),('3414'),('3415'),('3416'),
    ('3417'),('3418'),('3419'),('3420'),('3421'),('3422'),('3423'),('3425'),
    ('3426'),('3427'),('3428'),('3429'),('3430'),('3431'),('3432'),('3433'),
    ('3434'),('3435'),('3436'),('3437'),('3438'),('3439'),('3441'),('3991'),
    ('7512'),('7513'),('7519')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Автоуслуги
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'auto_services'
CROSS JOIN (VALUES
    ('4784'),('5521'),('5551'),('5561'),('5571'),('5592'),('5598'),('5599'),
    ('7511'),('7523'),('7531'),('7534'),('7535'),('7538'),('7542'),('7549')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- АЗС
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'fuel'
CROSS JOIN (VALUES
    ('3990'),('3991'),('5172'),('5541'),('5542'),('5552'),('5983'),('9752')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Аптеки
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'pharmacies'
CROSS JOIN (VALUES
    ('3991'),('5122'),('5912')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Салоны красоты
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'beauty_spa'
CROSS JOIN (VALUES
    ('7230'),('7297'),('7298')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Парфюмерия и косметика
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'cosmetics'
CROSS JOIN (VALUES
    ('5977')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Товары для дома
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'home_repair'
CROSS JOIN (VALUES
    ('0780'),('1520'),('1711'),('1740'),('1750'),('1761'),('1771'),('1799'),
    ('2842'),('5021'),('5039'),('5051'),('5072'),('5074'),('5198'),('5200'),
    ('5211'),('5231'),('5251'),('5261'),('5712'),('5713'),('5714'),('5718'),
    ('5719'),('5950'),('5996'),('5998')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Хобби и развлечения
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'entertainment'
CROSS JOIN (VALUES
    ('4457'),('5733'),('5735'),('5832'),('5937'),('5946'),('5947'),('5949'),
    ('5970'),('5971'),('5972'),('7221'),('7333'),('7395'),('7911'),('7929'),
    ('7932'),('7933'),('7991'),('7993'),('7994'),('7996'),('7998'),('7999')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Фитнес
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'fitness'
CROSS JOIN (VALUES
    ('7941'),('7992'),('7997')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Медицинские услуги
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'medical_clinics'
CROSS JOIN (VALUES
    ('3990'),('4119'),('5975'),('5976'),('8011'),('8021'),('8031'),('8041'),
    ('8042'),('8043'),('8044'),('8049'),('8050'),('8062'),('8071'),('8099')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Супермаркеты
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'supermarkets'
CROSS JOIN (VALUES
    ('3990'),('3991'),('5309'),('5311'),('5331'),('5399'),('5411'),('5412'),
    ('5422'),('5441'),('5451'),('5499'),('5921'),('9751')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Электроника и бытовая техника
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'electronics'
CROSS JOIN (VALUES
    ('3991'),('5065'),('5722'),('5732'),('5997')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Рестораны
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'restaurants'
CROSS JOIN (VALUES
    ('3990'),('3991'),('5462'),('5811'),('5812'),('5813')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Фастфуд
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'fastfood'
CROSS JOIN (VALUES
    ('3990'),('3991'),('5814')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Цветы
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'flowers'
CROSS JOIN (VALUES
    ('3990'),('5193'),('5992')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Спортивные товары
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'sport_goods'
CROSS JOIN (VALUES
    ('5655'),('5940'),('5941')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Одежда и обувь
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'clothes_shoes'
CROSS JOIN (VALUES
    ('5137'),('5139'),('5611'),('5621'),('5631'),('5651'),('5661'),('5681'),
    ('5691'),('5699'),('5931'),('5948'),('7296')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Книги
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'books'
CROSS JOIN (VALUES
    ('2741'),('5111'),('5192'),('5942'),('5943'),('5994')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Товары для детей
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'kids_goods'
CROSS JOIN (VALUES
    ('5641'),('5945')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Ювелирные изделия
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'jewelry'
CROSS JOIN (VALUES
    ('5094'),('5944')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Питомцы
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'vet_pets'
CROSS JOIN (VALUES
    ('0742'),('5995')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Цифровые товары
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'digital_goods'
CROSS JOIN (VALUES
    ('5734'),('5735'),('5815'),('5816'),('5817'),('5818')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Штрафы ГИБДД
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'fines'
CROSS JOIN (VALUES
    ('9222')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- За оплату ЖКХ
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'utilities'
CROSS JOIN (VALUES
    ('4900')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Связь, Интернет и ТВ
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'telecom'
CROSS JOIN (VALUES
    ('4813'),('4814'),('4815'),('4816'),('4821'),('4899'),('7372'),('7375')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Кино и театр
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'cinema'
CROSS JOIN (VALUES
    ('3991'),('7832'),('7833'),('7841'),('7922')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Автозапчасти
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'auto_parts'
CROSS JOIN (VALUES
    ('5013'),('5271'),('5511'),('5531'),('5532'),('5533')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Кафе и рестораны
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'cafes'
CROSS JOIN (VALUES
    ('3990'),('3991'),('5462'),('5811'),('5812'),('5813'),('5814')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Впечатления
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'impressions'
CROSS JOIN (VALUES
    ('3991'),('7832'),('7922'),('7933'),('7991'),('7996'),('7998'),('7999')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Такси и каршеринг
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'taxi_carsharing'
CROSS JOIN (VALUES
    ('3990'),('3991'),('4121'),('7512')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Спорт и фитнес
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'sber'
JOIN category c ON c.id = bc.category_id AND c.slug = 'sport_fitness'
CROSS JOIN (VALUES
    ('5655'),('5940'),('5941'),('7941'),('7992'),('7997')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- 4. Исключения: MCC-коды, по которым банк не начисляет кешбэк.
--    Блокируют MCC и в категориях, и в «Все покупки».
INSERT INTO bank_excluded_mcc (bank_id, mcc_code)
SELECT b.id, v.mcc FROM bank b
CROSS JOIN (VALUES
    ('2791'),('3011'),('4011'),('4112'),('4214'),('4215'),('4468'),('4511'),
    ('4729'),('4785'),('4789'),('4812'),('4829'),('5044'),('5045'),('5046'),
    ('5047'),('5085'),('5099'),('5131'),('5169'),('5199'),('5262'),('5297'),
    ('5298'),('5300'),('5715'),('5933'),('5960'),('5964'),('5968'),('5993'),
    ('6009'),('6010'),('6011'),('6012'),('6050'),('6051'),('6211'),('6300'),
    ('6381'),('6399'),('6529'),('6530'),('6531'),('6532'),('6533'),('6534'),
    ('6535'),('6536'),('6537'),('6538'),('6539'),('6540'),('7011'),('7276'),
    ('7277'),('7311'),('7389'),('7399'),('7800'),('7801'),('7802'),('7995'),
    ('8398'),('8641'),('8651'),('8661'),('8675'),('8699'),('8911'),('8999'),
    ('9211'),('9223'),('9311'),('9313'),('9314'),('9390'),('9399'),('9400'),
    ('9401'),('9402'),('9405'),('9406'),('9754'),('9950'),('9990'),('9991'),
    ('9994'),('9995'),('9996'),('9997'),('9998'),('9999')
) AS v(mcc)
WHERE b.slug = 'sber'
ON CONFLICT (bank_id, mcc_code) DO NOTHING;
