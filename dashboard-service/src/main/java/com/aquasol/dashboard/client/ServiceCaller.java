package com.aquasol.dashboard.client;

import java.time.Duration;

import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Appel GET vers un autre service, avec des delais explicites (connexion et lecture) et le JWT de l utilisateur
 * transmis tel quel. Spring Boot 4 ne fournit plus de RestClient.Builder automatique : on construit le client
 * nous-memes, et les delais sont poses ici (ils ne dependent donc d aucune propriete spring.http.client.*).
 */
public class ServiceCaller {

    private final RestClient client;

    public ServiceCaller(String baseUrl, int connectTimeoutMs, int readTimeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    /**
     * @throws ServiceCallException statut HTTP d erreur (404, 403, 500...) ou service qui ne repond pas (statut 0)
     */
    public <T> T get(String uri, String authorization, Class<T> type, Object... uriVariables) {
        try {
            return client.get().uri(uri, uriVariables)
                    .header("Authorization", authorization)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (request, response) -> {
                        throw new ServiceCallException(response.getStatusCode().value(),
                                "HTTP " + response.getStatusCode().value() + " sur " + uri);
                    })
                    .body(type);
        } catch (ServiceCallException e) {
            throw e;
        } catch (RestClientException e) {
            throw new ServiceCallException(0, "Pas de reponse utilisable sur " + uri + " : " + e.getMessage());
        }
    }
}
