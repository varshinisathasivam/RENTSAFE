package com.rentsafe.evidence;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rentsafe.audit.repository.InMemoryAuditLogRepository;
import com.rentsafe.auth.repository.InMemoryUserRepository;
import com.rentsafe.auth.security.TokenRevocationService;
import com.rentsafe.evidence.repository.InMemoryEvidenceRepository;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class EvidenceIntegrationTest {

    private static final byte[] PNG_BYTES = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x01, 0x02};

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private InMemoryUserRepository userRepository;
    @Autowired private InMemoryPropertyRepository propertyRepository;
    @Autowired private InMemoryRentalRepository rentalRepository;
    @Autowired private InMemoryRentalAgreementRepository agreementRepository;
    @Autowired private InMemoryInspectionRepository inspectionRepository;
    @Autowired private InMemoryEvidenceRepository evidenceRepository;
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
        evidenceRepository.clear();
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
    void shouldRejectUnauthenticatedEvidenceAccess() throws Exception {
        mockMvc.perform(get("/api/v1/evidence")).andExpect(status().isUnauthorized());
    }

    @Test
    void shouldUploadDownloadWithSafeHeadersAndAuthorizeRemoval() throws Exception {
        AuthSession owner = register("Owner One", "owner@rentsafe.test", "owner");
        AuthSession manager = register("Manager One", "mgr@rentsafe.test", "manager");
        AuthSession tenant = register("Tenant One", "tenant@rentsafe.test", "tenant");

        MvcResult propResult = mockMvc.perform(post("/api/v1/properties")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Cedar Park",
                                  "type": "Apartment",
                                  "address": "5 Cedar Ln",
                                  "city": "Chennai",
                                  "state": "TN",
                                  "postalCode": "600001",
                                  "bedrooms": 2,
                                  "bathrooms": 2,
                                  "monthlyRentDefault": 20000,
                                  "securityDeposit": 40000,
                                  "managerId": "%s"
                                }
                                """.formatted(manager.userId())))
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

        MvcResult inspResult = mockMvc.perform(post("/api/v1/inspections")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Move-In 101",
                                  "type": "Move-In",
                                  "propertyId": "%s",
                                  "rentalId": "%s",
                                  "scheduledDate": "%s",
                                  "rooms": [
                                    {
                                      "id": "r1",
                                      "category": "Kitchen",
                                      "name": "Kitchen",
                                      "condition": "Good",
                                      "items": []
                                    }
                                  ]
                                }
                                """.formatted(propertyId, rentalId, LocalDate.now())))
                .andExpect(status().isCreated())
                .andReturn();
        String inspectionId = objectMapper.readTree(inspResult.getResponse().getContentAsString())
                .path("data").path("id").asText();

        MockMultipartFile file = new MockMultipartFile("file", "kitchen.png", "image/png", PNG_BYTES);
        MvcResult uploadResult = mockMvc.perform(multipart("/api/v1/evidence")
                        .file(file)
                        .param("inspectionId", inspectionId)
                        .param("roomId", "r1")
                        .param("description", "Kitchen countertop")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tenant.token()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.isOriginalPreserved").value(true))
                .andExpect(jsonPath("$.data.originalSha256").isNotEmpty())
                .andReturn();
        String evidenceId = objectMapper.readTree(uploadResult.getResponse().getContentAsString())
                .path("data").path("id").asText();

        // Download original & verify nosniff + exact bytes
        mockMvc.perform(get("/api/v1/evidence/" + evidenceId + "/original")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(PNG_BYTES));

        // Tenant cannot remove evidence
        mockMvc.perform(delete("/api/v1/evidence/" + evidenceId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tenant.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\": \"mistake\"}"))
                .andExpect(status().isForbidden());

        // Assigned manager removes evidence with reason
        mockMvc.perform(delete("/api/v1/evidence/" + evidenceId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + manager.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\": \"Blurry duplicate\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(true));
    }

    private record AuthSession(String token, String userId) {
    }
}
