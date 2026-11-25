package com.aquasol.weather.security;

public record AuthenticatedUser(Long id, String role) { }
