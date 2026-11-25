package com.aquasol.weather.farm;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class FarmClientTest {
    @Test
    void retrievesFarmLocationAndForwardsTheCallersJwt() {
        var builder = RestClient.builder().baseUrl("http://farm-service");
        var server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://farm-service/api/farms/15"))
                .andExpect(header("Authorization", "Bearer user-jwt"))
                .andRespond(withSuccess("""
                        {"id":15,"name":"Demo farm","location":"Marrakech, Morocco"}
                        """, org.springframework.http.MediaType.APPLICATION_JSON));

        var farm = new FarmClient(builder, "http://farm-service").getFarm(15, "Bearer user-jwt");

        assertEquals("Marrakech, Morocco", farm.location());
        server.verify();
    }
}
