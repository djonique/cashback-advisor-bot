-- ============================================================================
-- V8__seed_vtb.sql
-- Финальное состояние справочника «ВТБ»: банк, привязки
-- категорий, MCC-коды и исключения.
--
-- 35 MCC-категорий из правил банка плюс системная «Все покупки».
-- «Фастфуд» и «Косметика» не выделены в отдельные привязки: их MCC уже
-- входят в «Кафе и рестораны» и «Красоту». Каршеринг ведётся общей
-- категорией car_rental.
-- ============================================================================

-- 1. Банк.
INSERT INTO bank (name, slug, display_order)
VALUES ('ВТБ', 'vtb', 6)
ON CONFLICT (slug) DO NOTHING;

-- 2. Привязка категорий к банку.
INSERT INTO bank_category (bank_id, category_id, local_name)
SELECT b.id, c.id, v.local_name FROM (
    VALUES
    ('all_purchases',          'Все покупки'),
    ('education',              'Образование'),
    ('air_tickets',            'Авиабилеты'),
    ('railway_tickets',        'Ж/д билеты'),
    ('hotels',                 'Отели'),
    ('transport',              'Транспорт'),
    ('taxi',                   'Такси'),
    ('auto_services',          'Автоуслуги'),
    ('fuel',                   'АЗС'),
    ('pharmacies',             'Аптеки'),
    ('beauty_spa',             'Красота'),
    ('home_repair',            'Дом и ремонт'),
    ('art',                    'Искусство'),
    ('entertainment',          'Развлечения'),
    ('fitness',                'Фитнес'),
    ('medical_clinics',        'Здоровье'),
    ('supermarkets',           'Супермаркеты'),
    ('electronics',            'Электроника'),
    ('restaurants',            'Кафе и рестораны'),
    ('flowers',                'Цветы'),
    ('sport_goods',            'Спортивные товары'),
    ('clothes_shoes',          'Одежда и обувь'),
    ('books',                  'Книги и канцтовары'),
    ('kids_goods',             'Детские товары'),
    ('jewelry',                'Украшения и бижутерия'),
    ('vet_pets',               'Зоотовары'),
    ('digital_goods',          'Цифровой контент'),
    ('alcohol',                'Алкоголь'),
    ('utilities',              'Услуги ЖКХ'),
    ('telecom',                'Услуги связи'),
    ('duty_free',              'Duty Free'),
    ('household_services',     'Бытовые услуги'),
    ('cinema',                 'Театры и кино'),
    ('car_rental',             'Аренда авто'),
    ('travel_agencies',        'Турагентства'),
    ('tolls',                  'Платные дороги')
) AS v(category_slug, local_name)
JOIN bank b ON b.slug = 'vtb'
JOIN category c ON c.slug = v.category_slug
ON CONFLICT (bank_id, category_id) DO NOTHING;

