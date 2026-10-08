package com.aquasol.user_service.service;

import com.aquasol.user_service.dto.LoginRequest;
import com.aquasol.user_service.dto.LoginResponse;
import com.aquasol.user_service.entity.User;
import com.aquasol.user_service.repository.UserRepository;
import com.aquasol.user_service.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email())
                .filter(User::isActive)
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> new BadCredentialsException("Email ou mot de passe incorrect"));
        return new LoginResponse(jwtService.generateToken(user), user.getRole().name());
    }
}
