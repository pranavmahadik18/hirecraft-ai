package com.hirecraft.service;

import com.hirecraft.config.JwtService;
import com.hirecraft.dto.AuthDtos.AuthResponse;
import com.hirecraft.dto.AuthDtos.LoginRequest;
import com.hirecraft.dto.AuthDtos.ProfileRequest;
import com.hirecraft.dto.AuthDtos.RegisterRequest;
import com.hirecraft.dto.AuthDtos.UserView;
import com.hirecraft.entity.UserEntity;
import com.hirecraft.exception.ApiException;
import com.hirecraft.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists.");
        }
        try {
            UserEntity user = userRepository.save(new UserEntity(
                    request.name().trim(), email, passwordEncoder.encode(request.password())));
            return response(user);
        } catch (DataIntegrityViolationException exception) {
            throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists.");
        }
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        UserEntity user = userRepository.findByEmail(request.email().trim().toLowerCase())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Email or password is incorrect."));
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Email or password is incorrect.");
        }
        return response(user);
    }

    @Transactional(readOnly = true)
    public UserView getProfile(String userId) {
        return view(findUser(userId));
    }

    @Transactional
    public UserView updateProfile(String userId, ProfileRequest request) {
        UserEntity user = findUser(userId);
        user.setName(request.name().trim());
        user.setHeadline(request.headline());
        return view(userRepository.save(user));
    }

    @Transactional(readOnly = true)
    public UserEntity findUser(String userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Account not found."));
    }

    private AuthResponse response(UserEntity user) {
        return new AuthResponse(jwtService.issue(user.getId()), view(user));
    }

    private UserView view(UserEntity user) {
        return new UserView(user.getId(), user.getName(), user.getEmail(), user.getHeadline());
    }
}
