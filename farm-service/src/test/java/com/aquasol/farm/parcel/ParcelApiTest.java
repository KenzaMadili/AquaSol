package com.aquasol.farm.parcel;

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

/** Tests de bout en bout (securite + API + JPA/H2) des parcelles et des cultures associees. */
@SpringBootTest(properties = {
        "jwt.secret=" + TestTokens.SECRET,
        "spring.datasource.url=jdbc:h2:mem:parceltest;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
class ParcelApiTest {

    private static final String FARM = "{\"name\":\"Ferme\",\"location\":\"Marrakech\",\"areaHectares\":10}";
    private static final String PARCEL = "{\"name\":\"P1\",\"location\":\"Nord\",\"areaHectares\":4}";
    private static final String CROP = "{\"cropName\":\"Tomate\",\"plantingDate\":\"2026-03-01\","
            + "\"expectedHarvestDate\":\"2026-07-01\"}";

    @Autowired
    private MockMvc mockMvc;

    private static String auth(long userId) {
        return "Bearer " + TestTokens.token(userId, "AGRICULTEUR");
    }

    private long id(String json) {
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    private long createFarm(long userId) throws Exception {
        return id(mockMvc.perform(post("/api/farms").header("Authorization", auth(userId))
                        .contentType(MediaType.APPLICATION_JSON).content(FARM))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
    }

    private long createParcel(long userId, long farmId, String body) throws Exception {
        return id(mockMvc.perform(post("/api/farms/" + farmId + "/parcels").header("Authorization", auth(userId))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
    }

    @Test
    void parcelCrudWorks() throws Exception {
        long farm = createFarm(1);
        long parcel = createParcel(1, farm, PARCEL);
        String url = "/api/farms/" + farm + "/parcels/" + parcel;

        mockMvc.perform(get("/api/farms/" + farm + "/parcels").header("Authorization", auth(1)))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
        mockMvc.perform(get(url).header("Authorization", auth(1)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.farmId").value(farm));
        mockMvc.perform(put(url).header("Authorization", auth(1)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"P1bis\",\"location\":\"Sud\",\"areaHectares\":5}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("P1bis"));
        mockMvc.perform(delete(url).header("Authorization", auth(1))).andExpect(status().isNoContent());
        mockMvc.perform(get(url).header("Authorization", auth(1))).andExpect(status().isNotFound());
    }

    @Test
    void parcelValidationReturns400() throws Exception {
        long farm = createFarm(2);
        mockMvc.perform(post("/api/farms/" + farm + "/parcels").header("Authorization", auth(2))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"location\":\"x\",\"areaHectares\":-1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.name").exists())
                .andExpect(jsonPath("$.details.areaHectares").exists());
    }

    @Test
    void totalParcelAreaCannotExceedFarmArea() throws Exception {
        long farm = createFarm(3);
        createParcel(3, farm, PARCEL);
        mockMvc.perform(post("/api/farms/" + farm + "/parcels").header("Authorization", auth(3))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"P2\",\"location\":\"Est\",\"areaHectares\":6.01}"))
                .andExpect(status().isConflict());
    }

    @Test
    void anotherUserCannotTouchParcelsOrCrops() throws Exception {
        long farm = createFarm(4);
        long parcel = createParcel(4, farm, PARCEL);
        String url = "/api/farms/" + farm + "/parcels/" + parcel;

        mockMvc.perform(post("/api/farms/" + farm + "/parcels").header("Authorization", auth(5))
                        .contentType(MediaType.APPLICATION_JSON).content(PARCEL))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(url).header("Authorization", auth(5))).andExpect(status().isNotFound());
        mockMvc.perform(delete(url).header("Authorization", auth(5))).andExpect(status().isNotFound());
        mockMvc.perform(post(url + "/crops").header("Authorization", auth(5))
                        .contentType(MediaType.APPLICATION_JSON).content(CROP))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(url + "/crops").header("Authorization", auth(5))).andExpect(status().isNotFound());
    }

    @Test
    void parcelOfAnotherFarmIsNotReachableThroughThisFarm() throws Exception {
        long farmA = createFarm(6);
        long farmB = createFarm(6);
        long parcel = createParcel(6, farmA, PARCEL);

        mockMvc.perform(get("/api/farms/" + farmB + "/parcels/" + parcel).header("Authorization", auth(6)))
                .andExpect(status().isNotFound());
    }

    @Test
    void unauthenticatedAndAdminAreRejected() throws Exception {
        mockMvc.perform(get("/api/farms/1/parcels")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/farms/1/parcels")
                        .header("Authorization", "Bearer " + TestTokens.token(1, "ADMIN")))
                .andExpect(status().isForbidden());
    }

    @Test
    void cropLifecycleOneActiveCropPerParcel() throws Exception {
        long farm = createFarm(7);
        long parcel = createParcel(7, farm, PARCEL);
        String url = "/api/farms/" + farm + "/parcels/" + parcel + "/crops";

        long crop = id(mockMvc.perform(post(url).header("Authorization", auth(7))
                        .contentType(MediaType.APPLICATION_JSON).content(CROP))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn().getResponse().getContentAsString());

        // une seule culture active par parcelle
        mockMvc.perform(post(url).header("Authorization", auth(7))
                        .contentType(MediaType.APPLICATION_JSON).content(CROP))
                .andExpect(status().isConflict());

        // recolte -> on peut en associer une nouvelle
        mockMvc.perform(put(url + "/" + crop).header("Authorization", auth(7))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cropName\":\"Tomate\",\"plantingDate\":\"2026-03-01\",\"status\":\"HARVESTED\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("HARVESTED"));
        mockMvc.perform(post(url).header("Authorization", auth(7))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cropName\":\"Ble\",\"plantingDate\":\"2026-10-01\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get(url).header("Authorization", auth(7)))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2)));
        mockMvc.perform(delete(url + "/" + crop).header("Authorization", auth(7)))
                .andExpect(status().isNoContent());
    }

    @Test
    void cropValidation() throws Exception {
        long farm = createFarm(8);
        long parcel = createParcel(8, farm, PARCEL);
        String url = "/api/farms/" + farm + "/parcels/" + parcel + "/crops";

        mockMvc.perform(post(url).header("Authorization", auth(8)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cropName\":\"\",\"plantingDate\":\"2026-03-01\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(url).header("Authorization", auth(8)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cropName\":\"Ble\",\"plantingDate\":\"2026-03-01\","
                                + "\"expectedHarvestDate\":\"2026-02-01\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/farms/" + farm + "/parcels/99999/crops").header("Authorization", auth(8)))
                .andExpect(status().isNotFound());
    }

    @Test
    void deletingFarmDeletesItsParcelsAndCrops() throws Exception {
        long farm = createFarm(9);
        long parcel = createParcel(9, farm, PARCEL);
        mockMvc.perform(post("/api/farms/" + farm + "/parcels/" + parcel + "/crops")
                        .header("Authorization", auth(9)).contentType(MediaType.APPLICATION_JSON).content(CROP))
                .andExpect(status().isCreated());

        mockMvc.perform(delete("/api/farms/" + farm).header("Authorization", auth(9)))
                .andExpect(status().isNoContent());
    }
}
