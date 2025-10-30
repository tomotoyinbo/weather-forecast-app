package io.pay.bly.weatherforecastapp.clients;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.pay.bly.weatherforecastapp.dto.Geo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.data.Offset.offset;
import static org.springframework.http.HttpStatus.OK;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

class GeoLocationClientTest {

    private static final String BASE_URL = "https://api.zippopotam.us";
    private GeoLocationClient client;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {

        RestClient.Builder builder = RestClient.builder();

        this.server = MockRestServiceServer.bindTo(builder).build();

        RestClient restClient = builder.baseUrl(BASE_URL).build();
        ObjectMapper objectMapper = new ObjectMapper();
        this.client = new GeoLocationClient(objectMapper, restClient);
    }

    @Test
    @DisplayName("200 OK: parses city/state/lat/lon from Zippopotam.us")
    void fetchGeo_success() {

        String zip = "98012";

        String body = """
            {
              "post code": "98012",
              "country": "United States",
              "places": [
                {
                  "place name": "Bothell",
                  "state": "Washington",
                  "latitude": "47.8500",
                  "longitude": "-122.2000"
                }
              ]
            }
            """;

        server.expect(once(), requestTo(BASE_URL + "/us/" + zip))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(OK)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(body));

        Geo geo = client.fetchGeo(zip);

        assertThat(geo.city()).isEqualTo("Bothell");
        assertThat(geo.state()).isEqualTo("Washington");
        assertThat(geo.lat()).isCloseTo(47.85, offset(1e-6));
        assertThat(geo.lon()).isCloseTo(-122.20, offset(1e-6));

        server.verify();
    }

    @Test
    @DisplayName("200 OK with multiple places: uses first place")
    void fetchGeo_success_multiplePlaces_usesFirst() {

        String zip = "12345";

        String body = """
            {
              "post code": "12345",
              "country": "United States",
              "places": [
                {
                  "place name": "Alpha City",
                  "state": "AA",
                  "latitude": "10.0000",
                  "longitude": "-20.0000"
                },
                {
                  "place name": "Beta City",
                  "state": "BB",
                  "latitude": "11.0000",
                  "longitude": "-21.0000"
                }
              ]
            }
            """;

        server.expect(once(), requestTo(BASE_URL + "/us/" + zip))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(OK)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(body));

        Geo geo = client.fetchGeo(zip);

        assertThat(geo.city()).isEqualTo("Alpha City");
        assertThat(geo.state()).isEqualTo("AA");
        assertThat(geo.lat()).isCloseTo(10.0, offset(1e-6));
        assertThat(geo.lon()).isCloseTo(-20.0, offset(1e-6));

        server.verify();
    }

    @Test
    @DisplayName("404 NOT FOUND: throws IllegalArgumentException")
    void fetchGeo_notFound_throws() {

        String zip = "99999";

        server.expect(once(), requestTo(BASE_URL + "/us/" + zip))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(NOT_FOUND));

        assertThatThrownBy(() -> client.fetchGeo(zip))
                .isInstanceOf(HttpClientErrorException.class);

        server.verify();
    }

    @Test
    @DisplayName("200 OK but malformed JSON: throws IllegalArgumentException")
    void fetchGeo_malformedJson_throws() {

        String zip = "98012";

        String body = """
            { "foobar": [ { "place name": 123, "state": null, "latitude": true } ] }
            """;

        server.expect(once(), requestTo(BASE_URL + "/us/" + zip))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(OK)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(body));

        assertThatThrownBy(() -> client.fetchGeo(zip))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("parse");

        server.verify();
    }

    @Test
    @DisplayName("200 OK but missing places array: throws IllegalArgumentException")
    void fetchGeo_missingPlaces_throws() {

        String zip = "98012";

        String body = """
            { "post code": "98012", "country": "United States", "places": [] }
            """;

        server.expect(once(), requestTo(BASE_URL + "/us/" + zip))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(OK)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(body));

        assertThatThrownBy(() -> client.fetchGeo(zip))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("parse");

        server.verify();
    }
}
