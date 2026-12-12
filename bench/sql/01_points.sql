-- Sampling of points in the area of a scenario (docs/benchmark.md, 3.1 and 3.2), shared by the
-- campaigns, the query points and the accuracy pairs. r is a value of random() from [0, 1).
--
-- S1 "Polska": uniform on the surface of the sphere in 49.0-54.8 N, 14.1-24.1 E; the latitude is
-- drawn through its sine (equal ranges of the sine are bands of equal area).
-- S2 "Krakow": uniform in degrees in about 30 x 30 km around (50.0614, 19.9366).

CREATE OR REPLACE FUNCTION bench_lat(p_scenario text, r double precision)
    RETURNS double precision
    LANGUAGE sql IMMUTABLE STRICT
AS $$
    SELECT CASE p_scenario
        WHEN 'S1' THEN degrees(asin(sin(radians(49.0)) + r * (sin(radians(54.8)) - sin(radians(49.0)))))
        WHEN 'S2' THEN 49.9265 + r * (50.1963 - 49.9265)
    END
$$;

CREATE OR REPLACE FUNCTION bench_lng(p_scenario text, r double precision)
    RETURNS double precision
    LANGUAGE sql IMMUTABLE STRICT
AS $$
    SELECT CASE p_scenario
        WHEN 'S1' THEN 14.1 + r * (24.1 - 14.1)
        WHEN 'S2' THEN 19.7265 + r * (20.1467 - 19.7265)
    END
$$;

CREATE OR REPLACE FUNCTION bench_check_scenario(p_scenario text)
    RETURNS void
    LANGUAGE plpgsql
AS $$
BEGIN
    IF p_scenario IS NULL OR p_scenario NOT IN ('S1', 'S2') THEN
        RAISE EXCEPTION 'Unknown scenario %', p_scenario;
    END IF;
END
$$;
