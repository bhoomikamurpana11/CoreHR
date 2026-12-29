package com.vinny.coreHr.controller;
import com.vinny.coreHr.dto.LifecycleRequestDTO;
import com.vinny.coreHr.model.StoredFile;
import com.vinny.coreHr.service.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.*;
import java.util.*;
import java.io.IOException;

@RestController
@RequestMapping("/api/lifecycle")
public class LifecycleController {
    private final AuthService auth;
    private final LifecycleService service;
    public LifecycleController(AuthService auth,LifecycleService service){this.auth=auth;this.service=service;}
    @GetMapping public List<Map<String,Object>> list(Authentication a){return service.list(auth.current(a,false));}
    @GetMapping("/me") public Map<String,Object> me(Authentication a){var actor=auth.current(a,false);return service.detail(actor,actor.getId());}
    @GetMapping("/{id}") public Map<String,Object> detail(Authentication a,@PathVariable int id){return service.detail(auth.current(a,false),id);}
    @PostMapping("/{id}/offboard") public void offboard(Authentication a,@PathVariable int id,@RequestBody LifecycleRequestDTO dto){service.startOffboarding(auth.current(a,false),id,dto);}
    @PostMapping("/{id}/tasks/{taskId}/submit") public void submit(Authentication a,@PathVariable int id,@PathVariable int taskId,@RequestParam(defaultValue="") String comments,@RequestParam(required=false) MultipartFile file)throws IOException{
        service.submit(auth.current(a,false),id,taskId,comments,file);
    }
    @PostMapping("/{id}/tasks/{taskId}/decision") public void decide(Authentication a,@PathVariable int id,@PathVariable int taskId,@RequestBody LifecycleRequestDTO dto){service.decide(auth.current(a,false),id,taskId,dto);}
    @GetMapping("/{id}/tasks/{taskId}/document") public ResponseEntity<byte[]> download(Authentication a,@PathVariable int id,@PathVariable int taskId){
        StoredFile f=service.document(auth.current(a,false),id,taskId);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(f.getType())).header("Content-Disposition",ContentDisposition.attachment().filename(f.getName()).build().toString()).header("X-Content-Type-Options","nosniff").cacheControl(CacheControl.noStore()).body(f.getData());
    }
}
