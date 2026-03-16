package com.taskmanager.service;

import com.taskmanager.api.model.AuthResponse;
import com.taskmanager.api.model.LoginRequest;
import com.taskmanager.api.model.RegisterRequest;

public interface AuthService {

    AuthResponse register(RegisterRequest request);

    AuthResponse login(LoginRequest request);
}
