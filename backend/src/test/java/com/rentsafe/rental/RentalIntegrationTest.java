package com.rentsafe.rental;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rentsafe.auth.repository.InMemoryUserRepository;
import com.rentsafe.auth.security.TokenRevocationService;
import com.rentsafe.property.repository.InMemoryPropertyRepository;
import com.rentsafe.rental.repository.InMemoryRentalAgreementRepository;
import com.rentsafe.rental.repository.InMemoryRentalRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class RentalIntegrationTest {

    private static final String VALID_PNG_SIG = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private InMemoryUserRepository userRepository;

    @Autowired
    private InMemoryPropertyRepository propertyRepository;

    @Autowired
    private InMemoryRentalRepository rentalRepository;

    @Autowired
    private InMemoryRentalAgreementRepository agreementRepository;

    @Autowired
    private TokenRevocationService tokenRevocationService;

    @BeforeEach
    void cleanState() {
        userRepository.clear();
        propertyRepository.clear();
        rentalRepository.clear();
        agreementRepository.clear();
        tokenRevocationService.clear();
    }

    private AuthSession register(String name, String email, String role) throws Exception {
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
        return new AuthSession(
                json.path("data").path("token").asText(),
                json.path("data").path("user").path("id").asText()
        );
    }

    @Test
    void shouldRejectUnauthenticatedRentalAndAgreementEndpoints() throws Exception {
        mockMvc.perform(get("/api/v1/rentals")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/agreements")).andExpect(status().isUnauthorized());
    }

    @Test
    void shouldExecuteFullRentalAndAgreementWorkflowWithStrictSecurity() throws Exception {
        AuthSession owner = register("Owner One", "owner@rentsafe.test", "owner");
        AuthSession assignedManager = register("Manager Assigned", "mgr1@rentsafe.test", "manager");
        AuthSession unassignedManager = register("Manager Other", "mgr2@rentsafe.test", "manager");
        AuthSession tenant = register("Tenant One", "tenant@rentsafe.test", "tenant");

        // Owner creates property assigned to assignedManager
        MvcResult propResult = mockMvc.perform(post("/api/v1/properties")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Riverside Residency",
                                  "type": "Apartment",
                                  "address": "88 River Rd",
                                  "city": "Chennai",
                                  "state": "TN",
                                  "postalCode": "600001",
                                  "bedrooms": 2,
                                  "bathrooms": 2,
                                  "monthlyRentDefault": 25000,
                                  "securityDeposit": 50000,
                                  "totalUnits": 4,
                                  "availableUnits": 4,
                                  "managerId": "%s"
                                }
                                """.formatted(assignedManager.userId())))
                .andExpect(status().isCreated())
                .andReturn();
        String propertyId = objectMapper.readTree(propResult.getResponse().getContentAsString())
                .path("data").path("id").asText();

        String start = LocalDate.now().toString();
        String end = LocalDate.now().plusMonths(12).toString();

        // Create rental
        MvcResult rentalResult = mockMvc.perform(post("/api/v1/rentals")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + assignedManager.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "propertyId": "%s",
                                  "unitNumber": "204",
                                  "tenantId": "%s",
                                  "startDate": "%s",
                                  "endDate": "%s",
                                  "monthlyRent": 25000,
                                  "securityDeposit": 50000
                                }
                                """.formatted(propertyId, tenant.userId(), start, end)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.ownerId").value(owner.userId()))
                .andExpect(jsonPath("$.data.managerId").value(assignedManager.userId()))
                .andExpect(jsonPath("$.data.status").value("Active"))
                .andReturn();
        String rentalId = objectMapper.readTree(rentalResult.getResponse().getContentAsString())
                .path("data").path("id").asText();

        // Unassigned manager is blocked
        mockMvc.perform(get("/api/v1/rentals/" + rentalId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + unassignedManager.token()))
                .andExpect(status().isForbidden());

        // Deposit summary scoped to tenant
        mockMvc.perform(get("/api/v1/rentals/deposits/total")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tenant.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalActiveDeposits").value(50000))
                .andExpect(jsonPath("$.data.activeRentalCount").value(1));

        // Create & submit agreement draft
        MvcResult agrResult = mockMvc.perform(post("/api/v1/agreements")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Riverside 204 Lease",
                                  "propertyId": "%s",
                                  "unitNumber": "204",
                                  "tenantId": "%s",
                                  "monthlyRent": 25000,
                                  "securityDeposit": 50000,
                                  "startDate": "%s",
                                  "endDate": "%s",
                                  "paymentDueDay": 5,
                                  "clauses": [
                                    { "title": "Deposit", "content": "Refundable upon move-out inspection." }
                                  ]
                                }
                                """.formatted(propertyId, tenant.userId(), start, end)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("Draft"))
                .andReturn();
        String agreementId = objectMapper.readTree(agrResult.getResponse().getContentAsString())
                .path("data").path("id").asText();

        mockMvc.perform(post("/api/v1/agreements/" + agreementId + "/submit")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("Pending Signature"));

        // Manager cannot sign
        mockMvc.perform(post("/api/v1/agreements/" + agreementId + "/sign")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + assignedManager.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"signatureDataUrl\": \"" + VALID_PNG_SIG + "\"}"))
                .andExpect(status().isForbidden());

        // Tenant signs -> Pending Signature
        mockMvc.perform(post("/api/v1/agreements/" + agreementId + "/sign")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tenant.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"signatureDataUrl\": \"" + VALID_PNG_SIG + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("Pending Signature"))
                .andExpect(jsonPath("$.data.tenantSignature.isDemoRecord").value(true));

        // Owner signs -> Signed
        mockMvc.perform(post("/api/v1/agreements/" + agreementId + "/sign")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"signatureDataUrl\": \"" + VALID_PNG_SIG + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("Signed"))
                .andExpect(jsonPath("$.data.ownerSignature.isDemoRecord").value(true));

        // End rental
        mockMvc.perform(post("/api/v1/rentals/" + rentalId + "/end")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("Ended"));
    }

    private record AuthSession(String token, String userId) {
    }
}
