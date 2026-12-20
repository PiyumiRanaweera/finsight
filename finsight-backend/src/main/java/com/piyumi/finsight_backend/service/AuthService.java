package com.piyumi.finsight_backend.service;

import com.piyumi.finsight_backend.dto.AuthResponse;
import com.piyumi.finsight_backend.dto.LoginRequest;
import com.piyumi.finsight_backend.dto.RegisterRequest;
import com.piyumi.finsight_backend.entity.User;
import com.piyumi.finsight_backend.repository.UserRepository;
import com.piyumi.finsight_backend.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final CategoryService categoryService;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
        }
        User user = User.builder()
                .email(request.email())
                .password(passwordEncoder.encode(request.password()))
                .fullName(request.fullName())
                .build();
        userRepository.save(user);
        categoryService.createDefaults(user);
        return newSession(user);
    }

    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));
        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }
        return newSession(user);
    }

    public AuthResponse refresh(String refreshTokenValue) {
        var rotated = refreshTokenService.validateAndRotate(refreshTokenValue);
        return response(rotated.user(), rotated.token());
    }

    /** Ends one session. Needs only the refresh token, so it works after the access token expired. */
    public void logout(String refreshTokenValue) {
        refreshTokenService.revoke(refreshTokenValue);
    }

    /** Signs out every device, then starts a fresh session for the caller. */
    @Transactional
    public AuthResponse replaceAllSessions(User user) {
        refreshTokenService.revokeAll(user);
        return newSession(user);
    }

    private AuthResponse newSession(User user) {
        return response(user, refreshTokenService.create(user));
    }

    private AuthResponse response(User user, String refreshToken) {
        return new AuthResponse(jwtService.generateToken(user.getEmail()), refreshToken,
                user.getEmail(), user.getFullName());
    }
}
