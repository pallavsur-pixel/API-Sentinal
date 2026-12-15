package com.apisentinel.auth;

import com.apisentinel.auth.dto.*;
import com.apisentinel.common.ApiException;
import com.apisentinel.user.User;
import com.apisentinel.user.UserRepository;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    public AuthService(UserRepository users, PasswordEncoder encoder, AuthenticationManager authenticationManager, JwtService jwtService) {
        this.users = users; this.encoder = encoder; this.authenticationManager = authenticationManager; this.jwtService = jwtService;
    }
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (users.existsByEmail(email)) throw new ApiException.Conflict("An account with this email already exists.");
        User user = users.save(new User(request.name().trim(), email, encoder.encode(request.password())));
        var principal = org.springframework.security.core.userdetails.User.withUsername(email).password(user.getPasswordHash()).authorities("USER").build();
        return response(user, principal);
    }
    public AuthResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase();
        var auth = authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(email, request.password()));
        var user = users.findByEmail(email).orElseThrow();
        return response(user, (org.springframework.security.core.userdetails.UserDetails) auth.getPrincipal());
    }
    private AuthResponse response(User user, org.springframework.security.core.userdetails.UserDetails principal) {
        return new AuthResponse("Bearer", jwtService.generateToken(principal), jwtService.getExpirationSeconds(), UserResponse.from(user));
    }
}
