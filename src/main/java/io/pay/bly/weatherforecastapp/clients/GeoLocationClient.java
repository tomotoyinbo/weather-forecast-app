package io.pay.bly.weatherforecastapp.clients;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.pay.bly.weatherforecastapp.dto.Geo;
import lombok.Getter;
import lombok.Setter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Getter
@Setter
@Component
public class GeoLocationClient {

    private final ObjectMapper objectMapper;

    private String url = "https://api.zippopotam.us/us/";

    private final RestClient restClient;

    public GeoLocationClient(ObjectMapper objectMapper, RestClient restClient) {
        this.objectMapper = objectMapper;
        this.restClient = restClient;
    }

    /**
     * Given an address zip code (or Postal code) return the associated geographical location
     * @param zip String address zip code (or Postal code)
     * @return Geo geographical location Record
     */
    public Geo fetchGeo(String zip) {

        ResponseEntity<String> resp = restClient.get().uri(url + zip).retrieve().toEntity(String.class);

        if (resp.getStatusCode() != HttpStatus.OK || resp.getBody() == null) {
            throw new IllegalArgumentException("ZIP code not found: " + zip);
        }

        try {

            JsonNode root = objectMapper.readTree(resp.getBody());

            String city = root.path("places").get(0).path("place name").asText();

            String state = root.path("places").get(0).path("state").asText();

            double lat = root.path("places").get(0).path("latitude").asDouble();
            double lon = root.path("places").get(0).path("longitude").asDouble();

            return new Geo(city, state, lat, lon);

        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to parse geocode response for ZIP: " + zip);
        }
    }
}
