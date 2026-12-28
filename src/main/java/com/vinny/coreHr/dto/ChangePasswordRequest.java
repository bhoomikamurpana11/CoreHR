package com.vinny.coreHr.dto;

// Deliberately no companyId, email or username: identity comes from Authentication.
public record ChangePasswordRequest(String currentPassword, String newPassword) {}
