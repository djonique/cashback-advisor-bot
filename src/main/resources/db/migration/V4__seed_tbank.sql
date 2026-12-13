-- ============================================================================
-- V4__seed_tbank.sql
-- Финальное состояние справочника «Т-Банк»: банк, привязки
-- категорий, MCC-коды и исключения.
--
-- 32 MCC-категории из правил банка плюс системная «Все покупки».
-- Кино, онлайн-кинотеатры, развлечения, местный транспорт и подарки
-- ведутся отдельными категориями, без объединения.
-- ============================================================================

-- 1. Банк.
INSERT INTO bank (name, slug, display_order)
VALUES ('Т-Банк', 'tbank', 2)
ON CONFLICT (slug) DO NOTHING;

-- 2. Привязка категорий к банку.
INSERT INTO bank_category (bank_id, category_id, local_name)
SELECT b.id, c.id, v.local_name FROM (
    VALUES
    ('all_purchases',          'Все покупки'),
    ('education',              'Образование'),
    ('air_tickets',            'Авиабилеты'),
    ('railway_tickets',        'Ж/д билеты'),
    ('transport',              'Платные дороги'),
    ('auto_services',          'Автоуслуги'),
    ('fuel',                   'Заправки'),
    ('pharmacies',             'Аптеки'),
    ('beauty_spa',             'Красота'),
    ('cosmetics',              'Косметика'),
    ('home_repair',            'Ремонт и мебель'),
    ('art',                    'Искусство'),
    ('entertainment',          'Развлечения'),
    ('musical_instruments',    'Музыка'),
    ('supermarkets',           'Супермаркеты'),
    ('restaurants',            'Рестораны'),
    ('fastfood',               'Фастфуд'),
    ('books',                  'Книги и канцтовары'),
    ('vet_pets',               'Животные'),
    ('digital_goods',          'Цифровые товары'),
    ('duty_free',              'Duty Free'),
    ('taxi',                   'Такси'),
    ('carsharing',             'Каршеринг'),
    ('fitness',                'Тренировки'),
    ('electronics',            'Гаджеты и техника'),
    ('flowers',                'Цветы'),
    ('sport_goods',            'Спорттовары'),
    ('clothes_shoes',          'Одежда и обувь'),
    ('kids_goods',             'Детские товары'),
    ('cinema',                 'Кино'),
    ('online_cinema',          'Онлайн-кинотеатры'),
    ('local_transport',        'Местный транспорт'),
    ('gifts_creative',         'Подарки и творчество')
) AS v(category_slug, local_name)
JOIN bank b ON b.slug = 'tbank'
JOIN category c ON c.slug = v.category_slug
ON CONFLICT (bank_id, category_id) DO NOTHING;

