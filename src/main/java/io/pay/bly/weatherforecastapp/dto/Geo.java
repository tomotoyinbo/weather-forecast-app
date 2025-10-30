package io.pay.bly.weatherforecastapp.dto;

/**
 * Data transfer object for a geographical location
 * @param city - String address city name
 * @param state - String address state name
 * @param lat   - Double address geographical latitude
 * @param lon   - Double address geographical longitude
 */
public record Geo(String city, String state, double lat, double lon) {
}
