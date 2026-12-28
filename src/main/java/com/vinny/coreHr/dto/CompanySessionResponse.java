package com.vinny.coreHr.dto;

import com.vinny.coreHr.model.CompanyAccount;

public record CompanySessionResponse(int companyId, String companyName, String email,
                                     String role, boolean passwordChangeRecommended) {
    public static CompanySessionResponse from(CompanyAccount account) {
        return new CompanySessionResponse(account.id(), account.name(), account.email(),
                "SUPER_ADMIN", account.passwordChangeRecommended());
    }
}
