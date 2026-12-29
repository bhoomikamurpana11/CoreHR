package com.vinny.coreHr.controller;
import com.vinny.coreHr.dto.AssetRequestDTO;
import com.vinny.coreHr.model.Asset;
import com.vinny.coreHr.service.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@RestController
@RequestMapping("/api/assets")
public class AssetController {
    private final AuthService auth;
    private final AssetService service;
    public AssetController(AuthService auth,AssetService service){this.auth=auth;this.service=service;}
    @GetMapping public List<Asset> list(Authentication a){return service.list(auth.current(a,false));}
    @PostMapping public Asset create(Authentication a,@RequestBody AssetRequestDTO dto){return service.create(auth.current(a,false),dto);}
    @PutMapping("/{id}") public Asset update(Authentication a,@PathVariable int id,@RequestBody AssetRequestDTO dto){return service.update(auth.current(a,false),id,dto);}
    @PostMapping("/{id}/assign") public Asset assign(Authentication a,@PathVariable int id,@RequestBody AssetRequestDTO dto){return service.assign(auth.current(a,false),id,dto);}
    @PostMapping("/{id}/return") public Asset returnAsset(Authentication a,@PathVariable int id,@RequestBody AssetRequestDTO dto){return service.returnAsset(auth.current(a,false),id,dto);}
    @GetMapping("/{id}/history") public List<Map<String,Object>> history(Authentication a,@PathVariable int id){return service.history(auth.current(a,false),id);}
}
