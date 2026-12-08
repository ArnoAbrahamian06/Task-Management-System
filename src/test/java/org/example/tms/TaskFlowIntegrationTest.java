package org.example.tms;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Сквозной интеграционный тест основного сценария:
 * регистрация → логин → создание команды → проекта → задачи → смена статуса.
 * БД — H2 в памяти (профиль test), схема создаётся Hibernate по сущностям.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class TaskFlowIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    private static String token;
    private static long projectId;
    private static long taskId;

    private HttpHeaders authHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    private JsonNode body(ResponseEntity<String> response) throws Exception {
        return objectMapper.readTree(response.getBody());
    }

    @Test
    @Order(1)
    void registerCreatesUser() {
        var request = Map.of(
                "email", "lead@example.com",
                "name", "Team Lead",
                "password", "secret123"
        );

        ResponseEntity<String> response = restTemplate.postForEntity("/api/auth/register", request, String.class);

        assertThat(response.getStatusCode().value()).isEqualTo(201);
        assertThat(response.getBody()).contains("lead@example.com");
        assertThat(response.getBody()).doesNotContain("secret123");
    }

    @Test
    @Order(2)
    void loginReturnsJwtToken() {
        var request = Map.of("email", "lead@example.com", "password", "secret123");

        ResponseEntity<String> response = restTemplate.postForEntity("/api/auth/login", request, String.class);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).isNotBlank();
        token = response.getBody();
    }

    @Test
    @Order(3)
    void loginWithWrongPasswordReturns401() {
        var request = Map.of("email", "lead@example.com", "password", "wrong-password");

        ResponseEntity<String> response = restTemplate.postForEntity("/api/auth/login", request, String.class);

        assertThat(response.getStatusCode().value()).isEqualTo(401);
    }

    @Test
    @Order(4)
    void registerWithInvalidEmailReturns400() {
        var request = Map.of("email", "", "name", "No Email", "password", "secret123");

        ResponseEntity<String> response = restTemplate.postForEntity("/api/auth/register", request, String.class);

        assertThat(response.getStatusCode().value()).isEqualTo(400);
    }

    @Test
    @Order(5)
    void createTeamMakesCreatorTeamLead() throws Exception {
        ResponseEntity<String> response = restTemplate.exchange(
                "/api/teams",
                HttpMethod.POST,
                new HttpEntity<>(Map.of("name", "Core Team"), authHeaders()),
                String.class
        );
        assertThat(response.getStatusCode().is2xxSuccessful())
                .as("POST /api/teams: status=%s body=%s", response.getStatusCode(), response.getBody())
                .isTrue();

        ResponseEntity<String> myTeams = restTemplate.exchange(
                "/api/teams/my", HttpMethod.GET, new HttpEntity<>(authHeaders()), String.class
        );
        JsonNode teams = body(myTeams);
        assertThat(teams.isArray()).isTrue();
        assertThat(teams.size()).isEqualTo(1);
        assertThat(teams.get(0).get("position").asText()).isEqualTo("TEAM_LEAD");
    }

    @Test
    @Order(6)
    void createProjectInOwnTeam() throws Exception {
        long teamId = getOnlyTeamId();

        var request = Map.of(
                "name", "Portfolio Project",
                "description", "Project created from integration test",
                "teamId", teamId
        );
        ResponseEntity<String> response = restTemplate.exchange(
                "/api/projects", HttpMethod.POST, new HttpEntity<>(request, authHeaders()), String.class
        );

        assertThat(response.getStatusCode().value()).isEqualTo(201);
        projectId = body(response).get("id").asLong();
        assertThat(projectId).isPositive();
    }

    @Test
    @Order(7)
    void createAndUpdateTask() throws Exception {
        var request = Map.of(
                "title", "Write integration tests",
                "description", "Cover the main flow",
                "projectId", projectId,
                "priority", "HIGH"
        );
        ResponseEntity<String> created = restTemplate.exchange(
                "/api/tasks", HttpMethod.POST, new HttpEntity<>(request, authHeaders()), String.class
        );

        assertThat(created.getStatusCode().value()).isEqualTo(201);
        JsonNode task = body(created);
        taskId = task.get("id").asLong();
        assertThat(task.get("status").asText()).isEqualTo("NEW");
        assertThat(task.get("priority").asText()).isEqualTo("HIGH");

        ResponseEntity<String> updated = restTemplate.exchange(
                "/api/tasks/" + taskId + "/status?status=DONE",
                HttpMethod.PATCH,
                new HttpEntity<>(authHeaders()),
                String.class
        );
        assertThat(updated.getStatusCode().value()).isEqualTo(200);
        assertThat(body(updated).get("status").asText()).isEqualTo("DONE");
    }

    @Test
    @Order(8)
    void taskAppearsInMyTasks() throws Exception {
        ResponseEntity<String> response = restTemplate.exchange(
                "/api/tasks/my", HttpMethod.GET, new HttpEntity<>(authHeaders()), String.class
        );

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(body(response).toString()).contains("Write integration tests");
    }

    @Test
    @Order(9)
    void projectCountersReflectTaskChanges() throws Exception {
        ResponseEntity<String> response = restTemplate.exchange(
                "/api/projects/my", HttpMethod.GET, new HttpEntity<>(authHeaders()), String.class
        );

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        JsonNode project = body(response).get(0);
        assertThat(project.get("tasksCount").asLong()).isEqualTo(1);
        assertThat(project.get("completedCount").asLong()).isEqualTo(1);
    }

    @Test
    @Order(10)
    void requestWithoutTokenIsRejected() {
        ResponseEntity<String> response = restTemplate.getForEntity("/api/tasks/my", String.class);

        assertThat(response.getStatusCode().value()).isIn(401, 403);
    }

    private long getOnlyTeamId() throws Exception {
        ResponseEntity<String> myTeams = restTemplate.exchange(
                "/api/teams/my", HttpMethod.GET, new HttpEntity<>(authHeaders()), String.class
        );
        return body(myTeams).get(0).get("team").get("id").asLong();
    }
}
