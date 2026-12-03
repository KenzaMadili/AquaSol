package com.aquasol.farm.farm;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.aquasol.farm.support.TestTokens;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Test de bout en bout (securite + API + JPA sur une base H2 en memoire) du critere
 * d'acceptation : "un utilisateur ne peut pas acceder aux exploitations d'un autre utilisateur".
 */
@SpringBootTest(properties = {
        "jwt.secret=" + TestTokens.SECRET,
        "spring.datasource.url=jdbc:h2:mem:farmtest;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
class FarmOwnershipApiTest {

    private static final String BODY =
            "{\"name\":\"Ferme Nord\",\"location\":\"Marrakech\",\"areaHectares\":12.5}";
    private static final String UPDATED_BODY =
            "{\"name\":\"Ferme Modifiee\",\"location\":\"Agadir\",\"areaHectares\":20}";

    @Autowired
    private MockMvc mockMvc;

    private static String auth(long userId) {
        return "Bearer " + TestTokens.token(userId, "AGRICULTEUR");
    }

    private long createFarmAs(long userId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/farms")
                        .header("Authorization", auth(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ownerId").value(userId))
                .andReturn();
        return ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$.id")).longValue();
    }

    @Test
    void userCannotReadUpdateOrDeleteAnotherUsersFarm() throws Exception {
        long farmId = createFarmAs(101);

        // L'utilisateur 102 ne voit, ne modifie et ne supprime rien
        mockMvc.perform(get("/api/farms/" + farmId).header("Authorization", auth(102)))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/farms/" + farmId).header("Authorization", auth(102))
                        .contentType(MediaType.APPLICATION_JSON).content(UPDATED_BODY))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/farms/" + farmId).header("Authorization", auth(102)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/farms").header("Authorization", auth(102)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // L'exploitation de 101 est restee intacte
        mockMvc.perform(get("/api/farms/" + farmId).header("Authorization", auth(101)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ferme Nord"));
    }

    @Test
    void ownerCanFullyManageHisFarm() throws Exception {
        long farmId = createFarmAs(201);

        mockMvc.perform(get("/api/farms").header("Authorization", auth(201)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(put("/api/farms/" + farmId).header("Authorization", auth(201))
                        .contentType(MediaType.APPLICATION_JSON).content(UPDATED_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ferme Modifiee"))
                .andExpect(jsonPath("$.location").value("Agadir"))
                .andExpect(jsonPath("$.ownerId").value(201));

        mockMvc.perform(delete("/api/farms/" + farmId).header("Authorization", auth(201)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/farms/" + farmId).header("Authorization", auth(201)))
                .andExpect(status().isNotFound());
    }

    @Test
    void ownerIdInRequestBodyIsIgnored() throws Exception {
        // Un client malveillant essaie de creer une exploitation au nom de l'utilisateur 999
        mockMvc.perform(post("/api/farms")
                        .header("Authorization", auth(301))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Ferme\",\"location\":\"Fes\",\"areaHectares\":5,\"ownerId\":999}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ownerId").value(301));
    }

    @Test
    void adminCannotManageFarms() throws Exception {
        mockMvc.perform(get("/api/farms").header("Authorization",
                        "Bearer " + TestTokens.token(1, "ADMIN")))
                .andExpect(status().isForbidden());
    }
}
