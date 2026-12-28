package com.rentsafe.maintenance;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rentsafe.auth.repository.InMemoryUserRepository;
import com.rentsafe.auth.security.TokenRevocationService;
import com.rentsafe.maintenance.repository.InMemoryMaintenanceRepository;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class MaintenanceIntegrationTest {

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
    private InMemoryMaintenanceRepository maintenanceRepository;

    @Autowired
    private TokenRevocationService tokenRevocationService;

    @BeforeEach
    void cleanState() {
        userRepository.clear();
        propertyRepository.clear();
        rentalRepository.clear();
        agreementRepository.clear();
        maintenanceRepository.clear();
        tokenRevocationService.clear();
    }

    private AuthSession register(String name, String email, String role, String phone) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "%s",
                                  "email": "%s",
                                  "password": "Password123!",
                                  "role": "%s",
                                  "phoneCountryCode": "IN",
                                  "phoneCallingCode": "+91",
                                  "phone": "%s"
                                }
                                """.formatted(name, email, role, phone)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return new AuthSession(
                json.path("data").path("token").asText(),
                json.path("data").path("user").path("id").asText()
        );
    }

    @Test
    void shouldRejectUnauthenticatedAccess() throws Exception {
        mockMvc.perform(get("/api/v1/maintenance")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/tenants")).andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRunEndToEndMaintenanceAndScopedTenantDirectoryFlow() throws Exception {
        AuthSession owner = register("Owner One", "owner@rentsafe.test", "owner", "9000000001");
        AuthSession assignedManager = register("Manager Assigned", "mgr1@rentsafe.test", "manager", "9000000002");
        AuthSession unassignedManager = register("Manager Other", "mgr2@rentsafe.test", "manager", "9000000003");
        AuthSession tenant = register("Tenant One", "tenant@rentsafe.test", "tenant", "9876543210");

        // Owner creates property assigned to assignedManager
        MvcResult propResult = mockMvc.perform(post("/api/v1/properties")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Skyline Towers",
                                  "type": "Apartment",
                                  "address": "101 High St",
                                  "city": "Chennai",
                                  "state": "TN",
                                  "postalCode": "600001",
                                  "bedrooms": 2,
                                  "bathrooms": 2,
                                  "monthlyRentDefault": 22000,
                                  "securityDeposit": 44000,
                                  "managerId": "%s"
                                }
                                """.formatted(assignedManager.userId())))
                .andExpect(status().isCreated())
                .andReturn();
        String propertyId = objectMapper.readTree(propResult.getResponse().getContentAsString())
                .path("data").path("id").asText();

        // Owner creates active rental for tenant
        mockMvc.perform(post("/api/v1/rentals")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "propertyId": "%s",
                                  "unitNumber": "502",
                                  "tenantId": "%s",
                                  "startDate": "%s",
                                  "endDate": "%s",
                                  "monthlyRent": 22000,
                                  "securityDeposit": 44000
                                }
                                """.formatted(propertyId, tenant.userId(), LocalDate.now(), LocalDate.now().plusMonths(12))))
                .andExpect(status().isCreated());

        // Tenant disables sharePhoneWithCounterparty
        mockMvc.perform(patch("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tenant.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "privacySettings": {
                                    "sharePhoneWithCounterparty": false,
                                    "stripExifWarningAcknowledged": true,
                                    "activityVisibility": "team"
                                  }
                                }
                                """))
                .andExpect(status().isOk());

        // Tenant submits maintenance request
        MvcResult createMaint = mockMvc.perform(post("/api/v1/maintenance")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tenant.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "propertyId": "%s",
                                  "roomName": "Kitchen",
                                  "title": "Water Leakage",
                                  "description": "Under-sink valve leaking steadily.",
                                  "priority": "High",
                                  "imageUrl": "https://example.local/water-leak.jpg"
                                }
                                """.formatted(propertyId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("Pending"))
                .andExpect(jsonPath("$.data.requestedById").value(tenant.userId()))
                .andReturn();
        String maintId = objectMapper.readTree(createMaint.getResponse().getContentAsString())
                .path("data").path("id").asText();

        // Unassigned manager is blocked from both maintenance and tenant directory
        mockMvc.perform(get("/api/v1/maintenance/" + maintId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + unassignedManager.token()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/tenants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + unassignedManager.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(0));

        // Assigned manager updates status and adds comment
        mockMvc.perform(patch("/api/v1/maintenance/" + maintId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + assignedManager.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "In Progress",
                                  "assignedManagerId": "%s"
                                }
                                """.formatted(assignedManager.userId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("In Progress"));

        mockMvc.perform(post("/api/v1/maintenance/" + maintId + "/comments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + assignedManager.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\": \"Plumber scheduled for tomorrow morning.\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.comments[0].authorId").value(assignedManager.userId()));

        // Owner queries scoped tenant directory -> phone masked due to privacy setting
        mockMvc.perform(get("/api/v1/tenants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(tenant.userId()))
                .andExpect(jsonPath("$.data.items[0].phoneShared").value(false))
                .andExpect(jsonPath("$.data.items[0].phone").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].activeRentalCount").value(1));
    }

    private record AuthSession(String token, String userId) {
    }
}
