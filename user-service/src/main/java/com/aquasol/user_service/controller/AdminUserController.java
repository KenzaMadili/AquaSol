package com.aquasol.user_service.controller;

import com.aquasol.user_service.dto.CreateUserRequest;
import com.aquasol.user_service.dto.RoleRequest;
import com.aquasol.user_service.dto.StatusRequest;
import com.aquasol.user_service.dto.UpdateUserRequest;
import com.aquasol.user_service.dto.UserResponse;
import com.aquasol.user_service.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class AdminUserController {

    private final UserService userService;

    @GetMapping
    public List<UserResponse> list() {
        return userService.listAll();
    }

    @GetMapping("/{id}")
    public UserResponse get(@PathVariable Long id) {
        return userService.getById(id);
    }

    @PostMapping
    public ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.create(req));
    }

    @PutMapping("/{id}")
    public UserResponse update(@PathVariable Long id, @Valid @RequestBody UpdateUserRequest req) {
        return userService.update(id, req);
    }

    @PutMapping("/{id}/role")
    public UserResponse setRole(@PathVariable Long id, @Valid @RequestBody RoleRequest req,
                                Authentication authentication) {
        return userService.setRole(id, req.role(), actor(authentication));
    }

    @PatchMapping("/{id}/status")
    public UserResponse setStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest req,
                                  Authentication authentication) {
        return userService.setActive(id, req.active(), actor(authentication));
    }

    /** Email de l'administrateur connecte (lu dans le jeton par JwtAuthFilter). */
    private static String actor(Authentication authentication) {
        return authentication == null ? null : authentication.getName();
    }
}