-- 3. MCC-коды по категориям.
-- Образование
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'education'
CROSS JOIN (VALUES
    ('8211'),('8220'),('8241'),('8244'),('8249'),('8299'),('8351'),('8493'),
    ('8494')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Авиабилеты
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'air_tickets'
CROSS JOIN (VALUES
    ('3000'),('3001'),('3002'),('3003'),('3004'),('3005'),('3006'),('3007'),
    ('3008'),('3009'),('3010'),('3011'),('3012'),('3013'),('3014'),('3015'),
    ('3016'),('3017'),('3018'),('3019'),('3020'),('3021'),('3022'),('3023'),
    ('3024'),('3025'),('3026'),('3027'),('3028'),('3029'),('3030'),('3031'),
    ('3032'),('3033'),('3034'),('3035'),('3036'),('3037'),('3038'),('3039'),
    ('3040'),('3041'),('3042'),('3043'),('3044'),('3045'),('3046'),('3047'),
    ('3048'),('3049'),('3050'),('3051'),('3052'),('3053'),('3054'),('3055'),
    ('3056'),('3057'),('3058'),('3059'),('3060'),('3061'),('3062'),('3063'),
    ('3064'),('3065'),('3066'),('3067'),('3068'),('3069'),('3070'),('3071'),
    ('3072'),('3073'),('3074'),('3075'),('3076'),('3077'),('3078'),('3079'),
    ('3080'),('3081'),('3082'),('3083'),('3084'),('3085'),('3086'),('3087'),
    ('3088'),('3089'),('3090'),('3091'),('3092'),('3093'),('3094'),('3095'),
    ('3096'),('3097'),('3098'),('3099'),('3100'),('3101'),('3102'),('3103'),
    ('3104'),('3105'),('3106'),('3107'),('3108'),('3109'),('3110'),('3111'),
    ('3112'),('3113'),('3114'),('3115'),('3116'),('3117'),('3118'),('3119'),
    ('3120'),('3121'),('3122'),('3123'),('3124'),('3125'),('3126'),('3127'),
    ('3128'),('3129'),('3130'),('3131'),('3132'),('3133'),('3134'),('3135'),
    ('3136'),('3137'),('3138'),('3139'),('3140'),('3141'),('3142'),('3143'),
    ('3144'),('3145'),('3146'),('3147'),('3148'),('3149'),('3150'),('3151'),
    ('3152'),('3153'),('3154'),('3155'),('3156'),('3157'),('3158'),('3159'),
    ('3160'),('3161'),('3162'),('3163'),('3164'),('3165'),('3166'),('3167'),
    ('3168'),('3169'),('3170'),('3171'),('3172'),('3173'),('3174'),('3175'),
    ('3176'),('3177'),('3178'),('3179'),('3180'),('3181'),('3182'),('3183'),
    ('3184'),('3185'),('3186'),('3187'),('3188'),('3189'),('3190'),('3191'),
    ('3192'),('3193'),('3194'),('3195'),('3196'),('3197'),('3198'),('3199'),
    ('3200'),('3201'),('3202'),('3203'),('3204'),('3205'),('3206'),('3207'),
    ('3208'),('3209'),('3210'),('3211'),('3212'),('3213'),('3214'),('3215'),
    ('3216'),('3217'),('3218'),('3219'),('3220'),('3221'),('3222'),('3223'),
    ('3224'),('3225'),('3226'),('3227'),('3228'),('3229'),('3230'),('3231'),
    ('3232'),('3233'),('3234'),('3235'),('3236'),('3237'),('3238'),('3239'),
    ('3240'),('3241'),('3242'),('3243'),('3244'),('3245'),('3246'),('3247'),
    ('3248'),('3249'),('3250'),('3251'),('3252'),('3253'),('3254'),('3255'),
    ('3256'),('3257'),('3258'),('3259'),('3260'),('3261'),('3262'),('3263'),
    ('3264'),('3265'),('3266'),('3267'),('3268'),('3269'),('3270'),('3271'),
    ('3272'),('3273'),('3274'),('3275'),('3276'),('3277'),('3278'),('3279'),
    ('3280'),('3281'),('3282'),('3283'),('3284'),('3285'),('3286'),('3287'),
    ('3288'),('3289'),('3290'),('3291'),('3292'),('3293'),('3294'),('3295'),
    ('3296'),('3297'),('3298'),('3299'),('3300'),('3301'),('3302'),('3303'),
    ('3308'),('3350'),('4304'),('4415'),('4418'),('4511'),('4582')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Ж/д билеты
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'railway_tickets'
CROSS JOIN (VALUES
    ('4011'),('4112')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Платные дороги
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'transport'
CROSS JOIN (VALUES
    ('4784')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Автоуслуги
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'auto_services'
CROSS JOIN (VALUES
    ('5013'),('5531'),('5532'),('5533'),('5571'),('7523'),('7531'),('7534'),
    ('7535'),('7538'),('7542'),('7549')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Заправки
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'fuel'
CROSS JOIN (VALUES
    ('5172'),('5541'),('5542'),('5552'),('5983')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Аптеки
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'pharmacies'
CROSS JOIN (VALUES
    ('5122'),('5292'),('5295'),('5912')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Красота
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'beauty_spa'
CROSS JOIN (VALUES
    ('5977'),('7230'),('7297'),('7298')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Косметика
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'cosmetics'
CROSS JOIN (VALUES
    ('5977')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Ремонт и мебель
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'home_repair'
CROSS JOIN (VALUES
    ('1520'),('1711'),('1731'),('1740'),('1750'),('1761'),('1771'),('1799'),
    ('2842'),('5021'),('5039'),('5046'),('5051'),('5065'),('5072'),('5074'),
    ('5085'),('5198'),('5200'),('5211'),('5231'),('5251'),('5261'),('5415'),
    ('5712'),('5713'),('5714'),('5718'),('5719'),('5950'),('7622'),('7623'),
    ('7629'),('7641'),('7692'),('7699')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Искусство
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'art'
CROSS JOIN (VALUES
    ('5932'),('5937'),('5971'),('5973'),('7922'),('7991')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Развлечения
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'entertainment'
CROSS JOIN (VALUES
    ('7929'),('7932'),('7933'),('7993'),('7994'),('7996'),('7998'),('7999'),
    ('8664')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Музыка
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'musical_instruments'
CROSS JOIN (VALUES
    ('5733'),('5735')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Супермаркеты
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'supermarkets'
CROSS JOIN (VALUES
    ('5297'),('5298'),('5411'),('5412'),('5422'),('5441'),('5451'),('5462'),
    ('5499'),('5715'),('5921')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Рестораны
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'restaurants'
CROSS JOIN (VALUES
    ('5811'),('5812'),('5813')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Фастфуд
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'fastfood'
CROSS JOIN (VALUES
    ('5814')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Книги и канцтовары
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'books'
CROSS JOIN (VALUES
    ('2741'),('5111'),('5192'),('5942'),('5943'),('5994')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Животные
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'vet_pets'
CROSS JOIN (VALUES
    ('0742'),('5995')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Цифровые товары
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'digital_goods'
CROSS JOIN (VALUES
    ('0019'),('5815'),('5816'),('5817'),('5818')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Duty Free
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'duty_free'
CROSS JOIN (VALUES
    ('5309')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Такси
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'taxi'
CROSS JOIN (VALUES
    ('4121')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Каршеринг
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'carsharing'
CROSS JOIN (VALUES
    ('3351'),('3352'),('3353'),('3354'),('3355'),('3356'),('3357'),('3358'),
    ('3359'),('3360'),('3361'),('3362'),('3363'),('3364'),('3365'),('3366'),
    ('3367'),('3368'),('3369'),('3370'),('3371'),('3372'),('3373'),('3374'),
    ('3375'),('3376'),('3377'),('3378'),('3379'),('3380'),('3381'),('3382'),
    ('3383'),('3384'),('3385'),('3386'),('3387'),('3388'),('3389'),('3390'),
    ('3391'),('3392'),('3393'),('3394'),('3395'),('3396'),('3397'),('3398'),
    ('3399'),('3400'),('3401'),('3402'),('3403'),('3404'),('3405'),('3406'),
    ('3407'),('3408'),('3409'),('3410'),('3411'),('3412'),('3413'),('3414'),
    ('3415'),('3416'),('3417'),('3418'),('3419'),('3420'),('3421'),('3422'),
    ('3423'),('3424'),('3425'),('3426'),('3427'),('3428'),('3429'),('3430'),
    ('3431'),('3432'),('3433'),('3434'),('3435'),('3436'),('3437'),('3438'),
    ('3439'),('3440'),('3441'),('7512'),('7513'),('7519')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Тренировки
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'fitness'
CROSS JOIN (VALUES
    ('7911'),('7941'),('7992'),('7997')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Гаджеты и техника
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'electronics'
CROSS JOIN (VALUES
    ('5722'),('5732')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Цветы
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'flowers'
CROSS JOIN (VALUES
    ('5193'),('5992')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Спорттовары
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'sport_goods'
CROSS JOIN (VALUES
    ('5655'),('5940'),('5941')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Одежда и обувь
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'clothes_shoes'
CROSS JOIN (VALUES
    ('5137'),('5139'),('5611'),('5621'),('5631'),('5651'),('5661'),('5681'),
    ('5691'),('5697'),('5698'),('5699'),('5931'),('5948'),('7296')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Детские товары
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'kids_goods'
CROSS JOIN (VALUES
    ('5641'),('5945')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Кино
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'cinema'
CROSS JOIN (VALUES
    ('7829'),('7832')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Онлайн-кинотеатры
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'online_cinema'
CROSS JOIN (VALUES
    ('7841')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Местный транспорт
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'local_transport'
CROSS JOIN (VALUES
    ('4111')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Подарки и творчество
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'tbank'
JOIN category c ON c.id = bc.category_id AND c.slug = 'gifts_creative'
CROSS JOIN (VALUES
    ('5947'),('5949'),('5970'),('5972')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- 4. Исключения: MCC-коды, по которым банк не начисляет кешбэк.
--    Блокируют MCC и в категориях, и в «Все покупки».
INSERT INTO bank_excluded_mcc (bank_id, mcc_code)
SELECT b.id, v.mcc FROM bank b
CROSS JOIN (VALUES
    ('0015'),('0020'),('4722'),('4812'),('4813'),('4814'),('4816'),('4829'),
    ('4900'),('5199'),('5416'),('5417'),('5511'),('5960'),('6009'),('6012'),
    ('6050'),('6051'),('6211'),('6300'),('6381'),('6399'),('6513'),('6529'),
    ('6530'),('6531'),('6532'),('6533'),('6534'),('6535'),('6536'),('6537'),
    ('6538'),('6540'),('6611'),('6760'),('7277'),('7299'),('7311'),('7322'),
    ('7372'),('7399'),('7995'),('8641'),('8661'),('8931'),('8999'),('9211'),
    ('9222'),('9223'),('9311'),('9390'),('9400'),('9406'),('9411')
) AS v(mcc)
WHERE b.slug = 'tbank'
ON CONFLICT (bank_id, mcc_code) DO NOTHING;
