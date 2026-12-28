package com.vinny.coreHr.config;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CorsConfigTest {
    static class TestRegistry extends CorsRegistry {
        Map<String, CorsConfiguration> mappings() {
            return getCorsConfigurations();
        }
    }

    @Test
    void allowsRegistrationPreflightFromConfiguredFrontendOnly() {
        TestRegistry registry = new TestRegistry();
        new CorsConfig("http://localhost:5173, http://127.0.0.1:5173").addCorsMappings(registry);
        CorsConfiguration cors = registry.mappings().get("/api/**");

        assertNotNull(cors);
        assertEquals("http://localhost:5173", cors.checkOrigin("http://localhost:5173"));
        assertEquals("http://127.0.0.1:5173", cors.checkOrigin("http://127.0.0.1:5173"));
        assertNull(cors.checkOrigin("https://untrusted.example"));
        assertTrue(cors.checkHttpMethod(HttpMethod.POST).contains(HttpMethod.POST));
        assertTrue(cors.checkHttpMethod(HttpMethod.OPTIONS).contains(HttpMethod.OPTIONS));
        assertNotNull(cors.checkHeaders(List.of("content-type")));
        assertEquals(Boolean.TRUE, cors.getAllowCredentials());
    }
}
