package com.vinny.coreHr.controller;
import com.vinny.coreHr.dto.*;
import com.vinny.coreHr.model.ApprovalDelegation;
import com.vinny.coreHr.service.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;
import java.util.*;
@RestController
@RequestMapping("/api/delegations")
public class DelegationController {
    private final AuthService auth;
    private final DelegationService service;
    public DelegationController(AuthService auth,DelegationService service){this.auth=auth;this.service=service;}
    @GetMapping public List<ApprovalDelegation> list(Authentication a){return service.list(auth.current(a,false));}
    @GetMapping("/candidates") public List<Map<String,Object>> candidates(Authentication a){return service.candidates(auth.current(a,false));}
    @PostMapping public ApprovalDelegation create(Authentication a,@RequestBody DelegationRequestDTO dto){return service.create(auth.current(a,false),dto);}
    @PostMapping("/{id}/revoke") public void revoke(Authentication a,@PathVariable int id){service.revoke(auth.current(a,false),id);}
}
