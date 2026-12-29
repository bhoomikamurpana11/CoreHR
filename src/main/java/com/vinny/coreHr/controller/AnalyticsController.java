package com.vinny.coreHr.controller;
import com.vinny.coreHr.service.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.Map;
@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {
    private final AuthService auth;
    private final AnalyticsService service;
    public AnalyticsController(AuthService auth,AnalyticsService service){this.auth=auth;this.service=service;}
    @GetMapping public Map<String,Object> analytics(Authentication a,
        @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required=false) String department){
        return service.analytics(auth.current(a,false),from,to,department);
    }
}
