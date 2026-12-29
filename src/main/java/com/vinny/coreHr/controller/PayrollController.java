package com.vinny.coreHr.controller;
import com.vinny.coreHr.dto.*;
import com.vinny.coreHr.model.SalaryConfig;
import com.vinny.coreHr.service.*;
import org.springframework.security.core.Authentication;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.io.IOException;
import java.util.*;

@RestController
@RequestMapping("/api/payroll")
public class PayrollController {
    private final AuthService auth;
    private final PayrollService service;
    public PayrollController(AuthService auth,PayrollService service){this.auth=auth;this.service=service;}
    @GetMapping("/salaries") public List<SalaryConfig> salaries(Authentication a){return service.salaries(auth.current(a,false));}
    @PutMapping("/salaries/{id}") public SalaryConfig salary(Authentication a,@PathVariable int id,@RequestBody SalaryRequestDTO dto){return service.configure(auth.current(a,false),id,dto);}
    @GetMapping("/preview") public Map<String,Object> preview(Authentication a,@RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate month){return service.preview(auth.current(a,false),month);}
    @PostMapping("/finalise") public Map<String,Object> finalise(Authentication a,@RequestBody PayrollRequestDTO dto)throws IOException{return service.finalise(auth.current(a,false),dto.getMonth(),dto.getPreviewToken());}
    @PostMapping("/pay") public void pay(Authentication a,@RequestBody PayrollRequestDTO dto){service.markPaid(auth.current(a,false),dto.getMonth(),dto.getPaymentReference());}
    @GetMapping("/runs") public List<Map<String,Object>> runs(Authentication a){return service.runs(auth.current(a,false));}
    @GetMapping("/runs/{id}") public List<Map<String,Object>> records(Authentication a,@PathVariable int id){return service.records(auth.current(a,false),id);}
    @GetMapping("/me") public List<Map<String,Object>> own(Authentication a){return service.own(auth.current(a,false));}
}
