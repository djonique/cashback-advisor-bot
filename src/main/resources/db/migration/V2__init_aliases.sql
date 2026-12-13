-- ============================================================================
-- V2__init_aliases.sql
-- Базовый справочник категорий и алиасов для текстового поиска.
-- Алиасы хранятся в нижнем регистре: StaticCatalogService приводит их
-- к lower-case при загрузке.
-- ============================================================================

-- 1. Базовый справочник категорий (глобальные названия).
INSERT INTO category (name, slug) VALUES
    ('Все покупки'                     , 'all_purchases'),
    ('Образование'                     , 'education'),
    ('Авиабилеты'                      , 'air_tickets'),
    ('ЖД билеты'                       , 'railway_tickets'),
    ('Отели'                           , 'hotels'),
    ('Транспорт'                       , 'transport'),
    ('Такси'                           , 'taxi'),
    ('Каршеринг'                       , 'carsharing'),
    ('Автоуслуги'                      , 'auto_services'),
    ('Топливо и АЗС'                   , 'fuel'),
    ('Аптеки'                          , 'pharmacies'),
    ('Салоны красоты и SPA'            , 'beauty_spa'),
    ('Косметика'                       , 'cosmetics'),
    ('Дом, ремонт'                     , 'home_repair'),
    ('Искусство'                       , 'art'),
    ('Развлечения'                     , 'entertainment'),
    ('Выставки и музеи'                , 'museums'),
    ('Фитнес'                          , 'fitness'),
    ('Медицинские клиники'             , 'medical_clinics'),
    ('Музыкальные инструменты'         , 'musical_instruments'),
    ('Супермаркеты'                    , 'supermarkets'),
    ('Электроника и бытовая техника'   , 'electronics'),
    ('Рестораны'                       , 'restaurants'),
    ('Фастфуд'                         , 'fastfood'),
    ('Химчистки'                       , 'dry_cleaning'),
    ('Фото/Видео'                      , 'photo_video'),
    ('Цветы'                           , 'flowers'),
    ('Спорттовары'                     , 'sport_goods'),
    ('Одежда, обувь'                   , 'clothes_shoes'),
    ('Книги'                           , 'books'),
    ('Товары для детей'                , 'kids_goods'),
    ('Ювелирные изделия'               , 'jewelry'),
    ('Вет клиники и зоомагазины'       , 'vet_pets'),
    ('Маркетплейсы'                    , 'marketplaces'),
    ('Цифровые товары'                 , 'digital_goods'),
    ('Алкоголь'                        , 'alcohol'),
    ('ЖКХ'                             , 'utilities'),
    ('Связь и интернет'                , 'telecom'),
    ('Штрафы'                          , 'fines'),
    ('Налоги'                          , 'taxes'),
    ('Duty Free'                       , 'duty_free'),
    ('Транспортные карты'              , 'transport_cards'),
    ('Бытовые услуги'                  , 'household_services'),
    ('Экосистема Яндекса'              , 'yandex_ecosystem'),
    ('Экосистема Сбера'                , 'sber_ecosystem'),
    ('Кино'                            , 'cinema'),
    ('Онлайн-кинотеатры'               , 'online_cinema'),
    ('Местный транспорт'               , 'local_transport'),
    ('Подарки и творчество'            , 'gifts_creative'),
    ('Салоны красоты'                  , 'beauty_salons'),
    ('Авто'                            , 'auto'),
    ('Автозапчасти'                    , 'auto_parts'),
    ('Супермаркеты и маркетплейсы'     , 'hypermarkets'),
    ('Фастфуд, кафе и рестораны'       , 'food_service'),
    ('Здоровье'                        , 'health'),
    ('Тревел'                          , 'travel'),
    ('VIP-залы'                        , 'vip_lounges'),
    ('Аренда автомобилей'              , 'car_rental'),
    ('Круизы'                          , 'cruises'),
    ('Магазины'                        , 'shops'),
    ('Стоматология'                    , 'dentistry'),
    ('Сувениры'                        , 'souvenirs'),
    ('Турагентства'                    , 'travel_agencies'),
    ('Платные дороги'                  , 'tolls'),
    ('Кафе и рестораны'                , 'cafes'),
    ('Впечатления'                     , 'impressions'),
    ('Такси и каршеринг'               , 'taxi_carsharing'),
    ('Спорт и фитнес'                  , 'sport_fitness')
ON CONFLICT (slug) DO NOTHING;

