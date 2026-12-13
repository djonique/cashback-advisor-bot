-- ============================================================================
-- V3__seed_ozon.sql
-- Финальное состояние справочника «Ozon Банк»: банк, привязки
-- категорий, MCC-коды и исключения.
--
-- 43 MCC-категории из правил банка плюс системная «Все покупки».
-- Пересекающиеся MCC заводятся в каждой категории отдельно: бот выбирает
-- лучшую ставку среди категорий, выбранных пользователем.
-- MCC 3992 отнесён только к «Топливу и АЗС», как в правилах банка.
-- Часть кодов из перечня исключений встречается и в категориях (например,
-- 4784 в «Транспорте»): это особенность PDF, исключение имеет приоритет.
-- ============================================================================

-- 1. Банк.
INSERT INTO bank (name, slug, display_order)
VALUES ('Ozon Банк', 'ozon', 1)
ON CONFLICT (slug) DO NOTHING;

-- 2. Привязка категорий к банку.
INSERT INTO bank_category (bank_id, category_id, local_name)
SELECT b.id, c.id, v.local_name FROM (
    VALUES
    ('all_purchases',          'На все покупки'),
    ('education',              'Образование'),
    ('air_tickets',            'Авиабилеты'),
    ('railway_tickets',        'Железнодорожные билеты'),
    ('hotels',                 'Отели'),
    ('transport',              'Транспорт'),
    ('taxi',                   'Такси'),
    ('carsharing',             'Каршеринг'),
    ('auto_services',          'Автомобильные услуги'),
    ('fuel',                   'Топливо и АЗС'),
    ('pharmacies',             'Аптеки'),
    ('beauty_spa',             'Салоны красоты и SPA'),
    ('cosmetics',              'Косметика и парфюмерия'),
    ('home_repair',            'Дом, ремонт'),
    ('art',                    'Искусство'),
    ('entertainment',          'Развлечения'),
    ('museums',                'Выставки и музеи'),
    ('fitness',                'Фитнес'),
    ('medical_clinics',        'Медицинские услуги'),
    ('musical_instruments',    'Музыка'),
    ('supermarkets',           'Супермаркеты'),
    ('electronics',            'Электроника и бытовая техника'),
    ('restaurants',            'Рестораны'),
    ('fastfood',               'Фастфуд'),
    ('dry_cleaning',           'Химчистки'),
    ('photo_video',            'Фото/Видео'),
    ('flowers',                'Цветы'),
    ('sport_goods',            'Спорттовары'),
    ('clothes_shoes',          'Одежда, обувь'),
    ('books',                  'Книги'),
    ('kids_goods',             'Товары для детей'),
    ('jewelry',                'Ювелирные изделия'),
    ('vet_pets',               'Вет клиники и зоомагазины'),
    ('telecom',                'Связь, телеком'),
    ('duty_free',              'Магазины беспошлинной торговли — Duty Free'),
    ('household_services',     'Сервис-услуги'),
    ('cinema',                 'Кино'),
    ('vip_lounges',            'VIP-залы'),
    ('car_rental',             'Аренда автомобилей'),
    ('cruises',                'Круизы'),
    ('shops',                  'Магазины'),
    ('dentistry',              'Стоматология'),
    ('souvenirs',              'Сувениры'),
    ('travel_agencies',        'Турагентства')
) AS v(category_slug, local_name)
JOIN bank b ON b.slug = 'ozon'
JOIN category c ON c.slug = v.category_slug
ON CONFLICT (bank_id, category_id) DO NOTHING;

