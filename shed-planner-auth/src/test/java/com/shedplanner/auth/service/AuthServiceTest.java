package com.shedplanner.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shedplanner.auth.domain.UserAccount;
import com.shedplanner.auth.dto.AuthResponse;
import com.shedplanner.auth.dto.LoginRequest;
import com.shedplanner.auth.dto.RegisterRequest;
import com.shedplanner.auth.dto.TokenValidationResponse;
import com.shedplanner.auth.repository.UserAccountRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

  @Mock private UserAccountRepository userAccountRepository;
  @Mock private PasswordEncoder passwordEncoder;
  @Mock private JwtService jwtService;

  @InjectMocks private AuthService authService;

  @Test
  void registerNormalizesEmailHashesPasswordAndReturnsToken() {
    UUID id = UUID.randomUUID();
    when(userAccountRepository.existsByUsername("alice")).thenReturn(false);
    when(userAccountRepository.existsByEmail("alice@example.com")).thenReturn(false);
    when(passwordEncoder.encode("secret123")).thenReturn("bcrypt-hash");
    when(userAccountRepository.save(any(UserAccount.class)))
        .thenAnswer(
            inv -> {
              UserAccount u = inv.getArgument(0);
              u.setId(id);
              return u;
            });
    when(jwtService.generateToken(any(UserAccount.class))).thenReturn("jwt-token");

    AuthResponse response =
        authService.register(new RegisterRequest(" alice ", " Alice@Example.COM ", "secret123"));

    assertThat(response).isEqualTo(new AuthResponse("jwt-token", id.toString(), "alice"));
    ArgumentCaptor<UserAccount> captor = ArgumentCaptor.forClass(UserAccount.class);
    verify(userAccountRepository).save(captor.capture());
    assertThat(captor.getValue().getEmail()).isEqualTo("alice@example.com");
    assertThat(captor.getValue().getUsername()).isEqualTo("alice");
    assertThat(captor.getValue().getPasswordHash()).isEqualTo("bcrypt-hash");
    assertThat(captor.getValue().getCreatedAt()).isNotNull();
  }

  @Test
  void registerThrowsWhenUsernameExists() {
    when(userAccountRepository.existsByUsername("alice")).thenReturn(true);

    assertThatThrownBy(
            () ->
                authService.register(
                    new RegisterRequest("alice", "alice@example.com", "secret123")))
        .isInstanceOf(DuplicateUserException.class)
        .hasMessage("Username is already registered");
  }

  @Test
  void registerThrowsWhenEmailExists() {
    when(userAccountRepository.existsByUsername("alice")).thenReturn(false);
    when(userAccountRepository.existsByEmail("alice@example.com")).thenReturn(true);

    assertThatThrownBy(
            () ->
                authService.register(
                    new RegisterRequest("alice", "alice@example.com", "secret123")))
        .isInstanceOf(DuplicateUserException.class)
        .hasMessage("Email is already registered");
  }

  @Test
  void loginReturnsTokenWhenCredentialsMatch() {
    UUID id = UUID.randomUUID();
    UserAccount user =
        UserAccount.builder()
            .id(id)
            .username("alice")
            .email("alice@example.com")
            .passwordHash("bcrypt-hash")
            .createdAt(Instant.now())
            .build();
    when(userAccountRepository.findByUsername("alice")).thenReturn(Optional.of(user));
    when(passwordEncoder.matches("secret123", "bcrypt-hash")).thenReturn(true);
    when(jwtService.generateToken(user)).thenReturn("jwt-token");

    AuthResponse response = authService.login(new LoginRequest(" alice ", "secret123"));

    assertThat(response).isEqualTo(new AuthResponse("jwt-token", id.toString(), "alice"));
  }

  @Test
  void loginThrowsWhenUserNotFound() {
    when(userAccountRepository.findByUsername("missing")).thenReturn(Optional.empty());

    assertThatThrownBy(() -> authService.login(new LoginRequest("missing", "secret123")))
        .isInstanceOf(InvalidCredentialsException.class);
  }

  @Test
  void loginThrowsWhenPasswordDoesNotMatch() {
    UserAccount user =
        UserAccount.builder()
            .id(UUID.randomUUID())
            .username("alice")
            .email("alice@example.com")
            .passwordHash("bcrypt-hash")
            .createdAt(Instant.now())
            .build();
    when(userAccountRepository.findByUsername("alice")).thenReturn(Optional.of(user));
    when(passwordEncoder.matches("wrong", "bcrypt-hash")).thenReturn(false);

    assertThatThrownBy(() -> authService.login(new LoginRequest("alice", "wrong")))
        .isInstanceOf(InvalidCredentialsException.class);
  }

  @Test
  void validateTokenParsesBearerHeader() {
    when(jwtService.parseToken("abc"))
        .thenReturn(Optional.of(new JwtService.TokenClaims("u-1", "alice")));

    Optional<TokenValidationResponse> response = authService.validateToken("Bearer abc");

    assertThat(response).contains(new TokenValidationResponse(true, "u-1", "alice"));
  }

  @Test
  void validateTokenRejectsMissingOrNonBearerHeader() {
    assertThat(authService.validateToken(null)).isEmpty();
    assertThat(authService.validateToken("Basic abc")).isEmpty();
  }
}
