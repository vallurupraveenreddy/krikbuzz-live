package com.krikbuzz.security;

import com.krikbuzz.entity.Role;

/** The logged-in user, rebuilt from the JWT on every request. User IDs are never read from request bodies. */
public record AuthUser(Long id, String name, String email, Role role, String jti) { }
