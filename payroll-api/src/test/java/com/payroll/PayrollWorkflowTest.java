package com.payroll;

import static org.mockito.ArgumentMatchers.any;


import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;


import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.jdbc.SqlConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.jayway.jsonpath.JsonPath;
import com.payroll.integration.PayrollSystemClient;

// Avant CHAQUE test, la base de test est recréée avec les données de démonstration
@SpringBootTest

@Sql(scripts = "/payroll_schema.sql",
        config = @SqlConfig(separator = ScriptUtils.EOF_STATEMENT_SEPARATOR))
class PayrollWorkflowTest {

    private static final String FILES = "/api/v1/dossiers-paie";
    private static final String ITEMS = "/api/v1/elements-variables";
    private static final String APPROVE = "{\"decision\":\"APPROVED\"}";
    private static final String ITEM_OK = "{\"status\":\"APPROVED\"}";

    // Les comptes de démonstration (identifiants de la table app_user)
    private static final RequestPostProcessor HR = as("HR", 2);
    private static final RequestPostProcessor ACCOUNTING = as("ACCOUNTING", 3);
    private static final RequestPostProcessor MANAGER = as("MANAGER", 4);
    private static final RequestPostProcessor EMPLOYEE = as("EMPLOYEE", 5);
    private static final RequestPostProcessor ADMIN = as("ADMIN", 1);

    @Autowired
    MockMvc mvc;

    // Le vrai système de paie est remplacé par un faux dont on contrôle les réponses
    @MockitoBean
    PayrollSystemClient client;

    // ------------------------------------------------------------------ sécurité

