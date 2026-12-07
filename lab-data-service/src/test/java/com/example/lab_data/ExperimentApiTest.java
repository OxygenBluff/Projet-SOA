package com.example.lab_data;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.example.lab_data.audit.AuditPublisher;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ExperimentApiTest {

    private static final String TICKET = "X-Ticket-Id";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    AuditPublisher audit;

    /** A logged-in user "user-1" with the given clearance. */
    private static RequestPostProcessor user(int clearance) {
        return jwt().jwt(j -> j.subject("user-1").claim("clearance", clearance));
    }

    private String createExperiment() throws Exception {
        String body = mvc.perform(post("/experiments")
                        .with(user(2))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Culture A\",\"description\":\"secret\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Matcher m = Pattern.compile("\"id\":\"([^\"]+)\"").matcher(body);
        m.find();
        return m.group(1);
    }

    @Test
    void noJwtIs401() throws Exception {
        mvc.perform(get("/experiments")).andExpect(status().isUnauthorized());
    }

    @Test
    void validTicketWithoutJwtIs401() throws Exception {
        mvc.perform(get("/experiments/" + UUID.randomUUID()).header(TICKET, "T-1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void discoveryListNeedsJwtButNoTicketAndShowsOnlyIdAndTitle() throws Exception {
        createExperiment();
        mvc.perform(get("/experiments").with(user(1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").exists())
                .andExpect(jsonPath("$[0].title").exists())
                .andExpect(jsonPath("$[0].description").doesNotExist());
    }

    @Test
    void lowClearanceCannotCreate() throws Exception {
        mvc.perform(post("/experiments")
                        .with(user(1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"x\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void creatorComesFromTheToken() throws Exception {
        mvc.perform(post("/experiments")
                        .with(user(2))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"x\",\"createdBy\":\"hacker\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.createdBy").value("user-1"))
                .andExpect(jsonPath("$.status").value("PLANNED"));
    }

    @Test
    void blankTitleIs400() throws Exception {
        mvc.perform(post("/experiments")
                        .with(user(2))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void missingTicketIs401() throws Exception {
        String id = createExperiment();
        mvc.perform(get("/experiments/" + id).with(user(2)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("TICKET_INVALID"));
    }

    @Test
    void revokedTicketIs401() throws Exception {
        String id = createExperiment();
        mvc.perform(get("/experiments/" + id).with(user(2)).header(TICKET, "REVOKED"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void readOnlyTicketCanReadButNotWrite() throws Exception {
        String id = createExperiment();
        mvc.perform(get("/experiments/" + id + "/results").with(user(2)).header(TICKET, "READONLY"))
                .andExpect(status().isOk());
        mvc.perform(post("/experiments/" + id + "/results")
                        .with(user(2))
                        .header(TICKET, "READONLY")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"label\":\"pH\",\"value\":7.2}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("TICKET_FORBIDDEN"));
    }

    @Test
    void getExperimentWithTicket() throws Exception {
        String id = createExperiment();
        mvc.perform(get("/experiments/" + id).with(user(2)).header(TICKET, "T-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Culture A"));
    }

    @Test
    void unknownExperimentIs404() throws Exception {
        mvc.perform(get("/experiments/" + UUID.randomUUID()).with(user(2)).header(TICKET, "T-1"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void malformedIdIs400() throws Exception {
        mvc.perform(get("/experiments/not-a-uuid").with(user(2)).header(TICKET, "T-1"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void resultsObservationsAndExport() throws Exception {
        String id = createExperiment();

        mvc.perform(post("/experiments/" + id + "/results")
                        .with(user(2)).header(TICKET, "T-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"label\":\"pH\",\"value\":7.2,\"unit\":\"pH\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.recordedBy").value("user-1"));

        mvc.perform(post("/experiments/" + id + "/observations")
                        .with(user(2)).header(TICKET, "T-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"Colour change after 2h\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.author").value("user-1"));

        mvc.perform(get("/experiments/" + id + "/export").with(user(2)).header(TICKET, "T-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results.length()").value(1))
                .andExpect(jsonPath("$.observations.length()").value(1));
    }

    @Test
    void readOnlyTicketCannotExport() throws Exception {
        String id = createExperiment();
        mvc.perform(get("/experiments/" + id + "/export").with(user(2)).header(TICKET, "READONLY"))
                .andExpect(status().isForbidden());
    }

    @Test
    void deniedAccessIsAuditedWithTheTokenUser() throws Exception {
        String id = createExperiment();
        mvc.perform(get("/experiments/" + id).with(user(2)).header(TICKET, "REVOKED"));
        verify(audit).publish(argThat(e -> e.eventType().equals("ACCESS_DENIED")
                && e.resourceId().equals(id)
                && e.userId().equals("user-1")));
    }
    @Test
    void corsPreflightFromAngularIsAllowed() throws Exception {
        mvc.perform(options("/experiments")
                        .header("Origin", "http://localhost:4200")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "authorization,x-ticket-id"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:4200"));
    }
}