-- 3. MCC-коды по категориям.
-- Образование
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'education'
CROSS JOIN (VALUES
    ('8211'),('8220'),('8241'),('8244'),('8249'),('8299'),('8351')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Авиабилеты
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'air_tickets'
CROSS JOIN (VALUES
    ('3001'),('3002'),('3003'),('3004'),('3005'),('3007'),('3008'),('3009'),
    ('3010'),('3012'),('3013'),('3014'),('3015'),('3016'),('3017'),('3018'),
    ('3019'),('3020'),('3021'),('3022'),('3023'),('3024'),('3025'),('3027'),
    ('3028'),('3029'),('3030'),('3031'),('3033'),('3034'),('3035'),('3036'),
    ('3038'),('3039'),('3040'),('3041'),('3042'),('3043'),('3044'),('3045'),
    ('3046'),('3049'),('3050'),('3051'),('3052'),('3053'),('3054'),('3055'),
    ('3056'),('3057'),('3058'),('3059'),('3060'),('3061'),('3062'),('3063'),
    ('3064'),('3065'),('3066'),('3067'),('3068'),('3069'),('3070'),('3071'),
    ('3072'),('3073'),('3074'),('3075'),('3076'),('3077'),('3078'),('3079'),
    ('3080'),('3081'),('3082'),('3083'),('3084'),('3085'),('3086'),('3087'),
    ('3088'),('3089'),('3090'),('3091'),('3092'),('3093'),('3094'),('3095'),
    ('3096'),('3097'),('3098'),('3099'),('3100'),('3101'),('3102'),('3103'),
    ('3104'),('3105'),('3106'),('3107'),('3108'),('3109'),('3110'),('3112'),
    ('3113'),('3114'),('3115'),('3116'),('3117'),('3118'),('3119'),('3120'),
    ('3121'),('3122'),('3123'),('3124'),('3125'),('3126'),('3127'),('3128'),
    ('3129'),('3130'),('3131'),('3132'),('3133'),('3134'),('3135'),('3137'),
    ('3138'),('3139'),('3140'),('3141'),('3142'),('3143'),('3144'),('3145'),
    ('3146'),('3147'),('3148'),('3149'),('3150'),('3151'),('3152'),('3153'),
    ('3154'),('3155'),('3156'),('3157'),('3158'),('3159'),('3160'),('3161'),
    ('3162'),('3163'),('3164'),('3165'),('3166'),('3167'),('3168'),('3169'),
    ('3170'),('3171'),('3172'),('3173'),('3174'),('3175'),('3176'),('3177'),
    ('3178'),('3179'),('3180'),('3181'),('3182'),('3183'),('3184'),('3185'),
    ('3186'),('3187'),('3188'),('3189'),('3190'),('3191'),('3192'),('3193'),
    ('3194'),('3195'),('3196'),('3197'),('3198'),('3199'),('3200'),('3201'),
    ('3202'),('3203'),('3204'),('3205'),('3207'),('3208'),('3209'),('3210'),
    ('3211'),('3212'),('3213'),('3214'),('3215'),('3216'),('3217'),('3218'),
    ('3219'),('3220'),('3221'),('3222'),('3223'),('3224'),('3225'),('3226'),
    ('3227'),('3228'),('3229'),('3230'),('3231'),('3232'),('3233'),('3234'),
    ('3235'),('3236'),('3237'),('3238'),('3239'),('3240'),('3241'),('3242'),
    ('3243'),('3244'),('3245'),('3246'),('3247'),('3248'),('3249'),('3250'),
    ('3251'),('3252'),('3253'),('3254'),('3255'),('3256'),('3257'),('3258'),
    ('3259'),('3260'),('3261'),('3262'),('3263'),('3264'),('3265'),('3266'),
    ('3267'),('3268'),('3269'),('3270'),('3271'),('3272'),('3273'),('3274'),
    ('3275'),('3276'),('3277'),('3278'),('3279'),('3280'),('3281'),('3282'),
    ('3283'),('3284'),('3285'),('3286'),('3287'),('3288'),('3289'),('3290'),
    ('3291'),('3292'),('3293'),('3294'),('3295'),('3296'),('3297'),('3298'),
    ('3299'),('3300'),('3301')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Ж/д билеты
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'railway_tickets'
CROSS JOIN (VALUES
    ('4011'),('4112')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Отели
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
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
    ('3821'),('3822'),('3823'),('3824'),('3825'),('3826'),('3827'),('3828'),
    ('3829'),('3830'),('3831'),('3832'),('3833'),('3834'),('3835'),('3836'),
    ('7011'),('7012'),('7032'),('7033')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Транспорт
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'transport'
CROSS JOIN (VALUES
    ('4111'),('4131'),('4789')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Такси
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'taxi'
CROSS JOIN (VALUES
    ('4121')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Автоуслуги
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'auto_services'
CROSS JOIN (VALUES
    ('5013'),('5511'),('5521'),('5531'),('5532'),('5533'),('7511'),('7531'),
    ('7534'),('7535'),('7538'),('7542'),('7549')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- АЗС
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'fuel'
CROSS JOIN (VALUES
    ('5172'),('5541'),('5542'),('5552'),('5983'),('9752')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Аптеки
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'pharmacies'
CROSS JOIN (VALUES
    ('5122'),('5292'),('5912')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Красота
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'beauty_spa'
CROSS JOIN (VALUES
    ('5698'),('5977'),('7230'),('7297'),('7298')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Дом и ремонт
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'home_repair'
CROSS JOIN (VALUES
    ('0780'),('1520'),('1711'),('1731'),('1740'),('1750'),('1761'),('1771'),
    ('1799'),('2842'),('5021'),('5039'),('5051'),('5065'),('5072'),('5074'),
    ('5131'),('5169'),('5198'),('5200'),('5211'),('5231'),('5251'),('5261'),
    ('5311'),('5331'),('5712'),('5713'),('5714'),('5718'),('5719'),('5949'),
    ('5950'),('5996'),('5998'),('7622'),('7623'),('7629'),('7641'),('7692'),
    ('7699')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Искусство
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'art'
CROSS JOIN (VALUES
    ('5932'),('5937'),('5970'),('5971'),('5972'),('5973')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Развлечения
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'entertainment'
CROSS JOIN (VALUES
    ('5733'),('5947'),('5968'),('7221'),('7333'),('7395'),('7911'),('7929'),
    ('7932'),('7933'),('7991'),('7996'),('7998'),('7999')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Фитнес
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'fitness'
CROSS JOIN (VALUES
    ('7941'),('7992'),('7997')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Здоровье
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'medical_clinics'
CROSS JOIN (VALUES
    ('4119'),('5975'),('5976'),('8011'),('8021'),('8031'),('8041'),('8042'),
    ('8043'),('8044'),('8049'),('8050'),('8062'),('8071'),('8099')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Супермаркеты
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'supermarkets'
CROSS JOIN (VALUES
    ('5411'),('5412'),('5422'),('5441'),('5451'),('5462'),('5499'),('9751')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Электроника
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'electronics'
CROSS JOIN (VALUES
    ('5044'),('5045'),('5722'),('5732'),('5946'),('5997')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Кафе и рестораны
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'restaurants'
CROSS JOIN (VALUES
    ('5811'),('5812'),('5813'),('5814')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Цветы
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'flowers'
CROSS JOIN (VALUES
    ('5193'),('5992')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Спортивные товары
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'sport_goods'
CROSS JOIN (VALUES
    ('5655'),('5940'),('5941')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Одежда и обувь
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'clothes_shoes'
CROSS JOIN (VALUES
    ('5137'),('5139'),('5611'),('5621'),('5631'),('5651'),('5661'),('5681'),
    ('5691'),('5699'),('5931'),('5948')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Книги и канцтовары
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'books'
CROSS JOIN (VALUES
    ('2741'),('5111'),('5192'),('5942'),('5943'),('5994')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Детские товары
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'kids_goods'
CROSS JOIN (VALUES
    ('5641'),('5945')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Украшения и бижутерия
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'jewelry'
CROSS JOIN (VALUES
    ('5094'),('5944'),('7631')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Зоотовары
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'vet_pets'
CROSS JOIN (VALUES
    ('0742'),('5995')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Цифровой контент
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'digital_goods'
CROSS JOIN (VALUES
    ('5734'),('5735'),('5815'),('5816'),('5817'),('5818'),('7829'),('7841'),
    ('7993'),('7994')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Алкоголь
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'alcohol'
CROSS JOIN (VALUES
    ('5715'),('5921')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Услуги ЖКХ
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'utilities'
CROSS JOIN (VALUES
    ('4900')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Услуги связи
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'telecom'
CROSS JOIN (VALUES
    ('4813'),('4814'),('4815'),('4816'),('4821'),('4899')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Duty Free
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'duty_free'
CROSS JOIN (VALUES
    ('5309')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Бытовые услуги
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'household_services'
CROSS JOIN (VALUES
    ('5697'),('7210'),('7211'),('7216'),('7217'),('7251'),('7342'),('7349')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Театры и кино
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'cinema'
CROSS JOIN (VALUES
    ('7832'),('7833'),('7922')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Аренда авто
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'car_rental'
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

-- Турагентства
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'travel_agencies'
CROSS JOIN (VALUES
    ('4411'),('4723'),('5962')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- Платные дороги
INSERT INTO bank_category_mcc (bank_category_id, mcc_code)
SELECT bc.id, v.mcc FROM bank_category bc
JOIN bank b ON b.id = bc.bank_id AND b.slug = 'vtb'
JOIN category c ON c.id = bc.category_id AND c.slug = 'tolls'
CROSS JOIN (VALUES
    ('4784'),('7523')
) AS v(mcc)
ON CONFLICT DO NOTHING;

-- 4. Исключения: MCC-коды, по которым банк не начисляет кешбэк.
--    Блокируют MCC и в категориях, и в «Все покупки».
INSERT INTO bank_excluded_mcc (bank_id, mcc_code)
SELECT b.id, v.mcc FROM bank b
CROSS JOIN (VALUES
    ('3000'),('3006'),('3011'),('3026'),('3032'),('3037'),('3047'),('3048'),
    ('3111'),('3136'),('3206'),('4215'),('4511'),('4582'),('4722'),('4812'),
    ('4829'),('5046'),('5047'),('5085'),('5262'),('5300'),('5933'),('5960'),
    ('6009'),('6010'),('6011'),('6012'),('6050'),('6051'),('6211'),('6300'),
    ('6381'),('6399'),('6529'),('6530'),('6531'),('6532'),('6533'),('6534'),
    ('6535'),('6536'),('6537'),('6538'),('6540'),('7276'),('7278'),('7299'),
    ('7311'),('7372'),('7389'),('7399'),('7800'),('7801'),('7802'),('7995'),
    ('8398'),('8641'),('8651'),('8661'),('8999'),('9211'),('9222'),('9223'),
    ('9311'),('9390'),('9399'),('9402'),('9406'),('9754')
) AS v(mcc)
WHERE b.slug = 'vtb'
ON CONFLICT (bank_id, mcc_code) DO NOTHING;
