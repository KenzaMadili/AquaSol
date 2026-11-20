package com.aquasol.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;

import com.aquasol.gateway.support.StubBackend;
import com.aquasol.gateway.support.TestTokens;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Test de bout en bout : la vraie Gateway est demarree sur un port aleatoire, avec de FAUX services
 * (user, farm, weather). Le Water Service est volontairement injoignable pour tester l'indisponibilite (503).
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "jwt.secret=" + TestTokens.SECRET,
                "gateway.cors.allowed-origins=http://localhost:5173"
        })
class GatewayIntegrationTest {

    private static final StubBackend USER = start("user");
    private static final StubBackend FARM = start("farm");
    private static final StubBackend SOLAR = start("solar");
    private static final StubBackend WEATHER = start("weather");

    private static StubBackend start(String name) {
        try {
            return new StubBackend(name);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void services(DynamicPropertyRegistry registry) {
        registry.add("USER_SERVICE_URL", USER::url);
        registry.add("FARM_SERVICE_URL", FARM::url);
        registry.add("SOLAR_SERVICE_URL", SOLAR::url);
        registry.add("WEATHER_SERVICE_URL", WEATHER::url);
        registry.add("WATER_SERVICE_URL", () -> "http://127.0.0.1:1"); // rien n'ecoute : service indisponible
    }

    @AfterAll
    static void stop() {
        USER.close();
        FARM.close();
        SOLAR.close();
        WEATHER.close();
    }

    @Value("${local.server.port}")
    private int port;

    private final HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    private HttpResponse<String> send(HttpRequest.Builder builder) throws Exception {
        return client.send(builder.build(), BodyHandlers.ofString());
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
    }

    private static String farmerToken() {
        return TestTokens.token(1, "AGRICULTEUR");
    }

    // ---------- routage ----------

    @Test
    void routesFarmRequestToFarmServiceAndForwardsJwtUnchanged() throws Exception {
        String token = farmerToken();

        HttpResponse<String> response = send(request("/api/farms/7?detail=full")
                .header("Authorization", "Bearer " + token).GET());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("\"service\":\"farm\"").contains("\"path\":\"/api/farms/7\"");
        assertThat(FARM.lastAuthorization).isEqualTo("Bearer " + token);   // JWT transmis tel quel
        assertThat(FARM.lastQuery).isEqualTo("detail=full");                // parametres transmis
        assertThat(FARM.lastMethod).isEqualTo("GET");
    }

    @Test
    void routesUsersRequestToUserService() throws Exception {
        HttpResponse<String> response = send(request("/api/users")
                .header("Authorization", "Bearer " + TestTokens.token(9, "ADMIN")).GET());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("\"service\":\"user\"");
    }

    @Test
    void routesSolarRequestAndForwardsJwtUnchanged() throws Exception {
        String token = farmerToken();
        HttpResponse<String> response = send(request("/api/solar/installations/solar-system-1/production")
                .header("Authorization", "Bearer " + token).GET());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("\"service\":\"solar\"")
                .contains("\"path\":\"/api/solar/installations/solar-system-1/production\"");
        assertThat(SOLAR.lastAuthorization).isEqualTo("Bearer " + token);
    }

    @Test
    void routesWeatherRequestAndForwardsJwtUnchanged() throws Exception {
        String token = farmerToken();
        HttpResponse<String> response = send(request("/api/weather/current?farmId=7")
                .header("Authorization", "Bearer " + token).GET());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("\"service\":\"weather\"").contains("\"path\":\"/api/weather/current\"");
        assertThat(WEATHER.lastAuthorization).isEqualTo("Bearer " + token);
        assertThat(WEATHER.lastQuery).isEqualTo("farmId=7");
    }

    @Test
    void forwardsRequestBodyAndMethod() throws Exception {
        HttpResponse<String> response = send(request("/api/farms")
                .header("Authorization", "Bearer " + farmerToken())
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString("{\"name\":\"Ferme\"}")));

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(FARM.lastMethod).isEqualTo("POST");
        assertThat(FARM.lastBody).isEqualTo("{\"name\":\"Ferme\"}");
    }

    @Test
    void passesServiceErrorsThroughUnchanged() throws Exception {
        HttpResponse<String> response = send(request("/api/farms/999")
                .header("Authorization", "Bearer " + farmerToken()).GET());

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(response.body()).contains("introuvable chez farm");
    }

    // ---------- securite ----------

    @Test
    void loginRouteIsPublicAndReachesUserService() throws Exception {
        HttpResponse<String> response = send(request("/api/auth/login")
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString("{\"email\":\"a@b.c\",\"password\":\"x\"}")));

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(USER.lastPath).isEqualTo("/api/auth/login");
        assertThat(USER.lastAuthorization).isNull();
    }

