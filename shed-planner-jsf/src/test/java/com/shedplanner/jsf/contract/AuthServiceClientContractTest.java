package com.shedplanner.jsf.contract;

import static org.assertj.core.api.Assertions.assertThat;

import com.shedplanner.jsf.client.AuthServiceClient;
import com.shedplanner.jsf.dto.AuthResponse;
import com.shedplanner.jsf.dto.LoginRequest;
import com.shedplanner.jsf.dto.RegisterRequest;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.contract.stubrunner.spring.AutoConfigureStubRunner;
import org.springframework.cloud.contract.stubrunner.spring.StubRunnerPort;
import org.springframework.cloud.contract.stubrunner.spring.StubRunnerProperties;
import org.springframework.web.client.RestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@AutoConfigureStubRunner(
    ids = "com.shedplanner:shed-planner-auth:+:stubs:0",
    stubsMode = StubRunnerProperties.StubsMode.LOCAL)
class AuthServiceClientContractTest {

  @StubRunnerPort("shed-planner-auth")
  private int authStubPort;

  @Test
  void registerAndLoginMatchAuthServiceContract() {
    RestClient restClient =
        RestClient.builder().baseUrl("http://localhost:" + authStubPort).build();
    AuthServiceClient client = new AuthServiceClient(restClient);

    AuthResponse registered =
        client.register(new RegisterRequest("alice", "alice@example.com", "password123"));
    assertThat(registered)
        .isEqualTo(
            new AuthResponse("valid-token", "11111111-1111-1111-1111-111111111111", "alice"));

    AuthResponse loggedIn = client.login(new LoginRequest("alice", "password123"));
    assertThat(loggedIn)
        .isEqualTo(
            new AuthResponse("valid-token", "11111111-1111-1111-1111-111111111111", "alice"));
  }
}
