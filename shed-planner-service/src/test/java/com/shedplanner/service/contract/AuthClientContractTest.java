package com.shedplanner.service.contract;

import static org.assertj.core.api.Assertions.assertThat;

import com.shedplanner.service.security.AuthClient;
import com.shedplanner.service.security.AuthenticatedUser;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.contract.stubrunner.spring.AutoConfigureStubRunner;
import org.springframework.cloud.contract.stubrunner.spring.StubRunnerPort;
import org.springframework.cloud.contract.stubrunner.spring.StubRunnerProperties;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("test")
@AutoConfigureStubRunner(
    ids = "com.shedplanner:shed-planner-auth:+:stubs:0",
    stubsMode = StubRunnerProperties.StubsMode.LOCAL)
class AuthClientContractTest {

  @StubRunnerPort("shed-planner-auth")
  private int authStubPort;

  @Test
  void validatesGoodTokenAgainstAuthStub() {
    RestClient restClient =
        RestClient.builder().baseUrl("http://localhost:" + authStubPort).build();
    AuthClient authClient = new AuthClient(restClient);

    Optional<AuthenticatedUser> user = authClient.validateBearerToken("valid-token");

    assertThat(user)
        .contains(new AuthenticatedUser("11111111-1111-1111-1111-111111111111", "alice"));
  }

  @Test
  void rejectsInvalidTokenAgainstAuthStub() {
    RestClient restClient =
        RestClient.builder().baseUrl("http://localhost:" + authStubPort).build();
    AuthClient authClient = new AuthClient(restClient);

    assertThat(authClient.validateBearerToken("invalid-token")).isEmpty();
  }
}