-- 3. MCC-коды по категориям.
-- Образование
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'education'
CROSS JOIN (VALUES
    ('8211'),('8220'),('8241'),('8244'),('8249'),('8299'),('8351'),('8493'),
    ('8494')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Авиабилеты
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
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
    ('3308'),('4304'),('4415'),('4418'),('4511'),('4582'),('4583')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Железнодорожные билеты
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'railway_tickets'
CROSS JOIN (VALUES
    ('4011'),('4112')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Отели
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'hotels'
CROSS JOIN (VALUES
    ('3501'),('3502'),('3503'),('3504'),('3505'),('3506'),('3507'),('3508'),
    ('3509'),('3510'),('3511'),('3512'),('3513'),('3514'),('3515'),('3516'),
    ('3517'),('3518'),('3519'),('3520'),('3521'),('3522'),('3523'),('3524'),
    ('3525'),('3526'),('3527'),('3528'),('3529'),('3530'),('3531'),('3532'),
    ('3533'),('3534'),('3535'),('3536'),('3537'),('3538'),('3539'),('3540'),
    ('3541'),('3542'),('3543'),('3544'),('3545'),('3546'),('3547'),('3548'),
    ('3549'),('3550'),('3551'),('3552'),('3553'),('3554'),('3555'),('3556'),
    ('3557'),('3558'),('3559'),('3560'),('3561'),('3562'),('3563'),('3564'),
    ('3565'),('3566'),('3567'),('3568'),('3569'),('3570'),('3571'),('3572'),
    ('3573'),('3574'),('3575'),('3576'),('3577'),('3578'),('3579'),('3580'),
    ('3581'),('3582'),('3583'),('3584'),('3585'),('3586'),('3587'),('3588'),
    ('3589'),('3590'),('3591'),('3592'),('3593'),('3594'),('3595'),('3596'),
    ('3597'),('3598'),('3599'),('3600'),('3601'),('3602'),('3603'),('3604'),
    ('3605'),('3606'),('3607'),('3608'),('3609'),('3610'),('3611'),('3612'),
    ('3613'),('3614'),('3615'),('3616'),('3617'),('3618'),('3619'),('3620'),
    ('3621'),('3622'),('3623'),('3624'),('3625'),('3626'),('3627'),('3628'),
    ('3629'),('3630'),('3631'),('3632'),('3633'),('3634'),('3635'),('3636'),
    ('3637'),('3638'),('3639'),('3640'),('3641'),('3642'),('3643'),('3644'),
    ('3645'),('3646'),('3647'),('3648'),('3649'),('3650'),('3651'),('3652'),
    ('3653'),('3654'),('3655'),('3656'),('3657'),('3658'),('3659'),('3660'),
    ('3661'),('3662'),('3663'),('3664'),('3665'),('3666'),('3667'),('3668'),
    ('3669'),('3670'),('3671'),('3672'),('3673'),('3674'),('3675'),('3676'),
    ('3677'),('3678'),('3679'),('3680'),('3681'),('3682'),('3683'),('3684'),
    ('3685'),('3686'),('3687'),('3688'),('3689'),('3690'),('3691'),('3692'),
    ('3693'),('3694'),('3695'),('3696'),('3697'),('3698'),('3699'),('3700'),
    ('3701'),('3702'),('3703'),('3704'),('3705'),('3706'),('3707'),('3708'),
    ('3709'),('3710'),('3711'),('3712'),('3713'),('3714'),('3715'),('3716'),
    ('3717'),('3718'),('3719'),('3720'),('3721'),('3722'),('3723'),('3724'),
    ('3725'),('3726'),('3727'),('3728'),('3729'),('3730'),('3731'),('3732'),
    ('3733'),('3734'),('3735'),('3736'),('3737'),('3738'),('3739'),('3740'),
    ('3741'),('3742'),('3743'),('3744'),('3745'),('3746'),('3747'),('3748'),
    ('3749'),('3750'),('3751'),('3752'),('3753'),('3754'),('3755'),('3756'),
    ('3757'),('3758'),('3759'),('3760'),('3761'),('3762'),('3763'),('3764'),
    ('3765'),('3766'),('3767'),('3768'),('3769'),('3770'),('3771'),('3772'),
    ('3773'),('3774'),('3775'),('3776'),('3777'),('3778'),('3779'),('3780'),
    ('3781'),('3782'),('3783'),('3784'),('3785'),('3786'),('3787'),('3788'),
    ('3789'),('3790'),('3791'),('3792'),('3793'),('3794'),('3795'),('3796'),
    ('3797'),('3798'),('3799'),('3800'),('3801'),('3802'),('3803'),('3804'),
    ('3805'),('3806'),('3807'),('3808'),('3809'),('3810'),('3811'),('3812'),
    ('3813'),('3814'),('3815'),('3816'),('3817'),('3818'),('3819'),('3820'),
    ('3821'),('3822'),('3823'),('3824'),('3825'),('3826'),('3827'),('3830'),
    ('3831'),('3832'),('3833'),('3834'),('3835'),('3836'),('3837'),('3838'),
    ('7011')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Транспорт
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'transport'
CROSS JOIN (VALUES
    ('4111'),('4131'),('4457'),('4468'),('4784'),('4789'),('5013'),('5561'),
    ('5592'),('5598'),('5599'),('7519'),('7523')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Такси
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'taxi'
CROSS JOIN (VALUES
    ('4121')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Каршеринг
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'carsharing'
CROSS JOIN (VALUES
    ('7512')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Автомобильные услуги
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'auto_services'
CROSS JOIN (VALUES
    ('5013'),('5531'),('5532'),('5533'),('5571'),('5599'),('7531'),('7534'),
    ('7535'),('7538'),('7542'),('7549'),('8676')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Топливо и АЗС
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'fuel'
CROSS JOIN (VALUES
    ('3992'),('5172'),('5541'),('5542'),('5552'),('5983')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Аптеки
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'pharmacies'
CROSS JOIN (VALUES
    ('5122'),('5912')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Салоны красоты и SPA
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'beauty_spa'
CROSS JOIN (VALUES
    ('7230'),('7297'),('7298')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Косметика и парфюмерия
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'cosmetics'
CROSS JOIN (VALUES
    ('5311'),('5977')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Дом, ремонт
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'home_repair'
CROSS JOIN (VALUES
    ('0780'),('1520'),('1711'),('1731'),('1740'),('1750'),('1761'),('1771'),
    ('5021'),('5039'),('5046'),('5051'),('5065'),('5072'),('5074'),('5085'),
    ('5198'),('5200'),('5211'),('5231'),('5251'),('5261'),('5415'),('5712'),
    ('5713'),('5714'),('5718'),('5719'),('5950'),('7379'),('7622'),('7623'),
    ('7629'),('7641'),('7692'),('7699')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Искусство
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'art'
CROSS JOIN (VALUES
    ('5932'),('5937'),('5949'),('5970'),('5971'),('5972'),('5973')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Развлечения
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'entertainment'
CROSS JOIN (VALUES
    ('5816'),('7829'),('7832'),('7841'),('7911'),('7922'),('7929'),('7932'),
    ('7933'),('7992'),('7993'),('7994'),('7996'),('7998'),('7999'),('8664')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Выставки и музеи
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'museums'
CROSS JOIN (VALUES
    ('7991')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Фитнес
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'fitness'
CROSS JOIN (VALUES
    ('7941'),('7997')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Медицинские услуги
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'medical_clinics'
CROSS JOIN (VALUES
    ('4119'),('5047'),('5296'),('5975'),('5976'),('8011'),('8021'),('8031'),
    ('8041'),('8042'),('8043'),('8044'),('8049'),('8050'),('8062'),('8071'),
    ('8099'),('8676')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Музыка
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'musical_instruments'
CROSS JOIN (VALUES
    ('5733'),('5735')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Супермаркеты
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'supermarkets'
CROSS JOIN (VALUES
    ('5297'),('5298'),('5300'),('5411'),('5412'),('5422'),('5441'),('5451'),
    ('5462'),('5499'),('5715'),('5921')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Электроника и бытовая техника
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'electronics'
CROSS JOIN (VALUES
    ('5722'),('5732'),('5946')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Рестораны
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'restaurants'
CROSS JOIN (VALUES
    ('5811'),('5812'),('5813')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Фастфуд
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'fastfood'
CROSS JOIN (VALUES
    ('5814')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Химчистки
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'dry_cleaning'
CROSS JOIN (VALUES
    ('7216')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Фото/Видео
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'photo_video'
CROSS JOIN (VALUES
    ('5044'),('5045'),('5544'),('5946'),('7221'),('7332'),('7333'),('7338'),
    ('7339'),('7395')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Цветы
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'flowers'
CROSS JOIN (VALUES
    ('5193'),('5992')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Спорттовары
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'sport_goods'
CROSS JOIN (VALUES
    ('5655'),('5940'),('5941')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Одежда, обувь
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'clothes_shoes'
CROSS JOIN (VALUES
    ('5137'),('5139'),('5611'),('5621'),('5631'),('5641'),('5651'),('5661'),
    ('5681'),('5691'),('5697'),('5698'),('5699'),('5931'),('5944'),('5949'),
    ('5950'),('7631')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Книги
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'books'
CROSS JOIN (VALUES
    ('2741'),('5111'),('5192'),('5942'),('5994')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Товары для детей
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'kids_goods'
CROSS JOIN (VALUES
    ('5641'),('5945')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Ювелирные изделия
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'jewelry'
CROSS JOIN (VALUES
    ('5094'),('5944')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Вет клиники и зоомагазины
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'vet_pets'
CROSS JOIN (VALUES
    ('0742'),('5995')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Связь, телеком
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'telecom'
CROSS JOIN (VALUES
    ('4896'),('4897'),('4898'),('4901'),('4902'),('7375'),('7894')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Магазины беспошлинной торговли — Duty Free
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'duty_free'
CROSS JOIN (VALUES
    ('5309')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Сервис-услуги
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'household_services'
CROSS JOIN (VALUES
    ('0780'),('7216')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Кино
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'cinema'
CROSS JOIN (VALUES
    ('7829'),('7832'),('7841')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- VIP-залы
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'vip_lounges'
CROSS JOIN (VALUES
    ('4583')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Аренда автомобилей
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'car_rental'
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
    ('3308'),('4304'),('4415'),('4418'),('4511'),('4582'),('4583')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Круизы
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'cruises'
CROSS JOIN (VALUES
    ('4583')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Магазины
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'shops'
CROSS JOIN (VALUES
    ('5099'),('5131'),('5310'),('5311'),('5331'),('5734'),('5942'),('5943'),
    ('5945'),('5948'),('5978')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Стоматология
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'dentistry'
CROSS JOIN (VALUES
    ('8021'),('8071')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Сувениры
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'souvenirs'
CROSS JOIN (VALUES
    ('5947')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Турагентства
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'ozon'
JOIN category c ON c.id = bc.category_id AND c.slug = 'travel_agencies'
CROSS JOIN (VALUES
    ('4722'),('4723'),('7032'),('7033')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- 4. Исключения: MCC-коды, по которым банк не начисляет кешбэк.
--    Блокируют MCC и в категориях, и в «Все покупки».
INSERT INTO bank_excluded_mcc (bank_id, mcc_code)
SELECT b.id, v.mcc FROM bank b
CROSS JOIN (VALUES
    ('0763'),('1799'),('2791'),('2842'),('3069'),('3816'),('3828'),('3830'),
    ('3831'),('4119'),('4214'),('4215'),('4225'),('4784'),('4812'),('4813'),
    ('4814'),('4815'),('4816'),('4821'),('4829'),('4899'),('4900'),('5044'),
    ('5047'),('5051'),('5094'),('5169'),('5199'),('5271'),('5416'),('5417'),
    ('5511'),('5512'),('5513'),('5514'),('5515'),('5516'),('5517'),('5518'),
    ('5519'),('5520'),('5521'),('5551'),('5921'),('5933'),('5935'),('5960'),
    ('5962'),('5993'),('6009'),('6010'),('6011'),('6012'),('6022'),('6023'),
    ('6025'),('6026'),('6028'),('6050'),('6051'),('6211'),('6300'),('6381'),
    ('6399'),('6513'),('6529'),('6530'),('6531'),('6532'),('6533'),('6534'),
    ('6535'),('6536'),('6537'),('6538'),('6539'),('6540'),('6555'),('6611'),
    ('6760'),('7012'),('7261'),('7273'),('7276'),('7277'),('7278'),('7280'),
    ('7281'),('7282'),('7283'),('7284'),('7285'),('7286'),('7287'),('7288'),
    ('7289'),('7290'),('7291'),('7292'),('7293'),('7294'),('7295'),('7296'),
    ('7297'),('7298'),('7299'),('7311'),('7321'),('7322'),('7372'),('7389'),
    ('7392'),('7393'),('7399'),('7511'),('7800'),('7801'),('7802'),('7995'),
    ('8111'),('8398'),('8641'),('8651'),('8661'),('8675'),('8699'),('8734'),
    ('8911'),('8931'),('8999'),('9211'),('9222'),('9223'),('9311'),('9312'),
    ('9313'),('9314'),('9399'),('9400'),('9401'),('9402'),('9405'),('9406'),
    ('9411'),('9700'),('9701'),('9702'),('9751'),('9752'),('9753'),('9950'),
    ('9999')
) AS v(mcc)
WHERE b.slug = 'ozon'
ON CONFLICT (bank_id, mcc_code) DO NOTHING;
