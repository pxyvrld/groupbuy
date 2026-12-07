package pl.groupbuy.common.persistence;

import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;

/**
 * Conversion between API coordinates (latitude, longitude) and JTS points in WGS 84 (SRID 4326).
 * JTS and PostGIS keep coordinates in the order (x = longitude, y = latitude); this class is the
 * only place where the order is swapped.
 */
public final class GeoPoints {

    public static final int WGS84_SRID = 4326;

    private static final GeometryFactory FACTORY = new GeometryFactory(new PrecisionModel(), WGS84_SRID);

    private GeoPoints() {
    }

    /** Point at the given latitude and longitude (degrees, WGS 84). */
    public static Point of(double lat, double lng) {
        return FACTORY.createPoint(new Coordinate(lng, lat));
    }

    public static double lat(Point point) {
        return point.getY();
    }

    public static double lng(Point point) {
        return point.getX();
    }
}
