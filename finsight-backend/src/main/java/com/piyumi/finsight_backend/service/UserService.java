package com.piyumi.finsight_backend.service;

import com.piyumi.finsight_backend.dto.AuthResponse;
import org.springframework.transaction.annotation.Transactional;
import com.piyumi.finsight_backend.dto.ChangePasswordRequest;
import com.piyumi.finsight_backend.dto.UpdateProfileRequest;
import com.piyumi.finsight_backend.entity.User;
import com.piyumi.finsight_backend.repository.PushSubscriptionRepository;
import com.piyumi.finsight_backend.repository.TransactionRepository;
import com.piyumi.finsight_backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final TransactionRepository transactionRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthService authService;
    private final PushSubscriptionRepository pushSubscriptionRepository;

    public Map<String, Object> getProfile(String email) {
        User user = userRepository.findByEmail(email).orElseThrow();
        long txCount = transactionRepository.countByUserEmail(email);
        return Map.of(
                "id", user.getId(),
                "email", user.getEmail(),
                "fullName", user.getFullName(),
                "memberSince", user.getCreatedAt().toLocalDate().toString(),
                "transactionCount", txCount
        );
    }

    public Map<String, Object> updateProfile(String email, UpdateProfileRequest request) {
        User user = userRepository.findByEmail(email).orElseThrow();
        user.setFullName(request.fullName());
        userRepository.save(user);
        return getProfile(email);
    }

    /** Changing the password signs out every other device. */
    @Transactional
    public AuthResponse changePassword(String email, ChangePasswordRequest request) {
        User user = userRepository.findByEmail(email).orElseThrow();

        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            // Not 401: the caller is signed in, and 401 would make the client refresh its session
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "New password must be different from the current one");
        }

        user.setPassword(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        pushSubscriptionRepository.deleteAllForUser(user.getId()); // this device connects again by itself
        return authService.replaceAllSessions(user);
    }
}