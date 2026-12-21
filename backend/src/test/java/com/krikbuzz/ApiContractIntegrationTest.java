package com.krikbuzz;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Contract tests for the required endpoints (auth, roles, health, balls, chat validation, predictions auth). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiContractIntegrationTest {
    @Autowired MockMvc mvc;

    private static final java.util.concurrent.atomic.AtomicInteger IP =
            new java.util.concurrent.atomic.AtomicInteger();

    private String testIp;

    @org.junit.jupiter.api.BeforeEach
    void isolateClient() {
        testIp = "192.0.2." + IP.incrementAndGet();
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
            authPost(String path) {
        return post(path).with(request -> {
            request.setRemoteAddr(testIp);
            return request;
        });
    }
    @Autowired ObjectMapper json;

    private String body(String name, String email, String pw) {
        return "{\"name\":\"" + name + "\",\"email\":\"" + email + "\",\"password\":\"" + pw + "\"}";
    }
    private JsonNode signup(String email) throws Exception {
        String res = mvc.perform(authPost("/api/auth/signup").contentType(MediaType.APPLICATION_JSON).content(body("Fan", email, "password123")))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(res);
    }

    @Test void healthIsOk() throws Exception {
        mvc.perform(get("/api/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ok"));
    }
    @Test void signupAlwaysCreatesFanEvenIfRoleIsSent() throws Exception {
        mvc.perform(authPost("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"X\",\"email\":\"x@t.com\",\"password\":\"password123\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.user.role").value("FAN")).andExpect(jsonPath("$.token").exists());
    }
    @Test void duplicateEmailIs409() throws Exception {
        signup("dup@t.com");
        mvc.perform(authPost("/api/auth/signup").contentType(MediaType.APPLICATION_JSON).content(body("A", "dup@t.com", "password123")))
                .andExpect(status().isConflict());
    }
    @Test void wrongPasswordIs401() throws Exception {
        signup("pw@t.com");
        mvc.perform(authPost("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"pw@t.com\",\"password\":\"wrongwrong\"}"))
                .andExpect(status().isUnauthorized());
    }
    @Test void shortPasswordIs400() throws Exception {
        mvc.perform(authPost("/api/auth/signup").contentType(MediaType.APPLICATION_JSON).content(body("A", "s@t.com", "123")))
                .andExpect(status().isBadRequest());
    }
    @Test void simulateRequiresAdmin() throws Exception {
        mvc.perform(post("/api/matches/demo/simulate")).andExpect(status().isUnauthorized());
        String fan = signup("fan1@t.com").get("token").asText();
        mvc.perform(post("/api/matches/demo/simulate").header("Authorization", "Bearer " + fan)).andExpect(status().isForbidden());
        String admin = json.readTree(mvc.perform(authPost("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"admin@test.com\",\"password\":\"AdminPass123\"}")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).get("token").asText();
        mvc.perform(post("/api/matches/demo/simulate").header("Authorization", "Bearer " + admin).contentType(MediaType.APPLICATION_JSON).content("{\"balls\":3}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.generated").value(3));
        mvc.perform(get("/api/matches/demo/balls?since=0")).andExpect(status().isOk()).andExpect(jsonPath("$.balls[0].seq").value(1))
                .andExpect(jsonPath("$.balls[2].seq").value(3));
    }
    @Test void chatAndPredictionsNeedLogin() throws Exception {
        mvc.perform(post("/api/matches/demo/chat").contentType(MediaType.APPLICATION_JSON).content("{\"message\":\"hi\"}")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/matches/demo/predictions").contentType(MediaType.APPLICATION_JSON).content("{\"bucket\":\"0-5\"}")).andExpect(status().isUnauthorized());
    }
    @Test void abusiveChatIs422AndRateLimitIs429() throws Exception {
        String t = signup("chat@t.com").get("token").asText();
        mvc.perform(post("/api/matches/demo/chat").header("Authorization", "Bearer " + t).contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"you are a bitch\"}")).andExpect(status().isUnprocessableEntity());
        for (int i = 0; i < 4; i++)
            mvc.perform(post("/api/matches/demo/chat").header("Authorization", "Bearer " + t).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"message\":\"great shot " + i + "\"}")).andExpect(status().isCreated());
        mvc.perform(post("/api/matches/demo/chat").header("Authorization", "Bearer " + t).contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"one more\"}")).andExpect(status().isTooManyRequests());
    }
    @Test void askUnknownQuestionIsRefusedWithoutAi() throws Exception {
        mvc.perform(post("/api/matches/demo/ask").contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"What is the weather in Paris?\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.answer").value("Sorry, I don't have that information for this match."));
    }

    @Test void signupRateLimitIs429() throws Exception {
        for (int i = 0; i < 5; i++)
            signup("limit" + i + "@t.com");

        mvc.perform(authPost("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body("Fan", "limit5@t.com", "password123")))
                .andExpect(status().isTooManyRequests());
    }

    @Test void loginRateLimitIs429() throws Exception {
        String data = json.writeValueAsString(java.util.Map.of(
                "email", "missing@t.com",
                "password", "wrongpassword"));

        for (int i = 0; i < 10; i++)
            mvc.perform(authPost("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(data))
                    .andExpect(status().isUnauthorized());

        mvc.perform(authPost("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(data))
                .andExpect(status().isTooManyRequests());
    }

    @Test void logoutRevokesToken() throws Exception {
        String token = signup("logout@t.com").get("token").asText();

        mvc.perform(get("/api/users/me")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mvc.perform(post("/api/auth/logout")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mvc.perform(get("/api/users/me")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test void invalidJwtIsRejected() throws Exception {
        mvc.perform(get("/api/users/me")
                .header("Authorization", "Bearer invalid.token.value"))
                .andExpect(status().isUnauthorized());
    }


    @Test void askRateLimitIs429() throws Exception {
        String data = json.writeValueAsString(java.util.Map.of(
                "question", "What is the weather in Paris?"));

        for (int i = 0; i < 10; i++)
            mvc.perform(authPost("/api/matches/demo/ask")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(data))
                    .andExpect(status().isOk());

        mvc.perform(authPost("/api/matches/demo/ask")
                .contentType(MediaType.APPLICATION_JSON)
                .content(data))
                .andExpect(status().isTooManyRequests());
    }

}
