package com.rentsafe.report;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rentsafe.audit.repository.InMemoryAuditLogRepository;
import com.rentsafe.auth.repository.InMemoryUserRepository;
import com.rentsafe.auth.security.TokenRevocationService;
import com.rentsafe.deposit.repository.InMemoryDepositClaimRepository;
import com.rentsafe.deposit.repository.InMemoryDepositSettlementRepository;
import com.rentsafe.evidence.repository.InMemoryEvidenceRepository;
import com.rentsafe.inspection.repository.InMemoryInspectionRepository;
import com.rentsafe.maintenance.repository.InMemoryMaintenanceRepository;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ReportIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private InMemoryUserRepository userRepository;
    @Autowired private InMemoryPropertyRepository propertyRepository;
    @Autowired private InMemoryRentalRepository rentalRepository;
    @Autowired private InMemoryRentalAgreementRepository agreementRepository;
    @Autowired private InMemoryMaintenanceRepository maintenanceRepository;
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
        maintenanceRepository.clear();
        inspectionRepository.clear();
        evidenceRepository.clear();
        claimRepository.clear();
        settlementRepository.clear();
        notificationRepository.clear();
        auditLogRepository.clearForTests();
        tokenRevocationService.clear();
    }

    @Test
    void shouldRequireAuthenticationAndExportCsvWithSafeHeaders() throws Exception {
        mockMvc.perform(get("/api/v1/reports/dashboard")).andExpect(status().isUnauthorized());

        MvcResult reg = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Owner Report",
                                  "email": "report-owner@rentsafe.test",
                                  "password": "Password123!",
                                  "role": "owner"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(reg.getResponse().getContentAsString());
        String token = json.path("data").path("token").asText();

        mockMvc.perform(get("/api/v1/reports/dashboard")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalProperties").value(0));

        mockMvc.perform(get("/api/v1/reports/export/csv?kind=deposit")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"rentsafe-deposit-report.csv\""));

        mockMvc.perform(get("/api/v1/reports/export/csv?kind=unsupported")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }
}
