package io.pay.bly.weatherforecastapp.service;

import io.pay.bly.weatherforecastapp.clients.GeoLocationClient;
import io.pay.bly.weatherforecastapp.clients.OpenMateoClient;
import io.pay.bly.weatherforecastapp.dto.Geo;
import io.pay.bly.weatherforecastapp.dto.CurrentWeatherReport;

import io.pay.bly.weatherforecastapp.model.WeatherReport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(MockitoExtension.class)
class WeatherServiceTest {

    @Mock private GeoLocationClient geoClient;
    @Mock private OpenMateoClient meteoClient;

    @InjectMocks
    private WeatherService service;

    private static final String ZIP = "98012";
    private static final Geo CITY_OF_BOTHELL = new Geo("Bothell", "Washington", 47.85, -122.20);
    private static final CurrentWeatherReport CURRENT_WEATHER_REPORT =
            new CurrentWeatherReport(48.3, Instant.parse("2025-10-30T03:15:00Z"));

    @Test
    @DisplayName("getByZip: builds CurrentWeatherReport from clients (non-cached on first call)")
    void getByZip_happyPath_firstCall() {

        when(geoClient.fetchGeo(ZIP)).thenReturn(CITY_OF_BOTHELL);
        when(meteoClient.fetchCurrentReport(CITY_OF_BOTHELL.lat(), CITY_OF_BOTHELL.lon())).thenReturn(CURRENT_WEATHER_REPORT);

        WeatherReport result = service.getCurrentWeatherReport(ZIP);

        assertThat(result.zip()).isEqualTo(ZIP);
        assertThat(result.city()).isEqualTo("Bothell");
        assertThat(result.state()).isEqualTo("Washington");
        assertThat(result.latitude()).isCloseTo(47.85, within(1e-9));
        assertThat(result.longitude()).isCloseTo(-122.20, within(1e-9));
        assertThat(result.temperatureF()).isCloseTo(48.3, within(1e-9));
        assertThat(result.observedAt()).isEqualTo(Instant.parse("2025-10-30T03:15:00Z"));
        assertThat(result.fromCache()).isFalse();

        verify(geoClient, times(1)).fetchGeo(ZIP);
        verify(meteoClient, times(1)).fetchCurrentReport(CITY_OF_BOTHELL.lat(), CITY_OF_BOTHELL.lon());

        verifyNoMoreInteractions(geoClient, meteoClient);
    }

    @Test
    @DisplayName("getByZip: second call serves from cache (no extra HTTP) and sets fromCache=true")
    void getByZip_secondCall_returnsFromCache() {

        when(geoClient.fetchGeo(ZIP)).thenReturn(CITY_OF_BOTHELL);
        when(meteoClient.fetchCurrentReport(CITY_OF_BOTHELL.lat(), CITY_OF_BOTHELL.lon())).thenReturn(CURRENT_WEATHER_REPORT);

        WeatherReport first = service.getCurrentWeatherReport(ZIP);
        WeatherReport second = service.getCurrentWeatherReport(ZIP);

        assertThat(second.fromCache()).isTrue();
        assertThat(second.temperatureF()).isEqualTo(first.temperatureF()); // same cached payload

        // Only one round-trip to both clients across two calls
        verify(geoClient, times(1)).fetchGeo(ZIP);
        verify(meteoClient, times(1)).fetchCurrentReport(CITY_OF_BOTHELL.lat(), CITY_OF_BOTHELL.lon());

        verifyNoMoreInteractions(geoClient, meteoClient);
    }

    @Test
    @DisplayName("getByAddress: extracts the ZIP at the end, not the house number")
    void getByAddress_usesZipAtEnd_notHouseNumber() {

        when(geoClient.fetchGeo(ZIP)).thenReturn(CITY_OF_BOTHELL);
        when(meteoClient.fetchCurrentReport(CITY_OF_BOTHELL.lat(), CITY_OF_BOTHELL.lon())).thenReturn(CURRENT_WEATHER_REPORT);

        String address = "15901 36th DR SE Bothell, WA 98012";

        WeatherReport result = service.getCurrentWeatherReport(address);

        // Check result came from the ZIP at the end by capturing the arg sent to a geo client
        ArgumentCaptor<String> zipCaptor = ArgumentCaptor.forClass(String.class);
        verify(geoClient).fetchGeo(zipCaptor.capture());

        assertThat(zipCaptor.getValue()).isEqualTo("98012");

        assertThat(result.zip()).isEqualTo("98012");
    }

    @Test
    @DisplayName("getByAddress: no ZIP in input -> IllegalArgumentException")
    void getByAddress_noZip_throws() {

        assertThatThrownBy(() -> service.getCurrentWeatherReport("No zip here, just text"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ZIP");

        verifyNoInteractions(geoClient, meteoClient);
    }

    @Test
    @DisplayName("getByZip: downstream weather provider failure bubbles as IllegalStateException")
    void getByZip_weatherProviderFails_bubbles() {

        when(geoClient.fetchGeo(ZIP)).thenReturn(CITY_OF_BOTHELL);
        when(meteoClient.fetchCurrentReport(CITY_OF_BOTHELL.lat(), CITY_OF_BOTHELL.lon()))
                .thenThrow(new IllegalStateException("Weather provider unavailable"));

        assertThatThrownBy(() -> service.getCurrentWeatherReport(ZIP))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Weather");

        verify(geoClient).fetchGeo(ZIP);
        verify(meteoClient).fetchCurrentReport(CITY_OF_BOTHELL.lat(), CITY_OF_BOTHELL.lon());
        verifyNoMoreInteractions(geoClient, meteoClient);
    }
}
