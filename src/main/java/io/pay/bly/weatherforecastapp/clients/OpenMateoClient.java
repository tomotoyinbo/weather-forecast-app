package io.pay.bly.weatherforecastapp.clients;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.pay.bly.weatherforecastapp.dto.CurrentWeatherReport;
import lombok.Getter;
import lombok.Setter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;

/**
 * Current weather report API client
 */
@Getter
@Setter
@Service
public class OpenMateoClient {

    private final ObjectMapper objectMapper;

    private static final String url = "https://api.open-meteo.com/v1/forecast";

    private final RestClient restClient;

    public OpenMateoClient(ObjectMapper objectMapper, RestClient restClient) {
        this.objectMapper = objectMapper;
        this.restClient = restClient;
    }

    public CurrentWeatherReport fetchCurrentReport(double latitude, double longitude) {

        String queryParam = String.format("?latitude=%f&longitude=%f&current=temperature_2m&temperature_unit=fahrenheit",
                latitude, longitude);

        ResponseEntity<String> resp = restClient.get().uri(url + queryParam).retrieve().toEntity(String.class);

        if (resp.getStatusCode() != HttpStatus.OK || resp.getBody() == null) {
            throw new IllegalStateException("Weather provider unavailable.");
        }

        try {
            JsonNode root = objectMapper.readTree(resp.getBody());

            JsonNode current = root.path("current");
            double tempF = current.path("temperature_2m").asDouble(Double.NaN);
            String time = current.path("time").asText(null);

            if (Double.isNaN(tempF) || time == null) {
                JsonNode currentWeather = root.path("current_weather");
                tempF = currentWeather.path("temperature").asDouble(Double.NaN);
                time = currentWeather.path("time").asText(null);
            }

            if (Double.isNaN(tempF) || time == null) {
                throw new IllegalStateException("Weather data missing.");
            }

            Instant observedAt = parseOpenMeteoTime(root, time);

            return new CurrentWeatherReport(tempF, observedAt);

        } catch (Exception e) {
            throw new IllegalStateException("Failed to parse weather response.", e);
        }
    }

    /** Open-Meteo may omit offset/seconds, e.g., "2025-10-30T03:15". Use utc_offset_seconds/timezone. */
    private static Instant parseOpenMeteoTime(JsonNode root, String time) {
        // 1) If already an ISO instant or offset datetime, use it directly.
        try {
            return Instant.parse(time);
        } catch (Exception ignored) {

        }

        try {
            return OffsetDateTime.parse(time).toInstant();
        } catch (Exception ignored) {

        }

        // 2) Fallback: local date-time and API-provided UTC offset (in seconds).
        int offsetSec = root.path("utc_offset_seconds").asInt(0);

        ZoneOffset offset = ZoneOffset.ofTotalSeconds(offsetSec);

        // Support "yyyy-MM-dd'T'HH:mm" or "...:ss"
        DateTimeFormatter flexible = new DateTimeFormatterBuilder()
                .append(DateTimeFormatter.ISO_LOCAL_DATE)
                .appendLiteral('T')
                .appendPattern("HH:mm[:ss]")
                .toFormatter();

        LocalDateTime ldt = LocalDateTime.parse(time, flexible);

        return ldt.atOffset(offset).toInstant();
    }
}
