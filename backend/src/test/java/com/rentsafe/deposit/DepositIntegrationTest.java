package com.rentsafe.deposit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rentsafe.audit.repository.InMemoryAuditLogRepository;
import com.rentsafe.auth.repository.InMemoryUserRepository;
import com.rentsafe.auth.security.TokenRevocationService;
import com.rentsafe.deposit.repository.InMemoryDepositClaimRepository;
import com.rentsafe.deposit.repository.InMemoryDepositSettlementRepository;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class DepositIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private InMemoryUserRepository userRepository;
    @Autowired private InMemoryPropertyRepository propertyRepository;
    @Autowired private InMemoryRentalRepository rentalRepository;
    @Autowired private InMemoryRentalAgreementRepository agreementRepository;
    @Autowired private InMemoryInspectionRepository inspectionRepository;
    @Autowired private InMemoryEvidenceRepository evidenceRepository;
    @Autowired private InMemoryDepositClaimRepository claimRepository;
    @Autowired private InMemoryDepositSettlementRepository settlementRepository;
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
        claimRepository.clear();
        settlementRepository.clear();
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
    void shouldRequireAuthenticationForDepositAndSettlementEndpoints() throws Exception {
        mockMvc.perform(get("/api/v1/deposits/claims")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/settlements")).andExpect(status().isUnauthorized());
    }

    @Test
    void shouldExecuteJwtClaimAndSettlementLifecycleEndToEnd() throws Exception {
        AuthSession owner = register("Owner One", "owner@rentsafe.test", "owner");
        AuthSession tenant = register("Tenant One", "tenant@rentsafe.test", "tenant");

        MvcResult propRes = mockMvc.perform(post("/api/v1/properties")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Maple Court",
                                  "type": "Apartment",
                                  "address": "123 Maple St",
                                  "city": "Austin",
                                  "state": "TX",
                                  "postalCode": "78701",
                                  "bedrooms": 2,
                                  "bathrooms": 2,
                                  "monthlyRentDefault": 1500,
                                  "securityDeposit": 2000
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String propertyId = objectMapper.readTree(propRes.getResponse().getContentAsString())
                .path("data").path("id").asText();

        MvcResult rentalRes = mockMvc.perform(post("/api/v1/rentals")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "propertyId": "%s",
                                  "unitNumber": "101",
                                  "tenantId": "%s",
                                  "startDate": "%s",
                                  "endDate": "%s",
                                  "monthlyRent": 1500,
                                  "securityDeposit": 2000
                                }
                                """.formatted(propertyId, tenant.id(),
                                LocalDate.now().minusMonths(6), LocalDate.now().plusMonths(6))))
                .andExpect(status().isCreated())
                .andReturn();
        String rentalId = objectMapper.readTree(rentalRes.getResponse().getContentAsString())
                .path("data").path("id").asText();

        // Owner creates deposit claim.
        MvcResult claimRes = mockMvc.perform(post("/api/v1/deposits/claims")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "rentalId": "%s",
                                  "roomCategory": "Kitchen",
                                  "title": "Broken cabinet",
                                  "description": "Hinge detached",
                                  "amount": 250.00
                                }
                                """.formatted(rentalId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("Proposed"))
                .andReturn();
        String claimId = objectMapper.readTree(claimRes.getResponse().getContentAsString())
                .path("data").path("id").asText();

        // Tenant disputes claim.
        mockMvc.perform(post("/api/v1/deposits/claims/" + claimId + "/tenant-response")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tenant.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "decision": "Disputed",
                                  "note": "Was loose before move-in"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("Disputed"));

        // Summary reflects disputed amount and refundable balance.
        mockMvc.perform(get("/api/v1/deposits/rentals/" + rentalId + "/summary")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tenant.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.securityDeposit").value(2000.0))
                .andExpect(jsonPath("$.data.activeClaimed").value(250.0))
                .andExpect(jsonPath("$.data.refundableBalance").value(1750.0));

        // Owner creates settlement, adds deduction, submits, tenant accepts, owner finalizes.
        MvcResult settlementRes = mockMvc.perform(post("/api/v1/settlements")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "rentalId": "%s",
                                  "moveOutDate": "%s",
                                  "notes": "End of lease"
                                }
                                """.formatted(rentalId, LocalDate.now())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("Draft"))
                .andExpect(jsonPath("$.data.isDemoRecord").value(true))
                .andReturn();
        String settlementId = objectMapper.readTree(settlementRes.getResponse().getContentAsString())
                .path("data").path("id").asText();

        MvcResult dedRes = mockMvc.perform(post("/api/v1/settlements/" + settlementId + "/deductions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Cleaning fee",
                                  "category": "Cleaning",
                                  "description": "Oven deep clean",
                                  "amount": 150.00
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String dedId = objectMapper.readTree(dedRes.getResponse().getContentAsString())
                .path("data").path("deductions").get(0).path("id").asText();

        mockMvc.perform(post("/api/v1/settlements/" + settlementId + "/submit")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("Pending Tenant Review"));

        mockMvc.perform(post("/api/v1/settlements/" + settlementId + "/deductions/" + dedId + "/tenant-response")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tenant.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "decision": "Accepted",
                                  "reason": "Fair charge"
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/settlements/" + settlementId + "/finalize")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("Finalized"))
                .andExpect(jsonPath("$.data.totals.refundableAmount").value(1850.0));
    }

    private record AuthSession(String token, String id) {
    }
}
