package com.shedplanner.jsf.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withUnauthorizedRequest;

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
}
