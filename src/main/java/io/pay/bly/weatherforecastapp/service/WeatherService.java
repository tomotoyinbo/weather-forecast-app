package io.pay.bly.weatherforecastapp.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.pay.bly.weatherforecastapp.clients.GeoLocationClient;
import io.pay.bly.weatherforecastapp.clients.OpenMateoClient;
import io.pay.bly.weatherforecastapp.dto.CurrentWeatherReport;
import io.pay.bly.weatherforecastapp.dto.Geo;
import io.pay.bly.weatherforecastapp.model.WeatherReport;
import lombok.Getter;
import lombok.Setter;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Weather service for retrieving a regional weather report for a given address.
 * Weather service depends on OpenMateo API {@link OpenMateoClient} which accepts
 * address location geographical latitude and longitude, as such a weather service
 * first parse input address for zip code and call {@link GeoLocationClient}
 * with extracted zip code.
 * </br>
 * <bold>Note the result set is cached for with a TTL of 30 minutes.</bold>
 */
@Getter
@Setter
@Service
public class WeatherService {

    private static final Pattern ZIP_REGEX = Pattern.compile("(?<!\\d)\\d{5}(?:-\\d{4})?(?!\\d)");

    private final RestClient http = RestClient.create();

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final GeoLocationClient geoLocationClient;

    private final OpenMateoClient openMateoClient;

    private final Cache<String, WeatherReport> cache = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofMinutes(30))
            .maximumSize(2000)
            .build();

    public WeatherService(GeoLocationClient geoLocationClient,
                          OpenMateoClient openMateoClient) {

        this.geoLocationClient = geoLocationClient;
        this.openMateoClient = openMateoClient;
    }

    public WeatherReport getCurrentWeatherReport(String address) {

        String zip = parseZip(address)
                .orElseThrow(() -> new IllegalArgumentException("No valid 5-digit US ZIP found in the address."));

        return getWeatherReportByZip(zip);
    }

    public WeatherReport getWeatherReportByZip(String zip) {

        WeatherReport cached = cache.getIfPresent(zip);

        if (cached != null) {
            return cached.withCacheFlag(true);
        }

        Geo geo = geoLocationClient.fetchGeo(zip);

        CurrentWeatherReport currentReport = openMateoClient.fetchCurrentReport(geo.lat(), geo.lon());

        WeatherReport weatherReport = new WeatherReport(
                zip,
                geo.city(),
                geo.state(),
                geo.lat(),
                geo.lon(),
                currentReport.temperatureF(),
                currentReport.observedAt(),
                false // default; will be flipped only when served from cache
        );

        cache.put(zip, weatherReport);

        return weatherReport;
    }

    private Optional<String> parseZip(String address) {

        Matcher matcher = ZIP_REGEX.matcher(address);

        String last = null;

        while (matcher.find()) last = matcher.group();

        return Optional.ofNullable(last);
    }
}
