package com.shedplanner.service.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withUnauthorizedRequest;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class AuthClientTest {

  @Test
  void validateReturnsUserOn200ValidPayload() {
    RestClient.Builder builder = RestClient.builder().baseUrl("http://auth.local");
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    AuthClient client = new AuthClient(builder.build());

    server
        .expect(requestTo("http://auth.local/api/auth/validate"))
        .andExpect(method(HttpMethod.GET))
        .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer good-token"))
        .andRespond(
            withSuccess(
                """
                {"valid":true,"userId":"u1","username":"alice"}
                """,
                MediaType.APPLICATION_JSON));

    Optional<AuthenticatedUser> user = client.validateBearerToken("good-token");
    assertThat(user).contains(new AuthenticatedUser("u1", "alice"));
    server.verify();
  }

  @Test
  void validateReturnsEmptyOn401OrBlankToken() {
    RestClient.Builder builder = RestClient.builder().baseUrl("http://auth.local");
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    AuthClient client = new AuthClient(builder.build());

    assertThat(client.validateBearerToken(null)).isEmpty();
    assertThat(client.validateBearerToken("   ")).isEmpty();

    server
        .expect(requestTo("http://auth.local/api/auth/validate"))
        .andRespond(withUnauthorizedRequest());

    assertThat(client.validateBearerToken("bad-token")).isEmpty();
    server.verify();
  }

  @Test
  void validateReturnsEmptyWhenValidFlagIsFalse() {
    RestClient.Builder builder = RestClient.builder().baseUrl("http://auth.local");
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    AuthClient client = new AuthClient(builder.build());

    server
        .expect(requestTo("http://auth.local/api/auth/validate"))
        .andRespond(
            withSuccess(
                """
                {"valid":false,"userId":"u1","username":"alice"}
                """,
                MediaType.APPLICATION_JSON));

    assertThat(client.validateBearerToken("expired")).isEmpty();
    server.verify();
  }
}
