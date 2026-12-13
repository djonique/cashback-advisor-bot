-- ============================================================================
-- V7__seed_yandex.sql
-- Финальное состояние справочника «Яндекс Банк»: банк, привязки
-- категорий, MCC-коды и исключения.
--
-- 25 MCC-категорий из Приложения № 2 плюс системная «Все покупки».
-- Категории без MCC (партнёрские предложения и способы оплаты)
-- в бота не переносятся.
-- ============================================================================

-- 1. Банк.
INSERT INTO bank (name, slug, display_order)
VALUES ('Яндекс Банк', 'yandex', 5)
ON CONFLICT (slug) DO NOTHING;

-- 2. Привязка категорий к банку.
INSERT INTO bank_category (bank_id, category_id, local_name)
SELECT b.id, c.id, v.local_name FROM (
    VALUES
    ('all_purchases',          'На всё'),
    ('education',              'Образование'),
    ('transport',              'Платные дороги и парковки'),
    ('taxi',                   'Яндекс Go'),
    ('auto_services',          'Автоуслуги'),
    ('fuel',                   'АЗС'),
    ('pharmacies',             'Аптеки'),
    ('beauty_spa',             'Красота'),
    ('cosmetics',              'Парфюмерия и косметика'),
    ('home_repair',            'Товары для дома'),
    ('entertainment',          'Развлечения'),
    ('fitness',                'Спорт и фитнес'),
    ('medical_clinics',        'Медицина'),
    ('supermarkets',           'Супермаркеты'),
    ('electronics',            'Электроника и бытовая техника'),
    ('restaurants',            'Кафе, рестораны и бары'),
    ('flowers',                'Цветы'),
    ('clothes_shoes',          'Одежда и обувь'),
    ('books',                  'Книги'),
    ('kids_goods',             'Товары для детей'),
    ('jewelry',                'Ювелирные изделия'),
    ('vet_pets',               'Питомцы'),
    ('cinema',                 'Кино'),
    ('online_cinema',          'Онлайн-кинотеатры'),
    ('local_transport',        'Городской транспорт'),
    ('beauty_salons',          'Салоны красоты')
) AS v(category_slug, local_name)
JOIN bank b ON b.slug = 'yandex'
JOIN category c ON c.slug = v.category_slug
ON CONFLICT (bank_id, category_id) DO NOTHING;

