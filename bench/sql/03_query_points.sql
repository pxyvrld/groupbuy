-- Query points (docs/benchmark.md, 3.3): drawn in the area of a scenario in the same way as its
-- campaigns, with a seed of their own. Kind 'warmup' for the warm-up queries, 'measure' for the
-- measured ones; each kind has its own seed, so the measured points do not depend on the number
-- of warm-up points. The same sequence serves all methods, radii and sizes of a scenario.

CREATE TABLE IF NOT EXISTS bench_query_point (
    scenario text             NOT NULL,
    kind     text             NOT NULL,
    seq      integer          NOT NULL,
    lat      double precision NOT NULL,
    lng      double precision NOT NULL,
    CONSTRAINT pk_bench_query_point PRIMARY KEY (scenario, kind, seq),
    CONSTRAINT ck_bench_query_point_kind CHECK (kind IN ('warmup', 'measure'))
);

CREATE OR REPLACE FUNCTION bench_make_query_points(p_scenario text, p_kind text, p_count integer,
                                                   p_seed double precision)
    RETURNS void
    LANGUAGE plpgsql
AS $$
BEGIN
    PERFORM bench_check_scenario(p_scenario);

    DELETE FROM bench_query_point WHERE scenario = p_scenario AND kind = p_kind;

    PERFORM setseed(p_seed);

    INSERT INTO bench_query_point (scenario, kind, seq, lat, lng)
    SELECT p_scenario, p_kind, p.i, bench_lat(p_scenario, p.r_lat), bench_lng(p_scenario, p.r_lng)
    FROM (SELECT i, random() AS r_lat, random() AS r_lng
          FROM generate_series(1, p_count) AS i) AS p;
END
$$;
