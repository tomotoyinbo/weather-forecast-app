package io.pay.bly.weatherforecastapp.clients;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.pay.bly.weatherforecastapp.dto.CurrentWeatherReport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.RequestMatcher;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.Instant;

import static org.assertj.core.api.Assertions.*;
import static org.assertj.core.data.Offset.offset;
import static org.springframework.http.HttpStatus.*;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

class OpenMateoClientTest {

    private static final String BASE_URL = "https://api.open-meteo.com";
    private OpenMateoClient client;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();

        this.server = MockRestServiceServer.bindTo(builder).build();

        RestClient restClient = builder.baseUrl(BASE_URL).build();
        ObjectMapper objectMapper = new ObjectMapper();
        this.client = new OpenMateoClient(objectMapper, restClient);
    }

    @Test
    @DisplayName("Happy path (New schema - current): Parses temperature + time without offset (utc_offset_seconds = 0)")
    void getCurrent_success_newSchema_noOffset() {

        double lat = 47.621212;
        double lon = -122.33495;

        String body = """
            {
              "latitude": 47.621212,
              "longitude": -122.33495,
              "utc_offset_seconds": 0,
              "timezone": "GMT",
              "current_units": { "time":"iso8601", "interval":"seconds", "temperature_2m":"°F" },
              "current": { "time":"2025-10-30T03:15", "interval":900, "temperature_2m":48.3 }
            }
            """;

        server.expect(once(), uriAndQueryMatcher("/v1/forecast", lat, lon))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(OK).contentType(MediaType.APPLICATION_JSON).body(body));

        CurrentWeatherReport currentReport = client.fetchCurrentReport(lat, lon);

        assertThat(currentReport.temperatureF()).isCloseTo(48.3, offset(1e-6));
        // 03:15 local at GMT (offset 0) => 03:15Z
        assertThat(currentReport.observedAt()).isEqualTo(Instant.parse("2025-10-30T03:15:00Z"));

        server.verify();
    }

    @Test
    @DisplayName("New schema (current): applies utc_offset_seconds when time lacks offset")
    void getCurrent_success_newSchema_withOffset() {

        double lat = 40.0;
        double lon = -3.7;

        String body = """
            {
              "latitude": 40.0,
              "longitude": -3.7,
              "utc_offset_seconds": 3600,
              "timezone": "Europe/Madrid",
              "current_units": { "time":"iso8601", "interval":"seconds", "temperature_2m":"°F" },
              "current": { "time":"2025-10-30T03:15", "interval":900, "temperature_2m":60.0 }
            }
            """;

        server.expect(once(), uriAndQueryMatcher("/v1/forecast", lat, lon))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(OK).contentType(MediaType.APPLICATION_JSON).body(body));

        CurrentWeatherReport currentReport = client.fetchCurrentReport(lat, lon);

        assertThat(currentReport.temperatureF()).isCloseTo(60.0, offset(1e-6));
        // utc_offset_seconds = +3600 (UTC+1): 03:15+01:00 => 02:15Z
        assertThat(currentReport.observedAt()).isEqualTo(Instant.parse("2025-10-30T02:15:00Z"));

        server.verify();
    }

    @Test
    @DisplayName("Legacy schema (current_weather): parses temperature + time")
    void getCurrent_success_legacySchema() {

        double lat = 47.61;
        double lon = -122.33;

        String body = """
            {
              "latitude": 47.61,
              "longitude": -122.33,
              "utc_offset_seconds": 0,
              "timezone": "GMT",
              "current_weather": { "time":"2025-10-30T04:00Z", "temperature":50.5 }
            }
            """;

        server.expect(once(), uriAndQueryMatcher("/v1/forecast", lat, lon))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(OK).contentType(MediaType.APPLICATION_JSON).body(body));

        CurrentWeatherReport currentReport = client.fetchCurrentReport(lat, lon);

        assertThat(currentReport.temperatureF()).isCloseTo(50.5, offset(1e-6));
        assertThat(currentReport.observedAt()).isEqualTo(Instant.parse("2025-10-30T04:00:00Z"));

        server.verify();
    }

    @Test
    @DisplayName("Provider unresponsive -> throws IllegalStateException")
    void getCurrent_non200_throws() {

        double lat = 10;
        double lon = 20;

        server.expect(once(), uriAndQueryMatcher("/v1/forecast", lat, lon))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(SERVICE_UNAVAILABLE));

        assertThatThrownBy(() -> client.fetchCurrentReport(lat, lon))
                .isInstanceOf(HttpServerErrorException.class);

        server.verify();
    }

    @Test
    @DisplayName("200 OK but missing fields -> throws IllegalStateException")
    void getCurrent_malformed_throws() {

        double lat = 10;
        double lon = 20;

        String body = """
            {
              "latitude": 10.0,
              "longitude": 20.0,
              "current": { "interval":900 }  // missing time and temperature
            }
            """;

        server.expect(once(), uriAndQueryMatcher("/v1/forecast", lat, lon))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(OK).contentType(MediaType.APPLICATION_JSON).body(body));

        assertThatThrownBy(() -> client.fetchCurrentReport(lat, lon))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("parse");

        server.verify();
    }

    // --------- test helpers ------------------------------------------------------------ //

    private static RequestMatcher uriAndQueryMatcher(String path, double lat, double lon) {

        return request -> {
            URI uri = request.getURI();
            assertThat(uri.getHost()).isEqualTo("api.open-meteo.com");
            assertThat(uri.getPath()).isEqualTo(path);

            MultiValueMap<String, String> queryParams = UriComponentsBuilder.fromUri(uri).build().getQueryParams();
            assertThat(queryParams.getFirst("current")).contains("temperature_2m");
            assertThat(queryParams.getFirst("temperature_unit")).isNotNull(); // usually "Fahrenheit"
            assertThat(parseDouble(queryParams.getFirst("latitude"))).isCloseTo(lat, offset(1e-6));
            assertThat(parseDouble(queryParams.getFirst("longitude"))).isCloseTo(lon, offset(1e-6));
        };
    }

    private static double parseDouble(String s) {
        assertThat(s).as("query param must be present").isNotNull();
        return Double.parseDouble(s);
    }
}
