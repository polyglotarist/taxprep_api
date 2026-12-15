package com.taxprep.api.controller;

import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.http.HttpStatus;
import com.taxprep.api.dto.request.SignUpRequest;
import com.taxprep.api.service.SignUpService;
import com.taxprep.api.dto.request.LoginRequest;
import com.taxprep.api.dto.response.LoginResponse;
import com.taxprep.api.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication")
public class AuthController {

    private final AuthService authService;
    private final SignUpService signUpService;

    @PostMapping("/sign-up")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create my own client account and receive a JWT", security = {})
    public LoginResponse signUp(@Valid @RequestBody SignUpRequest request) {
        return signUpService.signUp(request);
    }

    @PostMapping("/login")
    @Operation(summary = "Log in and receive a JWT", security = {})
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }
}