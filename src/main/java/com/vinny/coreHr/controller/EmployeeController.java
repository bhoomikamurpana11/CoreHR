package com.vinny.coreHr.controller;

import com.vinny.coreHr.dto.*;
import com.vinny.coreHr.service.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.*;
import java.io.IOException;

@RestController
@RequestMapping("/api/employees")
public class EmployeeController {
    private final AuthService auth;
    private final EmployeeService employees;
    private final BulkEmployeeService bulk;
    public EmployeeController(AuthService auth,EmployeeService employees,BulkEmployeeService bulk){this.auth=auth;this.employees=employees;this.bulk=bulk;}
    @GetMapping public List<EmployeeResponseDTO> list(Authentication a,@RequestParam(required=false) String search,@RequestParam(required=false) String department,@RequestParam(required=false) String designation,@RequestParam(required=false) String role){
        return employees.list(auth.current(a,false),search,department,designation,role);
    }
    @GetMapping("/{id}") public EmployeeResponseDTO profile(Authentication a,@PathVariable int id){return employees.profile(auth.current(a,false),id);}
    @GetMapping("/hierarchy") public List<EmployeeResponseDTO> hierarchy(Authentication a){return employees.hierarchy(auth.current(a,false));}
    @PostMapping public EmployeeResponseDTO create(Authentication a,@RequestBody EmployeeRequestDTO dto){return employees.create(auth.current(a,false),dto);}
    @PutMapping("/{id}") public EmployeeResponseDTO update(Authentication a,@PathVariable int id,@RequestBody EmployeeRequestDTO dto){return employees.update(auth.current(a,false),id,dto);}
    @PatchMapping("/{id}/active") public EmployeeResponseDTO active(Authentication a,@PathVariable int id,@RequestParam boolean active){return employees.setActive(auth.current(a,false),id,active);}
    @PostMapping("/{id}/reissue-credentials") public Map<String,String> reissue(Authentication a,@PathVariable int id){employees.reissueCredentials(auth.current(a,false),id);return Map.of("body","New temporary credentials emailed.");}
    @PostMapping("/bulk-upload") public BulkUploadResponseDTO upload(Authentication a,@RequestParam("file") MultipartFile file)throws IOException{return bulk.upload(auth.current(a,false),file);}
}