-- 2. Алиасы категорий.
INSERT INTO category_alias (category_id, alias)
SELECT c.id, lower(btrim(v.alias))
FROM (VALUES
    -- Все покупки
    ('all_purchases',        'все покупки'),
    ('all_purchases',        'за все покупки'),
    ('all_purchases',        'на все'),
    ('all_purchases',        'на все покупки'),
    ('all_purchases',        'на всё'),
    -- Образование
    ('education',            'курсы'),
    ('education',            'образование'),
    ('education',            'обучение'),
    -- Авиабилеты
    ('air_tickets',          'авиа в тревел'),
    ('air_tickets',          'авиабилет'),
    ('air_tickets',          'авиабилеты'),
    ('air_tickets',          'авиакомпании'),
    ('air_tickets',          'авиакомпания'),
    -- ЖД билеты
    ('railway_tickets',      'ж/д билеты'),
    ('railway_tickets',      'ж/д в тревел'),
    ('railway_tickets',      'жд билет'),
    ('railway_tickets',      'жд билеты'),
    ('railway_tickets',      'железнодорожные билеты'),
    ('railway_tickets',      'железнодорожный билет'),
    ('railway_tickets',      'поезд'),
    -- Отели
    ('hotels',               'отели'),
    ('hotels',               'отели в тревел'),
    ('hotels',               'отели и турагентства'),
    ('hotels',               'отели на спасиботревел'),
    ('hotels',               'отель'),
    ('hotels',               'турагентства'),
    ('hotels',               'туры на спасиботревел'),
    -- Транспорт
    ('transport',            'городской транспорт'),
    ('transport',            'платные дороги'),
    ('transport',            'платные дороги и парковки'),
    ('transport',            'платныя дорога'),
    ('transport',            'парковки'),
    ('transport',            'парковка'),
    ('transport',            'транспорт'),
    -- Такси
    ('taxi',                 'такси'),
    ('taxi',                 'такси и аренда авто'),
    ('taxi',                 'такси и каршеринг'),
    ('taxi',                 'яндекс go'),
    -- Каршеринг
    ('carsharing',           'аренда авто'),
    ('carsharing',           'каршеринг'),
    ('carsharing',           'такси и аренда авто'),
    -- Автоуслуги
    ('auto_services',        'авто'),
    ('auto_services',        'автозапчасти'),
    ('auto_services',        'автозапчасть'),
    ('auto_services',        'автомобильная услуга'),
    ('auto_services',        'автомобильные услуги'),
    ('auto_services',        'автоуслуга'),
    ('auto_services',        'автоуслуги'),
    ('auto_services',        'автоуслуги и автозапчасти'),
    -- Топливо и АЗС
    ('fuel',                 'азс'),
    ('fuel',                 'бензин'),
    ('fuel',                 'заправка'),
    ('fuel',                 'заправки'),
    ('fuel',                 'топливо и азс'),
    ('fuel',                 'топливо'),
    -- Аптеки
    ('pharmacies',           'аптека'),
    ('pharmacies',           'аптеки'),
    -- Салоны красоты и SPA
    ('beauty_spa',           'красота'),
    ('beauty_spa',           'салон красоты'),
    ('beauty_spa',           'салоны красоты'),
    ('beauty_spa',           'салоны красоты и spa'),
    ('beauty_spa',           'спа'),
    -- Косметика
    ('cosmetics',            'косметика'),
    ('cosmetics',            'косметика и парфюмерия'),
    ('cosmetics',            'парфюмерия и косметика'),
    ('cosmetics',            'парфюмерия'),
    -- Дом, ремонт
    ('home_repair',          'дом и ремонт'),
    ('home_repair',          'дом, ремонт'),
    ('home_repair',          'ремонт'),
    ('home_repair',          'мебель'),
    ('home_repair',          'ремонт и мебель'),
    ('home_repair',          'товары для дома'),
    -- Искусство
    ('art',                  'искусство'),
    ('art',                  'хобби и творчество'),
    -- Развлечения
    ('entertainment',        'активный отдых'),
    ('entertainment',        'впечатления'),
    ('entertainment',        'кино'),
    ('entertainment',        'кино и театр'),
    ('entertainment',        'театр'),
    ('entertainment',        'онлайн-кинотеатр'),
    ('entertainment',        'онлайн-кинотеатры'),
    ('entertainment',        'развлечение'),
    ('entertainment',        'развлечения'),
    ('entertainment',        'театры и кино'),
    ('entertainment',        'хобби и развлечения'),
    -- Выставки и музеи
    ('museums',              'выставка'),
    ('museums',              'выставки и музеи'),
    ('museums',              'музей'),
    -- Фитнес
    ('fitness',              'активный отдых'),
    ('fitness',              'спорт и фитнес'),
    ('fitness',              'фитнес'),
    -- Медицинские клиники
    ('medical_clinics',      'здоровье'),
    ('medical_clinics',      'клиника'),
    ('medical_clinics',      'медицина'),
    ('medical_clinics',      'медицинская клиника'),
    ('medical_clinics',      'медицинская услуга'),
    ('medical_clinics',      'медицинские клиники'),
    ('medical_clinics',      'медицинские услуги'),
    -- Музыкальные инструменты
    ('musical_instruments',  'музыка'),
    ('musical_instruments',  'музыкальные инструменты'),
    ('musical_instruments',  'музыкальный инструмент'),
    -- Супермаркеты
    ('supermarkets',         'продукты'),
    ('supermarkets',         'супермаркет'),
    ('supermarkets',         'супермаркеты'),
    -- Электроника и бытовая техника
    ('electronics',          'техника'),
    ('electronics',          'электроника'),
    ('electronics',          'электроника и бытовая техника'),
    ('electronics',          'электроника и техника'),
    -- Рестораны
    ('restaurants',          'бар'),
    ('restaurants',          'кафе'),
    ('restaurants',          'кафе и рестораны'),
    ('restaurants',          'кафе, рестораны и бары'),
    ('restaurants',          'ресторан'),
    ('restaurants',          'рестораны'),
    -- Фастфуд
    ('fastfood',             'фастфуд'),
    -- Химчистки
    ('dry_cleaning',         'бытовые услуги'),
    ('dry_cleaning',         'химчистка'),
    ('dry_cleaning',         'химчистки'),
    -- Фото/Видео
    ('photo_video',          'фото/видео'),
    ('photo_video',          'фото'),
    ('photo_video',          'видео'),
    -- Цветы
    ('flowers',              'цветок'),
    ('flowers',              'цветы'),
    -- Спорттовары
    ('sport_goods',          'спортивные товары'),
    ('sport_goods',          'спортивный товар'),
    ('sport_goods',          'спорттовар'),
    ('sport_goods',          'спорттовары'),
    -- Одежда, обувь
    ('clothes_shoes',        'одежда и обувь'),
    ('clothes_shoes',        'одежда'),
    ('clothes_shoes',        'обувь'),
    -- Книги
    ('books',                'канцтовар'),
    ('books',                'книга'),
    ('books',                'книги'),
    ('books',                'книги и канцтовары'),
    -- Товары для детей
    ('kids_goods',           'детские товары'),
    ('kids_goods',           'детский товар'),
    ('kids_goods',           'товары для детей'),
    -- Ювелирные изделия
    ('jewelry',              'бижутерия'),
    ('jewelry',              'украшение'),
    ('jewelry',              'украшения и бижутерия'),
    ('jewelry',              'ювелирное изделие'),
    ('jewelry',              'ювелирное украшение'),
    ('jewelry',              'ювелирные изделия'),
    ('jewelry',              'ювелирные украшения'),
    -- Вет клиники и зоомагазины
    ('vet_pets',             'вет клиника'),
    ('vet_pets',             'ветклиника'),
    ('vet_pets',             'вет клиники и зоомагазины'),
    ('vet_pets',             'животное'),
    ('vet_pets',             'животные'),
    ('vet_pets',             'зоомагазин'),
    ('vet_pets',             'зоотовар'),
    ('vet_pets',             'зоотовары'),
    ('vet_pets',             'питомец'),
    ('vet_pets',             'питомцы'),
    -- Маркетплейсы
    ('marketplaces',         'маркетплейс'),
    ('marketplaces',         'маркетплейсы'),
    -- Цифровые товары
    ('digital_goods',        'цифровой контент'),
    ('digital_goods',        'цифровой товар'),
    ('digital_goods',        'цифровые товары'),
    -- Алкоголь
    ('alcohol',              'алкоголь'),
    -- ЖКХ
    ('utilities',            'жкх'),
    ('utilities',            'услуги жкх'),
    -- Связь и интернет
    ('telecom',              'связь и интернет'),
    ('telecom',              'интернет'),
    ('telecom',              'связь телеком'),
    ('telecom',              'связь'),
    ('telecom',              'телеком'),
    ('telecom',              'услуги связи'),
    -- Штрафы
    ('fines',                'штраф'),
    ('fines',                'штрафы'),
    -- Налоги
    ('taxes',                'налог'),
    ('taxes',                'налоги'),
    -- Duty Free
    ('duty_free',            'duty free'),
    ('duty_free',            'дьюти фри'),
    ('duty_free',            'дюти фри'),
    ('duty_free',            'магазины беспошлинной торговли'),
    -- Транспортные карты
    ('transport_cards',      'транспортная карта'),
    ('transport_cards',      'транспортные карты'),
    -- Бытовые услуги
    ('household_services',   'бытовая услуга'),
    ('household_services',   'бытовые услуги'),
    ('household_services',   'сервис услуги'),
    ('household_services',   'сервис-услуги'),
    -- Кино
    ('cinema',               'кино'),
    ('cinema',               'кино и театр'),
    ('cinema',               'театр'),
    ('cinema',               'театры и кино'),
    -- Онлайн-кинотеатры
    ('online_cinema',        'онлайн-кинотеатр'),
    ('online_cinema',        'онлайн кинотеатр'),
    -- Местный транспорт
    ('local_transport',      'городской транспорт'),
    -- Подарки и творчество
    ('gifts_creative',       'подарок'),
    ('gifts_creative',       'творчество'),
    ('gifts_creative',       'хобби и творчество'),
    -- Салоны красоты
    ('beauty_salons',        'салон красоты'),
    ('beauty_salons',        'салоны красоты'),
    -- Авто
    ('auto',                 'авто'),
    -- Автозапчасти
    ('auto_parts',           'автозапчасти'),
    ('auto_parts',           'запчасти'),
    ('auto_parts',           'автозапчасть'),
    ('auto_parts',           'запчасть'),
    -- Супермаркеты и маркетплейсы
    ('hypermarkets',         'маркетплейс'),
    ('hypermarkets',         'супермаркет'),
    ('hypermarkets',         'супермаркеты'),
    -- Фастфуд, кафе и рестораны
    ('food_service',         'кафе'),
    ('food_service',         'ресторан'),
    ('food_service',         'фастфуд'),
    ('food_service',         'фастфуд кафе и рестораны'),
    ('food_service',         'фастфуд, кафе и рестораны'),
    -- Здоровье
    ('health',               'здоровье'),
    -- Тревел
    ('travel',               'альфа-тревел'),
    -- VIP-залы
    ('vip_lounges',          'vip залы'),
    ('vip_lounges',          'vip-зал'),
    ('vip_lounges',          'vip-залы'),
    ('vip_lounges',          'бизнес-зал'),
    ('vip_lounges',          'бизнес-залы'),
    ('vip_lounges',          'вип залы'),
    ('vip_lounges',          'вип-зал'),
    ('vip_lounges',          'вип-залы'),
    -- Аренда автомобилей
    ('car_rental',           'аренда авто'),
    ('car_rental',           'аренда автомобилей'),
    ('car_rental',           'аренда автомобиля'),
    ('car_rental',           'прокат авто'),
    ('car_rental',           'прокат автомобилей'),
    ('car_rental',           'прокат автомобиля'),
    -- Круизы
    ('cruises',              'круиз'),
    ('cruises',              'круизы'),
    -- Магазины
    ('shops',                'магазин'),
    ('shops',                'магазины'),
    -- Стоматология
    ('dentistry',            'стоматология'),
    -- Сувениры
    ('souvenirs',            'сувенир'),
    ('souvenirs',            'сувениры'),
    -- Турагентства
    ('travel_agencies',      'турагентства'),
    ('travel_agencies',      'турагентство'),
    -- Платные дороги
    ('tolls',                'платная дорога'),
    ('tolls',                'платные дороги'),
    -- Кафе и рестораны
    ('cafes',                'бар'),
    ('cafes',                'кафе'),
    ('cafes',                'кафе и рестораны'),
    ('cafes',                'ресторан'),
    -- Впечатления
    ('impressions',          'впечатление'),
    ('impressions',          'впечатления'),
    -- Такси и каршеринг
    ('taxi_carsharing',      'такси и каршеринг'),
    -- Спорт и фитнес
    ('sport_fitness',        'спорт и фитнес')
) AS v(slug, alias)
JOIN category c ON c.slug = v.slug
ON CONFLICT DO NOTHING;
