package com.taxprep.api.service;

import com.taxprep.api.dto.request.SignUpRequest;
import com.taxprep.api.dto.response.LoginResponse;

public interface SignUpService {
    /** Creates the client and their portal login, and signs them in. */
    LoginResponse signUp(SignUpRequest request);
}
