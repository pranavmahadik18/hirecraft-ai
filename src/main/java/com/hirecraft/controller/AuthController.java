package com.hirecraft.controller;

import com.hirecraft.dto.AuthDtos.AuthResponse;
import com.hirecraft.dto.AuthDtos.LoginRequest;
import com.hirecraft.dto.AuthDtos.ProfileRequest;
import com.hirecraft.dto.AuthDtos.RegisterRequest;
import com.hirecraft.dto.AuthDtos.UserView;
import com.hirecraft.service.AuthService;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) { this.authService = authService; }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/me")
    public UserView me(Principal principal) {
        return authService.getProfile(principal.getName());
    }

    @PatchMapping("/me")
    public UserView update(Principal principal, @Valid @RequestBody ProfileRequest request) {
        return authService.updateProfile(principal.getName(), request);
    }
}
