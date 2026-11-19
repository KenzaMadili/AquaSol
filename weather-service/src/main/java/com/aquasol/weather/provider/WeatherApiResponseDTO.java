package com.aquasol.weather.provider;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/** Only the WeatherAPI.com response fields used by the mapper. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record WeatherApiResponseDTO(Location location, Current current, Forecast forecast) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Location(String name, String region, String country, double lat, double lon, String tz_id) {
        public String displayName() {
            return String.join(", ", java.util.stream.Stream.of(name, region, country)
                    .filter(value -> value != null && !value.isBlank()).distinct().toList());
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Current(@JsonProperty("last_updated_epoch") long lastUpdatedEpoch,
                          @JsonProperty("temp_c") double tempC,
                          Integer humidity,
                          @JsonProperty("wind_kph") Double windKph,
                          @JsonProperty("precip_mm") Double precipMm,
                          Condition condition) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Forecast(List<ForecastDay> forecastday) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ForecastDay(List<Hour> hour) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Hour(@JsonProperty("time_epoch") long timeEpoch,
                       @JsonProperty("temp_c") double tempC,
                       @JsonProperty("chance_of_rain") Integer chanceOfRain,
                       @JsonProperty("precip_mm") Double precipMm,
                       @JsonProperty("wind_kph") Double windKph,
                       Condition condition) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Condition(String text) { }
}
