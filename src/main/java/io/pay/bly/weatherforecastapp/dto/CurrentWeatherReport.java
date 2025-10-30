package io.pay.bly.weatherforecastapp.dto;

import java.time.Instant;

/**
 * Current weather report for a particular geographical location
 * @param temperatureF - Double current temperature in fahrenheit
 * @param observedAt - Temperate reading timestamp
 */
public record CurrentWeatherReport(double temperatureF, Instant observedAt) {
}
