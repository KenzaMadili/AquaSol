package com.aquasol.notification.farm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class FarmClientTest {

    @Test
    void returnsTheUsersFarmIdsAndForwardsTheCallersJwt() {
        var builder = RestClient.builder().baseUrl("http://farm-service");
        var server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://farm-service/api/farms"))
                .andExpect(header("Authorization", "Bearer user-jwt"))
                .andRespond(withSuccess("""
                        [{"id":5,"name":"Ferme A","location":"Marrakech","ownerId":7},
                         {"id":9,"name":"Ferme B","location":"Agadir","ownerId":7}]
                        """, MediaType.APPLICATION_JSON));

        var ids = new FarmClient(builder, "http://farm-service").farmIdsOf("Bearer user-jwt");

        assertThat(ids).containsExactly(5L, 9L);
        server.verify();
    }

    @Test
    void turnsAFarmServiceErrorIntoAFarmServiceException() {
        var builder = RestClient.builder().baseUrl("http://farm-service");
        var server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://farm-service/api/farms")).andRespond(withServerError());

        var client = new FarmClient(builder, "http://farm-service");

        assertThatThrownBy(() -> client.farmIdsOf("Bearer user-jwt"))
                .isInstanceOf(FarmServiceException.class);
    }
}
