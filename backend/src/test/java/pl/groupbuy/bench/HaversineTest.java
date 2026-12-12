package pl.groupbuy.bench;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

class HaversineTest {

    private static final double R = Haversine.EARTH_RADIUS_KM;

    @Test
    void usesMeanEarthRadiusOfIugg() {
        assertThat(R).isEqualTo(6371.0088);
    }

    @Test
    void samePointIsZero() {
        assertThat(Haversine.distanceKm(50.0614, 19.9366, 50.0614, 19.9366)).isZero();
    }

    @Test
    void oneDegreeOfLongitudeOnEquatorIsOne360thOfCircumference() {
        assertThat(Haversine.distanceKm(0, 0, 0, 1)).isCloseTo(2 * Math.PI * R / 360, within(1e-9));
        assertThat(Haversine.distanceKm(0, 0, 0, 1)).isCloseTo(111.19508, within(1e-5));
    }

    @Test
    void equatorToPoleIsQuarterOfCircumference() {
        assertThat(Haversine.distanceKm(0, 0, 90, 0)).isCloseTo(Math.PI * R / 2, within(1e-9));
    }

    @Test
    void antipodesAreHalfOfCircumference() {
        // asin is ill-conditioned near 1, so rounding of the input moves the result by fractions of a metre.
        assertThat(Haversine.distanceKm(0, 0, 0, 180)).isCloseTo(Math.PI * R, within(1e-3));
        assertThat(Haversine.distanceKm(10, 20, -10, -160)).isCloseTo(Math.PI * R, within(1e-3));
    }

    @Test
    void oneDegreeOfLatitudeIsTheSameEverywhere() {
        double atEquator = Haversine.distanceKm(0, 30, 1, 30);
        double inPoland = Haversine.distanceKm(50, 30, 51, 30);

        assertThat(inPoland).isCloseTo(atEquator, within(1e-9));
    }

    @Test
    void oneDegreeOfLongitudeShrinksWithCosineOfLatitude() {
        // Along a parallel the great circle is a little shorter than the arc of the parallel.
        double alongParallel = 2 * Math.PI * R / 360 * Math.cos(Math.toRadians(50));

        assertThat(Haversine.distanceKm(50, 19, 50, 20)).isCloseTo(alongParallel, within(0.01));
    }

    @Test
    void isSymmetric() {
        assertThat(Haversine.distanceKm(50.0614, 19.9366, 52.2297, 21.0122))
                .isEqualTo(Haversine.distanceKm(52.2297, 21.0122, 50.0614, 19.9366));
    }

    @Test
    void matchesKnownDistances() {
        // Nashville BNA - Los Angeles LAX, the classic haversine example: 2887.26 km for R = 6372.8 km.
        assertThat(Haversine.distanceKm(36.12, -86.67, 33.94, -118.40))
                .isCloseTo(2887.26 * R / 6372.8, within(0.01));
        // Kraków (Rynek Główny) - Warszawa (Plac Zamkowy), about 252 km in a straight line.
        assertThat(Haversine.distanceKm(50.0614, 19.9366, 52.2297, 21.0122)).isCloseTo(252.5, within(0.1));
    }
}
