package com.stageflow.dto;

import com.stageflow.entity.Role;

public record AuthResponse(String token, Role role, Long id, String email) { }