-- 3. MCC-коды по категориям.
-- Образование
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'yandex'
JOIN category c ON c.id = bc.category_id AND c.slug = 'education'
CROSS JOIN (VALUES
    ('8211'),('8220'),('8241'),('8244'),('8249'),('8299'),('8351'),('8493'),
    ('8494')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Платные дороги и парковки
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'yandex'
JOIN category c ON c.id = bc.category_id AND c.slug = 'transport'
CROSS JOIN (VALUES
    ('4784'),('7033'),('7523')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Яндекс Go
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'yandex'
JOIN category c ON c.id = bc.category_id AND c.slug = 'taxi'
CROSS JOIN (VALUES
    ('3990'),('4111'),('4121')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Автоуслуги
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'yandex'
JOIN category c ON c.id = bc.category_id AND c.slug = 'auto_services'
CROSS JOIN (VALUES
    ('5521'),('5531'),('5532'),('5533'),('7531'),('7534'),('7535'),('7538'),
    ('7542')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- АЗС
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'yandex'
JOIN category c ON c.id = bc.category_id AND c.slug = 'fuel'
CROSS JOIN (VALUES
    ('5172'),('5541'),('5542'),('5552'),('5983'),('9752')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Аптеки
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'yandex'
JOIN category c ON c.id = bc.category_id AND c.slug = 'pharmacies'
CROSS JOIN (VALUES
    ('5122'),('5292'),('5295'),('5912')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Красота
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'yandex'
JOIN category c ON c.id = bc.category_id AND c.slug = 'beauty_spa'
CROSS JOIN (VALUES
    ('5977'),('7230'),('7297'),('7298')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Парфюмерия и косметика
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'yandex'
JOIN category c ON c.id = bc.category_id AND c.slug = 'cosmetics'
CROSS JOIN (VALUES
    ('5977')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Товары для дома
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'yandex'
JOIN category c ON c.id = bc.category_id AND c.slug = 'home_repair'
CROSS JOIN (VALUES
    ('0780'),('1520'),('1711'),('1731'),('1740'),('1750'),('1761'),('1771'),
    ('2842'),('5021'),('5039'),('5051'),('5072'),('5074'),('5198'),('5200'),
    ('5211'),('5231'),('5251'),('5261'),('5415'),('5712'),('5713'),('5714'),
    ('5718'),('5719'),('5932'),('5950'),('5996'),('7641'),('7692')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Развлечения
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'yandex'
JOIN category c ON c.id = bc.category_id AND c.slug = 'entertainment'
CROSS JOIN (VALUES
    ('4457'),('7012'),('7221'),('7911'),('7922'),('7929'),('7932'),('7933'),
    ('7991'),('7993'),('7994'),('7996'),('7998'),('7999'),('8664')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Спорт и фитнес
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'yandex'
JOIN category c ON c.id = bc.category_id AND c.slug = 'fitness'
CROSS JOIN (VALUES
    ('5655'),('5940'),('5941'),('7941'),('7992'),('7997')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Медицина
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'yandex'
JOIN category c ON c.id = bc.category_id AND c.slug = 'medical_clinics'
CROSS JOIN (VALUES
    ('4119'),('5975'),('5976'),('8011'),('8021'),('8031'),('8041'),('8042'),
    ('8043'),('8049'),('8050'),('8062'),('8071'),('8099')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Супермаркеты
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'yandex'
JOIN category c ON c.id = bc.category_id AND c.slug = 'supermarkets'
CROSS JOIN (VALUES
    ('5297'),('5298'),('5300'),('5309'),('5331'),('5411'),('5412'),('5422'),
    ('5441'),('5451'),('5499'),('5715')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Электроника и бытовая техника
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'yandex'
JOIN category c ON c.id = bc.category_id AND c.slug = 'electronics'
CROSS JOIN (VALUES
    ('5065'),('5722'),('5732'),('5978'),('5997'),('7379'),('7622'),('7623'),
    ('7629'),('7699')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Кафе, рестораны и бары
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'yandex'
JOIN category c ON c.id = bc.category_id AND c.slug = 'restaurants'
CROSS JOIN (VALUES
    ('5462'),('5811'),('5812'),('5813'),('5814')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Цветы
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'yandex'
JOIN category c ON c.id = bc.category_id AND c.slug = 'flowers'
CROSS JOIN (VALUES
    ('5992')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Одежда и обувь
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'yandex'
JOIN category c ON c.id = bc.category_id AND c.slug = 'clothes_shoes'
CROSS JOIN (VALUES
    ('5137'),('5139'),('5611'),('5621'),('5631'),('5641'),('5651'),('5661'),
    ('5681'),('5691'),('5697'),('5698'),('5699'),('5931'),('5948'),('5949'),
    ('7296')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Книги
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'yandex'
JOIN category c ON c.id = bc.category_id AND c.slug = 'books'
CROSS JOIN (VALUES
    ('2741'),('5111'),('5192'),('5942'),('5994')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Товары для детей
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'yandex'
JOIN category c ON c.id = bc.category_id AND c.slug = 'kids_goods'
CROSS JOIN (VALUES
    ('5945')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Ювелирные изделия
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'yandex'
JOIN category c ON c.id = bc.category_id AND c.slug = 'jewelry'
CROSS JOIN (VALUES
    ('5094'),('5944')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Питомцы
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'yandex'
JOIN category c ON c.id = bc.category_id AND c.slug = 'vet_pets'
CROSS JOIN (VALUES
    ('0742'),('5995')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Кино
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'yandex'
JOIN category c ON c.id = bc.category_id AND c.slug = 'cinema'
CROSS JOIN (VALUES
    ('7829'),('7832'),('7841')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Онлайн-кинотеатры
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'yandex'
JOIN category c ON c.id = bc.category_id AND c.slug = 'online_cinema'
CROSS JOIN (VALUES
    ('7841')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Городской транспорт
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'yandex'
JOIN category c ON c.id = bc.category_id AND c.slug = 'local_transport'
CROSS JOIN (VALUES
    ('4111'),('4131')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Салоны красоты
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'yandex'
JOIN category c ON c.id = bc.category_id AND c.slug = 'beauty_salons'
CROSS JOIN (VALUES
    ('7230'),('7297'),('7298')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- 4. Исключения: MCC-коды, по которым банк не начисляет кешбэк.
--    Блокируют MCC и в категориях, и в «Все покупки».
INSERT INTO bank_excluded_mcc (bank_id, mcc_code)
SELECT b.id, v.mcc FROM bank b
CROSS JOIN (VALUES
    ('1799'),('2791'),('3882'),('3991'),('4011'),('4214'),('4215'),('4225'),
    ('4468'),('4722'),('4789'),('4812'),('4813'),('4814'),('4815'),('4816'),
    ('4821'),('4829'),('4899'),('4900'),('5044'),('5045'),('5046'),('5047'),
    ('5085'),('5099'),('5131'),('5169'),('5193'),('5199'),('5816'),('5817'),
    ('5818'),('5933'),('5960'),('5962'),('5968'),('5972'),('6009'),('6010'),
    ('6011'),('6012'),('6050'),('6051'),('6211'),('6300'),('6399'),('6529'),
    ('6530'),('6531'),('6532'),('6533'),('6534'),('6535'),('6536'),('6537'),
    ('6538'),('6539'),('6540'),('6542'),('6611'),('6740'),('7273'),('7277'),
    ('7299'),('7311'),('7322'),('7372'),('7375'),('7392'),('7393'),('7399'),
    ('7511'),('7800'),('7801'),('7802'),('7995'),('8111'),('8391'),('8398'),
    ('8641'),('8651'),('8661'),('8699'),('8911'),('8999'),('9211'),('9222'),
    ('9223'),('9311'),('9390'),('9399'),('9400'),('9402'),('9406'),('9411'),
    ('9754'),('9999')
) AS v(mcc)
WHERE b.slug = 'yandex'
ON CONFLICT (bank_id, mcc_code) DO NOTHING;
