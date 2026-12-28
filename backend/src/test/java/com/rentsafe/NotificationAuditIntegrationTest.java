package com.rentsafe;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rentsafe.audit.repository.InMemoryAuditLogRepository;
import com.rentsafe.auth.model.NotificationPreferences;
import com.rentsafe.auth.model.PrivacySettings;
import com.rentsafe.auth.model.User;
import com.rentsafe.auth.model.UserRole;
import com.rentsafe.auth.repository.InMemoryUserRepository;
import com.rentsafe.auth.security.JwtService;
import com.rentsafe.auth.security.TokenRevocationService;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class NotificationAuditIntegrationTest {

    private static final String VALID_PNG_SIG = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private InMemoryUserRepository userRepository;
    @Autowired private InMemoryPropertyRepository propertyRepository;
    @Autowired private InMemoryRentalRepository rentalRepository;
    @Autowired private InMemoryRentalAgreementRepository agreementRepository;
    @Autowired private InMemoryMaintenanceRepository maintenanceRepository;
    @Autowired private InMemoryNotificationRepository notificationRepository;
    @Autowired private InMemoryAuditLogRepository auditLogRepository;
    @Autowired private TokenRevocationService tokenRevocationService;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    @BeforeEach
    void cleanState() {
        userRepository.clear();
        propertyRepository.clear();
        rentalRepository.clear();
        agreementRepository.clear();
        maintenanceRepository.clear();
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

    private String createAdminToken() {
        User admin = new User(
                "usr-admin-1", "Admin User", "admin@rentsafe.test",
                passwordEncoder.encode("AdminPass123!"), UserRole.ADMIN,
                "IN", "+91", "9000000000", null, "", Instant.now(),
                NotificationPreferences.defaults(), PrivacySettings.defaults()
        );
        userRepository.save(admin);
        return jwtService.generateToken(admin).token();
    }

    @Test
    void shouldEmitNotificationsAndAuditLogsWithStrictRbacAndImmutability() throws Exception {
        AuthSession owner = register("Owner One", "owner@rentsafe.test", "owner");
        AuthSession manager = register("Manager One", "mgr1@rentsafe.test", "manager");
        AuthSession otherManager = register("Manager Two", "mgr2@rentsafe.test", "manager");
        AuthSession tenant = register("Tenant One", "tenant@rentsafe.test", "tenant");
        String adminToken = createAdminToken();

        // No client-accessible POST endpoint for notifications
        mockMvc.perform(post("/api/v1/notifications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isMethodNotAllowed());

        // Failed login produces zero extra audit logs
        int auditBeforeFail = auditLogRepository.findAll().size();
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"owner@rentsafe.test\",\"password\":\"WrongPassword!\"}"))
                .andExpect(status().isUnauthorized());
        assertThat(auditLogRepository.findAll()).hasSize(auditBeforeFail);

        // Owner creates property assigned to manager -> audit uses Owner's real name
        MvcResult propResult = mockMvc.perform(post("/api/v1/properties")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Sunset Plaza",
                                  "type": "Apartment",
                                  "address": "12 Sunset Blvd",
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

        mockMvc.perform(get("/api/v1/audit-logs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .param("entityType", "property"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].actorName").value("Owner One"));

        // Invalid audit entityType returns 400
        mockMvc.perform(get("/api/v1/audit-logs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .param("entityType", "not-a-type"))
                .andExpect(status().isBadRequest());

        // Non-admins including MANAGER blocked from audit logs (403)
        mockMvc.perform(get("/api/v1/audit-logs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/audit-logs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + manager.token()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/audit-logs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tenant.token()))
                .andExpect(status().isForbidden());

        // Create rental -> tenant & owner receive RENTAL notification
        mockMvc.perform(post("/api/v1/rentals")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "propertyId": "%s",
                                  "unitNumber": "301",
                                  "tenantId": "%s",
                                  "startDate": "%s",
                                  "endDate": "%s",
                                  "monthlyRent": 20000,
                                  "securityDeposit": 40000
                                }
                                """.formatted(propertyId, tenant.userId(), LocalDate.now(), LocalDate.now().plusMonths(12))))
                .andExpect(status().isCreated());

        // Duplicate rental conflict produces zero extra audit logs or notifications
        int auditBeforeConflict = auditLogRepository.findAll().size();
        long tenantNotifBeforeConflict = notificationRepository.findByTargetUserId(tenant.userId()).size();
        mockMvc.perform(post("/api/v1/rentals")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "propertyId": "%s",
                                  "unitNumber": "301",
                                  "tenantId": "%s",
                                  "startDate": "%s",
                                  "endDate": "%s",
                                  "monthlyRent": 20000,
                                  "securityDeposit": 40000
                                }
                                """.formatted(propertyId, tenant.userId(), LocalDate.now(), LocalDate.now().plusMonths(12))))
                .andExpect(status().isConflict());
        assertThat(auditLogRepository.findAll()).hasSize(auditBeforeConflict);
        assertThat(notificationRepository.findByTargetUserId(tenant.userId())).hasSize((int) tenantNotifBeforeConflict);

        // Tenant creates maintenance -> owner & assigned manager notified, tenant NOT self-notified, otherManager NOT notified
        MvcResult maintResult = mockMvc.perform(post("/api/v1/maintenance")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tenant.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "propertyId": "%s",
                                  "roomName": "Kitchen",
                                  "title": "Sink Leak",
                                  "description": "Dripping pipe",
                                  "priority": "High"
                                }
                                """.formatted(propertyId)))
                .andExpect(status().isCreated())
                .andReturn();
        String maintId = objectMapper.readTree(maintResult.getResponse().getContentAsString())
                .path("data").path("id").asText();

        assertThat(notificationRepository.findByTargetUserId(manager.userId()))
                .anyMatch(n -> "New Maintenance Request".equals(n.title()));
        assertThat(notificationRepository.findByTargetUserId(owner.userId()))
                .anyMatch(n -> "New Maintenance Request".equals(n.title()));
        assertThat(notificationRepository.findByTargetUserId(otherManager.userId())).isEmpty();
        assertThat(notificationRepository.findByTargetUserId(tenant.userId()))
                .noneMatch(n -> "New Maintenance Request".equals(n.title()));

        // Owner updates maintenance status -> live assigned manager & tenant notified, owner NOT self-notified
        int ownerCountBeforeStatus = notificationRepository.findByTargetUserId(owner.userId()).size();
        mockMvc.perform(patch("/api/v1/maintenance/" + maintId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"In Progress\"}"))
                .andExpect(status().isOk());

        assertThat(notificationRepository.findByTargetUserId(manager.userId()))
                .anyMatch(n -> "Maintenance Status Updated".equals(n.title()));
        assertThat(notificationRepository.findByTargetUserId(tenant.userId()))
                .anyMatch(n -> "Maintenance Status Updated".equals(n.title()));
        assertThat(notificationRepository.findByTargetUserId(owner.userId())).hasSize(ownerCountBeforeStatus);

        // Tenant comments -> owner & manager notified, tenant NOT self-notified
        int tenantCountBeforeComment = notificationRepository.findByTargetUserId(tenant.userId()).size();
        mockMvc.perform(post("/api/v1/maintenance/" + maintId + "/comments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tenant.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\": \"Please call before arriving.\"}"))
                .andExpect(status().isCreated());

        assertThat(notificationRepository.findByTargetUserId(owner.userId()))
                .anyMatch(n -> "New Maintenance Comment".equals(n.title()));
        assertThat(notificationRepository.findByTargetUserId(manager.userId()))
                .anyMatch(n -> "New Maintenance Comment".equals(n.title()));
        assertThat(notificationRepository.findByTargetUserId(tenant.userId())).hasSize(tenantCountBeforeComment);

        // Agreement draft -> submit -> tenant sign notifies both tenant & owner without logging signature
        MvcResult agrResult = mockMvc.perform(post("/api/v1/agreements")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Sunset 301 Lease",
                                  "propertyId": "%s",
                                  "unitNumber": "301",
                                  "tenantId": "%s",
                                  "monthlyRent": 20000,
                                  "securityDeposit": 40000,
                                  "startDate": "%s",
                                  "endDate": "%s",
                                  "paymentDueDay": 5,
                                  "clauses": [{ "title": "Term", "content": "12 months" }]
                                }
                                """.formatted(propertyId, tenant.userId(), LocalDate.now(), LocalDate.now().plusMonths(12))))
                .andExpect(status().isCreated())
                .andReturn();
        String agreementId = objectMapper.readTree(agrResult.getResponse().getContentAsString())
                .path("data").path("id").asText();

        mockMvc.perform(post("/api/v1/agreements/" + agreementId + "/submit")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/agreements/" + agreementId + "/sign")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tenant.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"signatureDataUrl\": \"" + VALID_PNG_SIG + "\"}"))
                .andExpect(status().isOk());

        assertThat(notificationRepository.findByTargetUserId(owner.userId()))
                .anyMatch(n -> n.title().startsWith("Agreement Signed by Tenant"));
        assertThat(notificationRepository.findByTargetUserId(tenant.userId()))
                .anyMatch(n -> n.title().startsWith("Agreement Signed by Tenant"));

        // Owner cannot mark tenant's notification as read (404 isolation)
        String tenantNotifId = notificationRepository.findByTargetUserId(tenant.userId()).get(0).id();
        mockMvc.perform(patch("/api/v1/notifications/" + tenantNotifId + "/read")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
                .andExpect(status().isNotFound());

        // Admin reads audit logs & confirms no secrets or signatures leaked
        mockMvc.perform(get("/api/v1/audit-logs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Password123!"))))
                .andExpect(content().string(not(containsString("data:image/png;base64"))));

        // Audit logs are immutable: no POST/PUT/PATCH/DELETE allowed
        mockMvc.perform(post("/api/v1/audit-logs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isMethodNotAllowed());
        mockMvc.perform(put("/api/v1/audit-logs/any")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isMethodNotAllowed());
        mockMvc.perform(delete("/api/v1/audit-logs/any")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isMethodNotAllowed());
    }

    private record AuthSession(String token, String userId) {
    }
}
