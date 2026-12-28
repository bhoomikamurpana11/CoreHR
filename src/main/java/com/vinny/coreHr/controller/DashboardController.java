package com.vinny.coreHr.controller;

import com.vinny.coreHr.service.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api")
public class DashboardController {
    private final AuthService auth;
    private final DashboardService service;
    public DashboardController(AuthService auth,DashboardService service){this.auth=auth;this.service=service;}
    @GetMapping("/dashboard") public Map<String,Object> dashboard(Authentication a){return service.dashboard(auth.current(a,false));}
    @GetMapping("/notifications") public List<Map<String,Object>> notifications(Authentication a){return service.notifications(auth.current(a,false));}
    @PatchMapping("/notifications/{id}/read") public void read(Authentication a,@PathVariable int id){service.read(auth.current(a,false),id);}
    @GetMapping("/audit") public List<Map<String,Object>> audit(Authentication a){return service.audit(auth.current(a,false));}
}
