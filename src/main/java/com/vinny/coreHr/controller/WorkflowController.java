package com.vinny.coreHr.controller;
import com.vinny.coreHr.dto.*;
import com.vinny.coreHr.model.*;
import com.vinny.coreHr.service.*;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api")
public class WorkflowController {
    private final AuthService auth;
    private final WorkflowService service;
    public WorkflowController(AuthService auth,WorkflowService service){this.auth=auth;this.service=service;}
    @GetMapping("/leaves/balance") public Map<String,Object> balance(Authentication a){return service.balances(auth.current(a,false));}
    @GetMapping("/leaves") public List<LeaveRequest> leaves(Authentication a,@RequestParam(defaultValue="false") boolean own){return service.leaves(auth.current(a,false),own);}
    @PostMapping("/leaves") public LeaveRequest apply(Authentication a,@RequestBody LeaveRequestDTO dto){return service.apply(auth.current(a,false),dto);}
    @PostMapping("/leaves/{id}/decision") public LeaveRequest decideLeave(Authentication a,@PathVariable int id,@RequestBody DecisionDTO dto){return service.decideLeave(auth.current(a,false),id,dto);}
    @GetMapping("/expenses") public List<ExpenseClaim> expenses(Authentication a,@RequestParam(defaultValue="false") boolean own){return service.expenses(auth.current(a,false),own);}
    @PostMapping("/expenses") public ExpenseClaim submit(Authentication a,@ModelAttribute ExpenseRequestDTO dto,@RequestParam(value="receipt",required=false) MultipartFile receipt)throws IOException{return service.submitExpense(auth.current(a,false),dto,receipt);}
    @PostMapping("/expenses/{id}/decision") public ExpenseClaim decideExpense(Authentication a,@PathVariable int id,@RequestBody DecisionDTO dto){return service.decideExpense(auth.current(a,false),id,dto);}
    @GetMapping("/history/{type}/{id}") public List<Map<String,Object>> history(Authentication a,@PathVariable String type,@PathVariable int id){return service.history(auth.current(a,false),type.toUpperCase(Locale.ROOT),id);}
    @GetMapping("/expenses/{id}/receipt") public ResponseEntity<byte[]> receipt(Authentication a,@PathVariable int id){return download(service.receipt(auth.current(a,false),id));}
    @GetMapping("/payslips") public List<Map<String,Object>> payslips(Authentication a){return service.payslips(auth.current(a,false));}
    @GetMapping("/payslips/{id}/file") public ResponseEntity<byte[]> payslip(Authentication a,@PathVariable int id){return download(service.payslip(auth.current(a,false),id));}
    @PostMapping("/payslips") public Map<String,String> publish(Authentication a,@RequestParam int employeeId,@RequestParam @org.springframework.format.annotation.DateTimeFormat(iso=org.springframework.format.annotation.DateTimeFormat.ISO.DATE) LocalDate month,@RequestParam MultipartFile file)throws IOException{
        service.publishPayslip(auth.current(a,false),employeeId,month,file);return Map.of("body","Payslip published.");
    }
    private ResponseEntity<byte[]> download(StoredFile f){
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(f.getType()))
            .header("Content-Disposition",ContentDisposition.attachment().filename(f.getName()).build().toString())
            .header("X-Content-Type-Options","nosniff").cacheControl(CacheControl.noStore()).body(f.getData());
    }
}
