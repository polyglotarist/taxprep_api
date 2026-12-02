package com.taxprep.api.service;

import com.taxprep.api.dto.request.LoginRequest;
import com.taxprep.api.dto.response.LoginResponse;

public interface AuthService {

    LoginResponse login(LoginRequest request);
}
