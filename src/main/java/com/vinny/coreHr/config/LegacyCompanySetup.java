package com.vinny.coreHr.config;

import com.vinny.coreHr.service.AuthService;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;

// For a company registered in the original version (which stored no credentials).
@Configuration
public class LegacyCompanySetup {
    @Bean
    public ApplicationRunner bootstrapCompany(
        AuthService auth,@Value("${COREHR_BOOTSTRAP_EMAIL:}") String email) {
        return args -> {
            if(!email.isBlank())auth.bootstrapExistingCompany(email);
        };
    }
}
