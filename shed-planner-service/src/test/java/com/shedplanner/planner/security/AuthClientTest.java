package com.shedplanner.planner.security;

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
import org.springframework.web.client.ResourceAccessException;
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

  @Test
  void validateUsesCommonAuthPrimaryWhenActive() {
    RestClient.Builder legacyBuilder = RestClient.builder().baseUrl("http://legacy.local");
    RestClient.Builder commonBuilder = RestClient.builder().baseUrl("http://common.local");
    MockRestServiceServer legacyServer = MockRestServiceServer.bindTo(legacyBuilder).build();
    MockRestServiceServer commonServer = MockRestServiceServer.bindTo(commonBuilder).build();
    AuthClient client = new AuthClient(legacyBuilder.build(), commonBuilder.build(), true, true);

    commonServer
        .expect(requestTo("http://common.local/api/v1/auth/introspect"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(
            withSuccess(
                """
                {"active":true,"sub":"common-u1","username":"alice"}
                """,
                MediaType.APPLICATION_JSON));

    assertThat(client.validateBearerToken("common-token"))
        .contains(new AuthenticatedUser("common-u1", "alice"));
    commonServer.verify();
    legacyServer.verify();
  }

  @Test
  void validateFallsBackToLegacyWhenCommonAuthUnavailable() {
    RestClient.Builder legacyBuilder = RestClient.builder().baseUrl("http://legacy.local");
    RestClient.Builder commonBuilder = RestClient.builder().baseUrl("http://common.local");
    MockRestServiceServer legacyServer = MockRestServiceServer.bindTo(legacyBuilder).build();
    MockRestServiceServer commonServer = MockRestServiceServer.bindTo(commonBuilder).build();
    AuthClient client = new AuthClient(legacyBuilder.build(), commonBuilder.build(), true, true);

    commonServer
        .expect(requestTo("http://common.local/api/v1/auth/introspect"))
        .andRespond(
            req -> {
              throw new ResourceAccessException("down");
            });
    legacyServer
        .expect(requestTo("http://legacy.local/api/auth/validate"))
        .andRespond(
            withSuccess(
                """
                {"valid":true,"userId":"legacy-u1","username":"bob"}
                """,
                MediaType.APPLICATION_JSON));

    assertThat(client.validateBearerToken("legacy-token"))
        .contains(new AuthenticatedUser("legacy-u1", "bob"));
    commonServer.verify();
    legacyServer.verify();
  }

  @Test
  void validateReturnsEmptyWhenCommonAuthInactiveAndFallbackDisabled() {
    RestClient.Builder legacyBuilder = RestClient.builder().baseUrl("http://legacy.local");
    RestClient.Builder commonBuilder = RestClient.builder().baseUrl("http://common.local");
    MockRestServiceServer legacyServer = MockRestServiceServer.bindTo(legacyBuilder).build();
    MockRestServiceServer commonServer = MockRestServiceServer.bindTo(commonBuilder).build();
    AuthClient client = new AuthClient(legacyBuilder.build(), commonBuilder.build(), true, false);

    commonServer
        .expect(requestTo("http://common.local/api/v1/auth/introspect"))
        .andRespond(
            withSuccess(
                """
                {"active":false}
                """,
                MediaType.APPLICATION_JSON));

    assertThat(client.validateBearerToken("legacy-token")).isEmpty();
    commonServer.verify();
    legacyServer.verify();
  }
}
