package com.vinny.coreHr.model;

/** Server-only database row. Never return this object as a response. */
public record CompanyAccount(
        int id, String name, String email, String passwordHash,
        boolean passwordChangeRecommended, long credentialVersion
) {}
