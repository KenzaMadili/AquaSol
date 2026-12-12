package com.aquasol.weather.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.util.concurrent.TimeUnit;

// @EnableCaching est ici, avec le CacheManager : les tests @WebMvcTest (Boot 4) ne chargent
// ni l'un ni l'autre, au lieu d'exiger un CacheManager absent.
@Configuration
@EnableCaching
public class WeatherProviderConfig {
    @Bean
    RestClient weatherRestClient(RestClient.Builder builder, WeatherProviderProperties properties) {
        var requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.connectTimeout());
        requestFactory.setReadTimeout(properties.readTimeout());
        return builder.baseUrl(properties.baseUrl().toString())
                .requestFactory(requestFactory)
                .build();
    }

    @Bean
    CacheManager cacheManager(WeatherProviderProperties properties) {
        var manager = new CaffeineCacheManager("currentWeather", "weatherForecast");
        manager.setCaffeine(Caffeine.newBuilder().maximumSize(10_000));
        manager.setCacheNames(java.util.List.of("currentWeather", "weatherForecast"));
        manager.setAllowNullValues(false);
        // Separate caches have different freshness requirements.
        manager.registerCustomCache("currentWeather", Caffeine.newBuilder()
                .maximumSize(10_000).expireAfterWrite(properties.currentCacheTtl().toMillis(), TimeUnit.MILLISECONDS).build());
        manager.registerCustomCache("weatherForecast", Caffeine.newBuilder()
                .maximumSize(10_000).expireAfterWrite(properties.forecastCacheTtl().toMillis(), TimeUnit.MILLISECONDS).build());
        return manager;
    }
}
