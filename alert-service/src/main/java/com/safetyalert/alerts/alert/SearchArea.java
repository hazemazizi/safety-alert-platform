package com.safetyalert.alerts.alert;

/**
 * A circle on the map. The box around it is a cheap filter for the database; {@link #distanceKm} then gives
 * the exact distance, because the corners of the box are outside the circle.
 */
record SearchArea(double lat, double lng, double radiusKm) {

    private static final double EARTH_RADIUS_KM = 6371.0088;

    double south() {
        return lat - latitudeSpan();
    }

    double north() {
        return lat + latitudeSpan();
    }

    double west() {
        return coversAllLongitudes() ? -180 : lng - longitudeSpan();
    }

    double east() {
        return coversAllLongitudes() ? 180 : lng + longitudeSpan();
    }

    /** Great-circle distance from the centre, with the haversine formula. */
    double distanceKm(double otherLat, double otherLng) {
        double sinLat = Math.sin(Math.toRadians(otherLat - lat) / 2);
        double sinLng = Math.sin(Math.toRadians(otherLng - lng) / 2);
        double a = sinLat * sinLat
                + Math.cos(Math.toRadians(lat)) * Math.cos(Math.toRadians(otherLat)) * sinLng * sinLng;
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.min(1, Math.sqrt(a)));
    }

    private double latitudeSpan() {
        return Math.toDegrees(radiusKm / EARTH_RADIUS_KM);
    }

    /** Degrees of longitude get narrower towards the poles, so the box must get wider. */
    private double longitudeSpan() {
        return Math.toDegrees(Math.asin(Math.sin(radiusKm / EARTH_RADIUS_KM) / Math.cos(Math.toRadians(lat))));
    }

    /** At a pole or across the 180° meridian a simple box does not work: only latitude narrows the search. */
    private boolean coversAllLongitudes() {
        return south() <= -90 || north() >= 90
                || lng - longitudeSpan() < -180 || lng + longitudeSpan() > 180;
    }
}
