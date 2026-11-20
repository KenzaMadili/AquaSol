package com.aquasol.notification.security;

/** Utilisateur extrait du JWT : sub (id numerique), email et role (ADMIN ou AGRICULTEUR). */
public record AuthenticatedUser(Long id, String email, String role) {
}
