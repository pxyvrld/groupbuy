package pl.groupbuy.campaign.web;

import org.locationtech.jts.geom.Point;

import pl.groupbuy.common.persistence.GeoPoints;

/** Pickup point in the API: latitude and longitude in degrees (WGS 84) and the address. */
public record PickupDto(double lat, double lng, String address) {

    public static PickupDto of(Point location, String address) {
        return new PickupDto(GeoPoints.lat(location), GeoPoints.lng(location), address);
    }
}
