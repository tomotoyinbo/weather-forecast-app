package io.pay.bly.weatherforecastapp.model;

import java.time.Instant;

public record WeatherReport(String zip,
                            String city,
                            String state,
                            double latitude,
                            double longitude,
                            double temperatureF,
                            Instant observedAt,
                            boolean fromCache) {

    public WeatherReport withCacheFlag(boolean flag) {
        return new WeatherReport(zip, city, state, latitude, longitude, temperatureF, observedAt, flag);
    }
}
