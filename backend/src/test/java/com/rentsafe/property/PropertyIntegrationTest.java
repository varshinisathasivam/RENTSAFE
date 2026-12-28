package com.rentsafe.property;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rentsafe.auth.repository.InMemoryUserRepository;
import com.rentsafe.auth.security.TokenRevocationService;
import com.rentsafe.property.repository.InMemoryPropertyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class PropertyIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private InMemoryUserRepository userRepository;

    @Autowired
    private InMemoryPropertyRepository propertyRepository;

    @Autowired
    private TokenRevocationService tokenRevocationService;

    @BeforeEach
    void cleanState() {
        userRepository.clear();
        propertyRepository.clear();
        tokenRevocationService.clear();
    }

    private String registerAndGetToken(String name, String email, String role) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "%s",
                                  "email": "%s",
                                  "password": "Password123!",
                                  "role": "%s"
                                }
                                """.formatted(name, email, role)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.path("data").path("token").asText();
    }

    @Test
    void shouldRejectUnauthenticatedPropertyAccess() throws Exception {
        mockMvc.perform(get("/api/v1/properties"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void shouldExecuteFullPropertyLifecycleWithJwtRbacAndFiltering() throws Exception {
        String ownerToken = registerAndGetToken("Owner One", "owner1@rentsafe.test", "owner");
        String otherOwnerToken = registerAndGetToken("Owner Two", "owner2@rentsafe.test", "owner");
        String tenantToken = registerAndGetToken("Tenant One", "tenant1@rentsafe.test", "tenant");

        // Owner creates property (even if client attempts to inject ownerId, JWT wins)
        MvcResult createResult = mockMvc.perform(post("/api/v1/properties")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Greenpark Heights",
                                  "description": "Corner unit with city view",
                                  "type": "Apartment",
                                  "address": "42 Park Avenue",
                                  "city": "Chennai",
                                  "state": "Tamil Nadu",
                                  "postalCode": "600001",
                                  "bedrooms": 3,
                                  "bathrooms": 2,
                                  "area": 1450,
                                  "areaUnit": "sqft",
                                  "monthlyRentDefault": 28000,
                                  "securityDeposit": 84000,
                                  "totalUnits": 5,
                                  "availableUnits": 2,
                                  "status": "Available",
                                  "amenities": ["Lift", "Power Backup"],
                                  "furnishingStatus": "Semi-Furnished",
                                  "parkingAvailable": true,
                                  "ownerId": "spoofed-owner-id"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("Greenpark Heights"))
                .andExpect(jsonPath("$.data.ownerId").value(org.hamcrest.Matchers.not("spoofed-owner-id")))
                .andReturn();

        String propertyId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .path("data").path("id").asText();

        // Tenant can search & view available property
        mockMvc.perform(get("/api/v1/properties")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tenantToken)
                        .param("search", "chennai")
                        .param("type", "Apartment")
                        .param("minRent", "20000")
                        .param("maxRent", "30000")
                        .param("page", "0")
                        .param("size", "10")
                        .param("sortBy", "monthlyRentDefault")
                        .param("sortDir", "asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(propertyId));

        // Tenant cannot create or modify
        mockMvc.perform(post("/api/v1/properties")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tenantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Unauthorized Apt",
                                  "type": "Studio",
                                  "address": "1 Road",
                                  "city": "Chennai",
                                  "state": "TN",
                                  "postalCode": "600002",
                                  "bedrooms": 1,
                                  "bathrooms": 1,
                                  "monthlyRentDefault": 10000
                                }
                                """))
                .andExpect(status().isForbidden());

        // Another owner cannot modify
        mockMvc.perform(patch("/api/v1/properties/" + propertyId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"monthlyRentDefault\": 1}"))
                .andExpect(status().isForbidden());

        // Owning owner updates rent and status
        mockMvc.perform(patch("/api/v1/properties/" + propertyId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"monthlyRentDefault\": 29500, \"status\": \"Occupied\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.monthlyRentDefault").value(29500))
                .andExpect(jsonPath("$.data.status").value("Occupied"));

        // Tenant can no longer view Occupied property
        mockMvc.perform(get("/api/v1/properties/" + propertyId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tenantToken))
                .andExpect(status().isForbidden());

        // Validation failure returns 400 with field errors
        mockMvc.perform(post("/api/v1/properties")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"\", \"monthlyRentDefault\": -5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data.name").isNotEmpty())
                .andExpect(jsonPath("$.data.monthlyRentDefault").isNotEmpty());

        // Owning owner deletes property
        mockMvc.perform(delete("/api/v1/properties/" + propertyId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(true));

        // Subsequent fetch returns 404
        mockMvc.perform(get("/api/v1/properties/" + propertyId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isNotFound());
    }
}
