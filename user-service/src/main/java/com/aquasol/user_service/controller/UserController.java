package com.aquasol.user_service.controller;

import com.aquasol.user_service.dto.ChangePasswordRequest;
import com.aquasol.user_service.dto.UpdateUserRequest;
import com.aquasol.user_service.dto.UserResponse;
import com.aquasol.user_service.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users/me")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping
    public UserResponse me(Authentication auth) {
        return userService.getProfile(auth.getName());
    }

    @PutMapping
    public UserResponse updateMe(Authentication auth, @Valid @RequestBody UpdateUserRequest req) {
        return userService.updateProfile(auth.getName(), req);
    }

    @PutMapping("/password")
    public ResponseEntity<Void> changePassword(Authentication auth,
                                               @Valid @RequestBody ChangePasswordRequest req) {
        userService.changePassword(auth.getName(), req);
        return ResponseEntity.noContent().build();
    }
}