    @Test
    void requestWithoutTokenIsRejected() throws Exception {
        mvc.perform(MockMvcRequestBuilders.get("/api/v1/employees"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void employeeCannotReadTheEmployeeList() throws Exception {
        get("/api/v1/employees", EMPLOYEE).andExpect(status().isForbidden());
    }

    // ------------------------------------------------------------------ création et soumission

    @Test
    void hrCreatesAFileButNotTwiceForTheSamePeriod() throws Exception {
        String body = "{\"employeeId\":4,\"period\":\"2026-11\"}";
        post(FILES, HR, body).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"));
        post(FILES, HR, body).andExpect(status().isConflict());
    }

    @Test
    void aFileWithoutItemsCannotBeSubmitted() throws Exception {
        String created = post(FILES, HR, "{\"employeeId\":4,\"period\":\"2026-11\"}")
                .andReturn().getResponse().getContentAsString();
        int fileId = JsonPath.read(created, "$.id");
        post(FILES + "/" + fileId + "/soumission", HR, null).andExpect(status().isConflict());
    }

    // ------------------------------------------------------------------ règles du responsable

    @Test
    void managerCannotDecideOnAnotherDepartment() throws Exception {
        // Mariam appartient au département RH, le responsable est celui de l'informatique
        String file = post(FILES, HR, "{\"employeeId\":6,\"period\":\"2026-12\"}")
                .andReturn().getResponse().getContentAsString();
        int fileId = JsonPath.read(file, "$.id");
        String item = post(ITEMS, HR, "{\"payrollFileId\":" + fileId
                + ",\"type\":\"BONUS\",\"amountOrDuration\":20000,\"date\":\"2026-12-10\"}")
                .andReturn().getResponse().getContentAsString();
        int itemId = JsonPath.read(item, "$.id");
        post(FILES + "/" + fileId + "/soumission", HR, null).andExpect(status().isOk());

        patch(ITEMS + "/" + itemId + "/statut", MANAGER, ITEM_OK).andExpect(status().isForbidden());
    }

    @Test
    void managerCannotValidateWhileItemsArePending() throws Exception {
        patch(FILES + "/1/validation", MANAGER, APPROVE).andExpect(status().isConflict());
    }

    @Test
    void rejectingAFileRequiresAReason() throws Exception {
        patch(ITEMS + "/1/statut", MANAGER, ITEM_OK).andExpect(status().isOk());
        patch(ITEMS + "/2/statut", MANAGER, ITEM_OK).andExpect(status().isOk());
        patch(FILES + "/1/validation", MANAGER, "{\"decision\":\"REJECTED\"}")
                .andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------------ circuit et transfert

    @Test
    void fullCircuitEndsInTransferred() throws Exception {
        given(client.send(any())).willReturn(new PayrollSystemClient.Outcome(true, "PAY-TEST-1", null));
        file1ToPendingAccounting();

        patch(FILES + "/1/validation", ACCOUNTING, APPROVE).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("TRANSFERRED"))
                .andExpect(jsonPath("$.externalReference").value("PAY-TEST-1"));
    }

    @Test
    void failedTransferCanBeRetried() throws Exception {
        given(client.send(any())).willReturn(
                new PayrollSystemClient.Outcome(false, null, "panne"),
                new PayrollSystemClient.Outcome(true, "PAY-TEST-2", null));
        file1ToPendingAccounting();

        patch(FILES + "/1/validation", ACCOUNTING, APPROVE).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("TRANSFER_FAILED"));
        post(FILES + "/1/transfert", ACCOUNTING, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("TRANSFERRED"));
    }

    @Test
    void aTransferredFileCannotBeReopened() throws Exception {
        given(client.send(any())).willReturn(new PayrollSystemClient.Outcome(true, "PAY-TEST-3", null));
        file1ToPendingAccounting();
        patch(FILES + "/1/validation", ACCOUNTING, APPROVE).andExpect(status().isOk());

        patch(FILES + "/1/reouverture", HR, null).andExpect(status().isConflict());
    }

    @Test
    void anOldManagerApprovalDoesNotSurviveAReopening() throws Exception {
        managerApprovesFile1();
        patch(FILES + "/1/reouverture", HR, null).andExpect(status().isOk());
        post(FILES + "/1/soumission", HR, null).andExpect(status().isOk());
        patch(ITEMS + "/1/statut", MANAGER, ITEM_OK).andExpect(status().isOk());
        patch(ITEMS + "/2/statut", MANAGER, ITEM_OK).andExpect(status().isOk());

        // Les éléments sont de nouveau approuvés, mais la validation du dossier date d'avant la resoumission
        post(FILES + "/1/consolidation", HR, null).andExpect(status().isConflict());
    }
    
    
    
    // ------------------------------------------------------------------ cloisonnement en lecture

    @Test
    void employeeSeesOnlyHisOwnFiles() throws Exception {
        get(FILES, EMPLOYEE).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].employeeId").value(4));
        get(FILES + "/2", EMPLOYEE).andExpect(status().isForbidden());
        get(ITEMS + "?payrollFileId=2", EMPLOYEE).andExpect(status().isForbidden());
    }

    @Test
    void managerDoesNotSeeFilesOfAnotherDepartment() throws Exception {
        String created = post(FILES, HR, "{\"employeeId\":6,\"period\":\"2026-12\"}")
                .andReturn().getResponse().getContentAsString();
        int otherDepartmentFile = JsonPath.read(created, "$.id");

        // Le responsable informatique ne voit que les dossiers 1 et 2 (département IT)
        get(FILES, MANAGER).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        get(FILES + "/" + otherDepartmentFile, MANAGER).andExpect(status().isForbidden());
    }

    @Test
    void hrAndAccountingSeeEveryFile() throws Exception {
        get(FILES, HR).andExpect(jsonPath("$.length()").value(2));
        get(FILES, ACCOUNTING).andExpect(jsonPath("$.length()").value(2));
    }

    // ------------------------------------------------------------------ outils

    // Le dossier 1 (Fatou, déjà soumis dans les données de démo) est approuvé par le responsable
    private void managerApprovesFile1() throws Exception {
        patch(ITEMS + "/1/statut", MANAGER, ITEM_OK).andExpect(status().isOk());
        patch(ITEMS + "/2/statut", MANAGER, ITEM_OK).andExpect(status().isOk());
        patch(FILES + "/1/validation", MANAGER, APPROVE).andExpect(status().isOk());
    }

    private void file1ToPendingAccounting() throws Exception {
        managerApprovesFile1();
        post(FILES + "/1/consolidation", HR, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING_ACCOUNTING"));
    }

    // Faux jeton : on choisit seulement l'identifiant et le rôle de l'utilisateur
    private static RequestPostProcessor as(String role, int userId) {
        return SecurityMockMvcRequestPostProcessors.jwt()
                .jwt(j -> j.subject("user" + userId).claim("uid", userId).claim("role", role))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private ResultActions get(String url, RequestPostProcessor user) throws Exception {
        return send(MockMvcRequestBuilders.get(url), user, null);
    }

    private ResultActions post(String url, RequestPostProcessor user, String json) throws Exception {
        return send(MockMvcRequestBuilders.post(url), user, json);
    }

    private ResultActions patch(String url, RequestPostProcessor user, String json) throws Exception {
        return send(MockMvcRequestBuilders.patch(url), user, json);
    }

    private ResultActions send(MockHttpServletRequestBuilder request, RequestPostProcessor user, String json)
            throws Exception {
        request.with(user);
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mvc.perform(request);
    }
    
    // ------------------------------------------------------------------ administration

    @Test
    void deactivatedEmployeeCannotLogIn() throws Exception {
        String login = "{\"username\":\"fatou\",\"password\":\"Passw0rd!\"}";
        mvc.perform(MockMvcRequestBuilders.post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON).content(login)).andExpect(status().isOk());

        send(MockMvcRequestBuilders.delete("/api/v1/employees/4"), HR, null)
                .andExpect(status().isNoContent());

        mvc.perform(MockMvcRequestBuilders.post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON).content(login)).andExpect(status().isUnauthorized());
    }

    @Test
    void auditLogIsReservedToAdministrators() throws Exception {
        get("/api/v1/audit?dossierId=1", HR).andExpect(status().isForbidden());
        get("/api/v1/audit?dossierId=1", ADMIN).andExpect(status().isOk());
    }

    @Test
    void aDepartmentInUseCannotBeDeleted() throws Exception {
        send(MockMvcRequestBuilders.delete("/api/v1/departments/3"), ADMIN, null)
                .andExpect(status().isConflict());
    }
}