    @Test
    void protectedRouteWithoutTokenIsRejectedWith401Json() throws Exception {
        HttpResponse<String> response = send(request("/api/farms").GET());

        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.headers().firstValue("Content-Type").orElse("")).contains("application/json");
        assertThat(response.body()).contains("\"status\":401").contains("\"requestId\":\"");
    }

    @Test
    void invalidTokensAreRejectedWith401() throws Exception {
        for (String token : new String[] {
                TestTokens.expired(1, "AGRICULTEUR"),
                TestTokens.signedWithWrongSecret(1, "AGRICULTEUR"),
                "n-importe-quoi"}) {
            HttpResponse<String> response = send(request("/api/farms")
                    .header("Authorization", "Bearer " + token).GET());
            assertThat(response.statusCode()).isEqualTo(401);
        }
    }

    // ---------- erreurs controlees ----------

    @Test
    void unavailableServiceGives503Json() throws Exception {
        HttpResponse<String> response = send(request("/api/water/level")
                .header("Authorization", "Bearer " + farmerToken()).GET());

        assertThat(response.statusCode()).isEqualTo(503);
        assertThat(response.body()).contains("\"status\":503").contains("indisponible");
    }

    @Test
    void unknownApiRouteGivesControlled404() throws Exception {
        HttpResponse<String> response = send(request("/api/inconnu")
                .header("Authorization", "Bearer " + farmerToken()).GET());

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(response.body()).contains("\"status\":404").contains("Aucune route");
    }

    @Test
    void unknownPublicPathAlsoGivesControlled404() throws Exception {
        HttpResponse<String> response = send(request("/n-existe-pas").GET());

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(response.body()).contains("\"status\":404");
    }

    @Test
    void healthEndpointIsPublic() throws Exception {
        assertThat(send(request("/actuator/health").GET()).statusCode()).isEqualTo(200);
    }

    // ---------- correlation ----------

    @Test
    void forwardsClientRequestIdAndEchoesItInResponse() throws Exception {
        HttpResponse<String> response = send(request("/api/farms")
                .header("Authorization", "Bearer " + farmerToken())
                .header("X-Request-Id", "abc-123").GET());

        assertThat(FARM.lastRequestId).isEqualTo("abc-123");
        assertThat(response.headers().firstValue("X-Request-Id")).contains("abc-123");
    }

    @Test
    void generatesRequestIdWhenMissing() throws Exception {
        HttpResponse<String> response = send(request("/api/farms")
                .header("Authorization", "Bearer " + farmerToken()).GET());

        String generated = response.headers().firstValue("X-Request-Id").orElse("");
        assertThat(generated).isNotBlank();
        assertThat(FARM.lastRequestId).isEqualTo(generated);
    }

    // ---------- CORS ----------

    @Test
    void corsPreflightIsAcceptedForTheFrontendOrigin() throws Exception {
        HttpResponse<String> response = send(request("/api/farms")
                .header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "GET")
                .header("Access-Control-Request-Headers", "authorization")
                .method("OPTIONS", BodyPublishers.noBody()));

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Access-Control-Allow-Origin")).contains("http://localhost:5173");
    }

    @Test
    void corsPreflightIsRefusedForAnotherOrigin() throws Exception {
        HttpResponse<String> response = send(request("/api/farms")
                .header("Origin", "http://site-inconnu.example")
                .header("Access-Control-Request-Method", "GET")
                .method("OPTIONS", BodyPublishers.noBody()));

        assertThat(response.statusCode()).isEqualTo(403);
    }
}
