package com.rentsafe.inspection;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rentsafe.audit.repository.InMemoryAuditLogRepository;
import com.rentsafe.auth.repository.InMemoryUserRepository;
import com.rentsafe.auth.security.TokenRevocationService;
import com.rentsafe.inspection.repository.InMemoryInspectionRepository;
import com.rentsafe.notification.repository.InMemoryNotificationRepository;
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
class InspectionIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private InMemoryUserRepository userRepository;
    @Autowired private InMemoryPropertyRepository propertyRepository;
    @Autowired private InMemoryRentalRepository rentalRepository;
    @Autowired private InMemoryRentalAgreementRepository agreementRepository;
    @Autowired private InMemoryInspectionRepository inspectionRepository;
    @Autowired private InMemoryNotificationRepository notificationRepository;
    @Autowired private InMemoryAuditLogRepository auditLogRepository;
    @Autowired private TokenRevocationService tokenRevocationService;

    @BeforeEach
    void cleanState() {
        userRepository.clear();
        propertyRepository.clear();
        rentalRepository.clear();
        agreementRepository.clear();
        inspectionRepository.clear();
        notificationRepository.clear();
        auditLogRepository.clearForTests();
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
    void shouldRejectUnauthenticatedInspectionAccess() throws Exception {
        mockMvc.perform(get("/api/v1/inspections")).andExpect(status().isUnauthorized());
    }

    @Test
    void shouldExecuteFullInspectionAndAcknowledgementWorkflow() throws Exception {
        AuthSession owner = register("Owner One", "owner@rentsafe.test", "owner");
        AuthSession assignedManager = register("Manager One", "mgr1@rentsafe.test", "manager");
        AuthSession unassignedManager = register("Manager Two", "mgr2@rentsafe.test", "manager");
        AuthSession tenant = register("Tenant One", "tenant@rentsafe.test", "tenant");

        MvcResult propResult = mockMvc.perform(post("/api/v1/properties")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Maple Court",
                                  "type": "Apartment",
                                  "address": "7 Maple St",
                                  "city": "Chennai",
                                  "state": "TN",
                                  "postalCode": "600001",
                                  "bedrooms": 2,
                                  "bathrooms": 2,
                                  "monthlyRentDefault": 20000,
                                  "securityDeposit": 40000,
                                  "managerId": "%s"
                                }
                                """.formatted(assignedManager.userId())))
                .andExpect(status().isCreated())
                .andReturn();
        String propertyId = objectMapper.readTree(propResult.getResponse().getContentAsString())
                .path("data").path("id").asText();

        MvcResult rentalResult = mockMvc.perform(post("/api/v1/rentals")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "propertyId": "%s",
                                  "unitNumber": "101",
                                  "tenantId": "%s",
                                  "startDate": "%s",
                                  "endDate": "%s",
                                  "monthlyRent": 20000,
                                  "securityDeposit": 40000
                                }
                                """.formatted(propertyId, tenant.userId(), LocalDate.now(), LocalDate.now().plusMonths(12))))
                .andExpect(status().isCreated())
                .andReturn();
        String rentalId = objectMapper.readTree(rentalResult.getResponse().getContentAsString())
                .path("data").path("id").asText();

        // Assigned manager creates & submits inspection
        MvcResult inspResult = mockMvc.perform(post("/api/v1/inspections")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + assignedManager.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Move-In Inspection 101",
                                  "type": "Move-In",
                                  "propertyId": "%s",
                                  "rentalId": "%s",
                                  "scheduledDate": "%s",
                                  "status": "Submitted",
                                  "rooms": [
                                    {
                                      "id": "r1",
                                      "category": "Living Room",
                                      "name": "Living Room",
                                      "condition": "Good",
                                      "items": [
                                        { "id": "i1", "label": "Flooring", "condition": "Good", "completed": true }
                                      ]
                                    }
                                  ]
                                }
                                """.formatted(propertyId, rentalId, LocalDate.now())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("Submitted"))
                .andExpect(jsonPath("$.data.submittedDate").isNotEmpty())
                .andReturn();
        String inspectionId = objectMapper.readTree(inspResult.getResponse().getContentAsString())
                .path("data").path("id").asText();

        // Unassigned manager blocked (403)
        mockMvc.perform(get("/api/v1/inspections/" + inspectionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + unassignedManager.token()))
                .andExpect(status().isForbidden());

        // Assigned manager blocked from acknowledging (403)
        mockMvc.perform(post("/api/v1/inspections/" + inspectionId + "/acknowledgements")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + assignedManager.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\": \"Accepted\", \"comment\": \"ok\"}"))
                .andExpect(status().isForbidden());

        // Tenant accepts -> still Submitted
        mockMvc.perform(post("/api/v1/inspections/" + inspectionId + "/acknowledgements")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tenant.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\": \"Accepted\", \"comment\": \"Agreed\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("Submitted"))
                .andExpect(jsonPath("$.data.tenantAck.isDemoRecord").value(true));

        // Owner accepts -> Acknowledged
        mockMvc.perform(post("/api/v1/inspections/" + inspectionId + "/acknowledgements")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\": \"Accepted\", \"comment\": \"Confirmed\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("Acknowledged"))
                .andExpect(jsonPath("$.data.ownerAck.isDemoRecord").value(true));

        // Locked against edits
        mockMvc.perform(patch("/api/v1/inspections/" + inspectionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"Edited After Lock\"}"))
                .andExpect(status().isConflict());

        // Summary endpoint
        mockMvc.perform(get("/api/v1/inspections/summary")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tenant.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.confirmed").value(1));
    }

    private record AuthSession(String token, String userId) {
    }
}
