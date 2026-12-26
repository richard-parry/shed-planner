package com.shedplanner.jsf.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withUnauthorizedRequest;

import com.shedplanner.jsf.config.ServiceClientProperties;
import com.shedplanner.jsf.dto.AuthResponse;
import com.shedplanner.jsf.dto.LoginRequest;
import com.shedplanner.jsf.dto.RegisterRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

class AuthServiceClientTest {

  @Test
  void loginAndRegisterReturnAuthResponse() {
    RestClient.Builder builder = RestClient.builder().baseUrl("http://auth.local");
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    AuthServiceClient client = new AuthServiceClient(builder.build());

    server
        .expect(requestTo("http://auth.local/api/auth/login"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(
            withSuccess(
                """
                {"token":"t1","userId":"u1","username":"alice"}
                """,
                MediaType.APPLICATION_JSON));
    server
        .expect(requestTo("http://auth.local/api/auth/register"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(
            withSuccess(
                """
                {"token":"t2","userId":"u2","username":"bob"}
                """,
                MediaType.APPLICATION_JSON));

    AuthResponse login = client.login(new LoginRequest("alice", "pw"));
    assertThat(login).isEqualTo(new AuthResponse("t1", "u1", "alice"));

    AuthResponse reg = client.register(new RegisterRequest("bob", "bob@example.com", "pw"));
    assertThat(reg).isEqualTo(new AuthResponse("t2", "u2", "bob"));
    server.verify();
  }

  @Test
  void loginAndRegisterWrapErrorsInRemoteServiceException() {
    RestClient.Builder builder = RestClient.builder().baseUrl("http://auth.local");
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    AuthServiceClient client = new AuthServiceClient(builder.build());

    server
        .expect(requestTo("http://auth.local/api/auth/login"))
        .andRespond(withUnauthorizedRequest());
    server
        .expect(requestTo("http://auth.local/api/auth/register"))
        .andRespond(withResourceNotFound());
    server
        .expect(requestTo("http://auth.local/api/auth/login"))
        .andRespond(
            req -> {
              throw new ResourceAccessException("down");
            });
    server
        .expect(requestTo("http://auth.local/api/auth/register"))
        .andRespond(
            req -> {
              throw new ResourceAccessException("down");
            });

    assertThatThrownBy(() -> client.login(new LoginRequest("alice", "bad")))
        .isInstanceOf(RemoteServiceException.class)
        .satisfies(ex -> assertThat(((RemoteServiceException) ex).getStatusCode()).isEqualTo(401));
    assertThatThrownBy(() -> client.register(new RegisterRequest("alice", "a@b.c", "pw")))
        .isInstanceOf(RemoteServiceException.class)
        .satisfies(ex -> assertThat(((RemoteServiceException) ex).getStatusCode()).isEqualTo(404));
    assertThatThrownBy(() -> client.login(new LoginRequest("alice", "pw")))
        .isInstanceOf(RemoteServiceException.class)
        .satisfies(ex -> assertThat(((RemoteServiceException) ex).getStatusCode()).isEqualTo(503));
    assertThatThrownBy(() -> client.register(new RegisterRequest("alice", "a@b.c", "pw")))
        .isInstanceOf(RemoteServiceException.class)
        .satisfies(ex -> assertThat(((RemoteServiceException) ex).getStatusCode()).isEqualTo(503));
    server.verify();
  }

  @Test
  void usesCommonAuthPrimaryAndFallsBackOn5xxOrNetworkError() {
    RestClient.Builder legacyBuilder = RestClient.builder().baseUrl("http://legacy.local");
    RestClient.Builder commonBuilder = RestClient.builder().baseUrl("http://common.local");
    MockRestServiceServer legacyServer = MockRestServiceServer.bindTo(legacyBuilder).build();
    MockRestServiceServer commonServer = MockRestServiceServer.bindTo(commonBuilder).build();
    ServiceClientProperties props =
        new ServiceClientProperties(
            "http://legacy.local", "http://common.local", true, true, "http://planner.local", 30);
    AuthServiceClient client =
        new AuthServiceClient(legacyBuilder.build(), commonBuilder.build(), props);

    commonServer
        .expect(requestTo("http://common.local/api/v1/auth/login"))
        .andRespond(
            withSuccess(
                """
                {"accessToken":"ct1","user":{"id":"cu1","username":"alice"}}
                """,
                MediaType.APPLICATION_JSON));
    commonServer
        .expect(requestTo("http://common.local/api/v1/auth/register"))
        .andRespond(withServerError());
    legacyServer
        .expect(requestTo("http://legacy.local/api/auth/register"))
        .andRespond(
            withSuccess(
                """
                {"token":"lt1","userId":"lu1","username":"bob"}
                """,
                MediaType.APPLICATION_JSON));
    commonServer
        .expect(requestTo("http://common.local/api/v1/auth/login"))
        .andRespond(
            req -> {
              throw new ResourceAccessException("down");
            });
    legacyServer
        .expect(requestTo("http://legacy.local/api/auth/login"))
        .andRespond(
            withSuccess(
                """
                {"token":"lt2","userId":"lu2","username":"carol"}
                """,
                MediaType.APPLICATION_JSON));

    assertThat(client.login(new LoginRequest("alice", "pw")))
        .isEqualTo(new AuthResponse("ct1", "cu1", "alice"));
    assertThat(client.register(new RegisterRequest("bob", "bob@example.com", "pw")))
        .isEqualTo(new AuthResponse("lt1", "lu1", "bob"));
    assertThat(client.login(new LoginRequest("carol", "pw")))
        .isEqualTo(new AuthResponse("lt2", "lu2", "carol"));
    commonServer.verify();
    legacyServer.verify();
  }

  @Test
  void doesNotFallBackOnCommonAuth401() {
    RestClient.Builder legacyBuilder = RestClient.builder().baseUrl("http://legacy.local");
    RestClient.Builder commonBuilder = RestClient.builder().baseUrl("http://common.local");
    MockRestServiceServer legacyServer = MockRestServiceServer.bindTo(legacyBuilder).build();
    MockRestServiceServer commonServer = MockRestServiceServer.bindTo(commonBuilder).build();
    ServiceClientProperties props =
        new ServiceClientProperties(
            "http://legacy.local", "http://common.local", true, true, "http://planner.local", 30);
    AuthServiceClient client =
        new AuthServiceClient(legacyBuilder.build(), commonBuilder.build(), props);

    commonServer
        .expect(requestTo("http://common.local/api/v1/auth/login"))
        .andRespond(withUnauthorizedRequest());

    assertThatThrownBy(() -> client.login(new LoginRequest("alice", "wrong")))
        .isInstanceOf(RemoteServiceException.class)
        .satisfies(ex -> assertThat(((RemoteServiceException) ex).getStatusCode()).isEqualTo(401));
    commonServer.verify();
    legacyServer.verify();
  }

  @Test
  void exchangeSsoCodeReturnsAuthResponseAndHandlesDisabledOrInvalid() {
    RestClient.Builder legacyBuilder = RestClient.builder().baseUrl("http://legacy.local");
    RestClient.Builder commonBuilder = RestClient.builder().baseUrl("http://common.local");
    MockRestServiceServer commonServer = MockRestServiceServer.bindTo(commonBuilder).build();
    ServiceClientProperties props =
        new ServiceClientProperties(
            "http://legacy.local", "http://common.local", true, false, "http://planner.local", 30);
    AuthServiceClient client =
        new AuthServiceClient(legacyBuilder.build(), commonBuilder.build(), props);

    commonServer
        .expect(requestTo("http://common.local/api/v1/auth/sso-exchange"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(
            withSuccess(
                """
                {"accessToken":"sso-tok","user":{"id":"su1","username":"alice"}}
                """,
                MediaType.APPLICATION_JSON));
    commonServer
        .expect(requestTo("http://common.local/api/v1/auth/sso-exchange"))
        .andRespond(withUnauthorizedRequest());

    assertThat(client.exchangeSsoCode("good-code"))
        .isEqualTo(new AuthResponse("sso-tok", "su1", "alice"));
    assertThatThrownBy(() -> client.exchangeSsoCode("bad-code"))
        .isInstanceOf(RemoteServiceException.class)
        .satisfies(ex -> assertThat(((RemoteServiceException) ex).getStatusCode()).isEqualTo(401));
    commonServer.verify();

    AuthServiceClient disabledClient = new AuthServiceClient(legacyBuilder.build());
    assertThatThrownBy(() -> disabledClient.exchangeSsoCode("any"))
        .isInstanceOf(RemoteServiceException.class)
        .satisfies(ex -> assertThat(((RemoteServiceException) ex).getStatusCode()).isEqualTo(503));
  }
}
