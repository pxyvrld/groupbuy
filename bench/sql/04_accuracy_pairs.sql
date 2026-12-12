-- Pairs of points for the accuracy test (docs/benchmark.md, section 6). The start point is drawn
-- like the S1 data (uniform on the surface), the azimuth uniformly from [0, 360) degrees and the
-- nominal distance uniformly from 1-20 km; ST_Project on geography (WGS 84 ellipsoid) gives the
-- end point. The reference distance is ST_Distance on geography, computed when the pairs are read.

CREATE TABLE IF NOT EXISTS bench_accuracy_pair (
    pair_id     integer          NOT NULL,
    lat1        double precision NOT NULL,
    lng1        double precision NOT NULL,
    lat2        double precision NOT NULL,
    lng2        double precision NOT NULL,
    azimuth_deg double precision NOT NULL,
    nominal_m   double precision NOT NULL,
    CONSTRAINT pk_bench_accuracy_pair PRIMARY KEY (pair_id)
);

CREATE OR REPLACE FUNCTION bench_make_accuracy_pairs(p_count integer, p_seed double precision)
    RETURNS void
    LANGUAGE plpgsql
AS $$
BEGIN
    DELETE FROM bench_accuracy_pair;

    PERFORM setseed(p_seed);

    INSERT INTO bench_accuracy_pair (pair_id, lat1, lng1, lat2, lng2, azimuth_deg, nominal_m)
    SELECT s.i, s.lat1, s.lng1,
           ST_Y(CAST(e.point AS geometry)), ST_X(CAST(e.point AS geometry)),
           s.azimuth_deg, s.nominal_m
    FROM (SELECT p.i,
                 bench_lat('S1', p.r_lat) AS lat1,
                 bench_lng('S1', p.r_lng) AS lng1,
                 p.r_azimuth * 360.0 AS azimuth_deg,
                 1000.0 + p.r_distance * (20000.0 - 1000.0) AS nominal_m
          FROM (SELECT i, random() AS r_lat, random() AS r_lng, random() AS r_azimuth,
                       random() AS r_distance
                FROM generate_series(1, p_count) AS i) AS p) AS s
    CROSS JOIN LATERAL (
        SELECT ST_Project(CAST(ST_SetSRID(ST_MakePoint(s.lng1, s.lat1), 4326) AS geography),
                          s.nominal_m, radians(s.azimuth_deg)) AS point) AS e;
END
$$;
