package com.vinny.coreHr.controller;

import com.vinny.coreHr.dto.*;
import com.vinny.coreHr.service.AuthService;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;
    public AuthController(AuthService auth){this.auth=auth;}
    @GetMapping("/csrf") public Map<String,String> csrf(CsrfToken token){return Map.of("token",token.getToken(),"headerName",token.getHeaderName());}
    @PostMapping("/register") public Map<String,String> register(@RequestBody CompanyLoginDTO request){auth.registerRequest(request);return Map.of("body","Registered successfully");}
    @GetMapping("/me") public EmployeeResponseDTO me(Authentication authentication){return new EmployeeResponseDTO(auth.current(authentication,true));}
    @PostMapping("/reset-password") public Map<String,String> reset(Authentication authentication,@RequestBody Map<String,String> request){
        auth.reset(auth.current(authentication,true),request.get("currentPassword"),request.get("newPassword"));return Map.of("body","Password changed. Sign in again.");
    }
    @PostMapping("/reset-reminder") public Map<String,String> reminder(Authentication authentication){auth.remind(authentication);return Map.of("body","Reminder sent.");}
}
