package com.shedplanner.auth.service;

import com.shedplanner.auth.domain.UserAccount;
import com.shedplanner.auth.dto.AuthResponse;
import com.shedplanner.auth.dto.LoginRequest;
import com.shedplanner.auth.dto.RegisterRequest;
import com.shedplanner.auth.dto.TokenValidationResponse;
import com.shedplanner.auth.repository.UserAccountRepository;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

  private static final String BEARER_PREFIX = "Bearer ";

  private final UserAccountRepository userAccountRepository;
  private final PasswordEncoder passwordEncoder;
  private final JwtService jwtService;

  @Transactional
  public AuthResponse register(RegisterRequest request) {
    String normalizedUsername = request.username().trim();
    String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);

    if (userAccountRepository.existsByUsername(normalizedUsername)) {
      throw new DuplicateUserException("Username is already registered");
    }
    if (userAccountRepository.existsByEmail(normalizedEmail)) {
      throw new DuplicateUserException("Email is already registered");
    }

    UserAccount user =
        UserAccount.builder()
            .username(normalizedUsername)
            .email(normalizedEmail)
            .passwordHash(passwordEncoder.encode(request.password()))
            .createdAt(Instant.now())
            .build();

    UserAccount saved = userAccountRepository.save(user);
    String token = jwtService.generateToken(saved);
    return new AuthResponse(token, saved.getId().toString(), saved.getUsername());
  }

  @Transactional(readOnly = true)
  public AuthResponse login(LoginRequest request) {
    String normalizedUsername = request.username().trim();
    UserAccount user =
        userAccountRepository
            .findByUsername(normalizedUsername)
            .orElseThrow(() -> new InvalidCredentialsException("Invalid username or password"));

    if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
      throw new InvalidCredentialsException("Invalid username or password");
    }

    String token = jwtService.generateToken(user);
    return new AuthResponse(token, user.getId().toString(), user.getUsername());
  }

  public Optional<TokenValidationResponse> validateToken(String authorizationHeader) {
    if (authorizationHeader == null || !authorizationHeader.startsWith(BEARER_PREFIX)) {
      return Optional.empty();
    }
    String token = authorizationHeader.substring(BEARER_PREFIX.length()).trim();
    return jwtService
        .parseToken(token)
        .map(claims -> new TokenValidationResponse(true, claims.userId(), claims.username()));
  }
}
