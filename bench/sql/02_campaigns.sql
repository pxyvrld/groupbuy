-- Synthetic campaigns (docs/benchmark.md, 3.1): p_n campaigns of one scenario in the table
-- campaigns from the Flyway migrations. The caller empties the table before and runs
-- VACUUM (ANALYZE) after (VACUUM cannot run inside a function).
--
-- setseed() and all random() calls run inside one call of the function, so the same seed gives
-- the same points; a smaller set is a prefix of a larger one (row i always gets the same point).
-- Ids are derived from the row number, so they are the same in every run.
-- All campaigns are OPEN with a deadline in the future, so n is the number of active campaigns.
-- Other columns hold constants of realistic length (title about 40, description about 300
-- characters); no price tiers and no participations (the measurement does not read them).

CREATE OR REPLACE FUNCTION bench_load_campaigns(p_scenario text, p_n integer, p_seed double precision)
    RETURNS void
    LANGUAGE plpgsql
AS $$
DECLARE
    organizer constant uuid := '00000000-0000-4000-8000-00000000b001';
    description constant text := rpad('Wspólny zakup w ramach badania wydajności wyszukiwania kampanii '
        || 'w promieniu. Kampania syntetyczna: organizator zbiera zamówienia do terminu, po osiągnięciu '
        || 'progu cena spada dla wszystkich uczestników, a odbiór jest osobisty w punkcie odbioru. ', 300, '.');
BEGIN
    PERFORM bench_check_scenario(p_scenario);

    INSERT INTO users (id, email, password_hash, display_name)
    VALUES (organizer, 'organizer@bench.invalid', '-', 'Organizator syntetyczny')
    ON CONFLICT (id) DO NOTHING;

    PERFORM setseed(p_seed);

    INSERT INTO campaigns (id, organizer_id, title, description, category, base_price,
                           min_participants, max_participants, participant_count, deadline,
                           pickup_address, pickup_location, pickup_time, status)
    SELECT md5('bench-' || p.i)::uuid,
           organizer,
           'Syntetyczna kampania badawcza nr ' || lpad(p.i::text, 7, '0'),
           description,
           (ARRAY['FOOD', 'HOME', 'GARDEN', 'BEAUTY', 'SPORT', 'ELECTRONICS', 'OTHER'])[1 + p.i % 7],
           49.99,
           5,
           50,
           0,
           now() + interval '30 days',
           'ul. Syntetyczna ' || p.i || ', punkt odbioru',
           CAST(ST_SetSRID(ST_MakePoint(bench_lng(p_scenario, p.r_lng), bench_lat(p_scenario, p.r_lat)), 4326)
               AS geography),
           now() + interval '32 days',
           'OPEN'
    FROM (SELECT i, random() AS r_lat, random() AS r_lng
          FROM generate_series(1, p_n) AS i) AS p;
END
$$;
