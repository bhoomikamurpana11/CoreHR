package com.vinny.coreHr.controller;
import com.vinny.coreHr.dto.*;
import com.vinny.coreHr.service.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestController
@RequestMapping("/api/hr-assistant")
public class HRAssistantController {
    private final AuthService auth;
    private final HRAssistantService service;
    public HRAssistantController(AuthService auth,HRAssistantService service){this.auth=auth;this.service=service;}
    @GetMapping("/config") public Map<String,Boolean> config(Authentication a){auth.current(a,false);return Map.of("aiEnabled",service.enabled());}
    @GetMapping("/policies") public HRPolicyDTO policies(Authentication a){return service.policy(auth.current(a,false));}
    @PutMapping("/policies") public void update(Authentication a,@RequestBody HRPolicyDTO dto){service.updatePolicy(auth.current(a,false),dto);}
    @PostMapping("/ask") public Map<String,Object> ask(Authentication a,@RequestBody ChatRequestDTO dto){return service.ask(auth.current(a,false),dto);}
}
