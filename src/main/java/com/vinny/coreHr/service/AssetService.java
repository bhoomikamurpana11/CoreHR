package com.vinny.coreHr.service;

import com.vinny.coreHr.dto.AssetRequestDTO;
import com.vinny.coreHr.exceptions.ApiException;
import com.vinny.coreHr.model.*;
import com.vinny.coreHr.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
public class AssetService {
    private final AssetRepository repository;
    private final LifecycleRepository lifecycle;
    private final EmployeeService employees;
    private final ActivityService activity;
    public AssetService(AssetRepository repository,LifecycleRepository lifecycle,EmployeeService employees,ActivityService activity){
        this.repository=repository;this.lifecycle=lifecycle;this.employees=employees;this.activity=activity;
    }
    public List<Asset> list(Employee actor){
        return repository.list(actor.getCompanyId(),AuthService.admin(actor)?null:actor.getId());
    }
    private Asset get(Employee actor,int id){
        Asset a=repository.find(actor.getCompanyId(),id);
        if(a==null)throw new ApiException(404,"Asset not found.");
        return a;
    }
    public List<Map<String,Object>> history(Employee actor,int id){
        AuthService.requireAdmin(actor);get(actor,id);return repository.history(actor.getCompanyId(),id);
    }
    private void validate(AssetRequestDTO dto){
        dto.setAssetTag(AuthService.required(dto.getAssetTag(),100,"Asset tag").toUpperCase(Locale.ROOT));
        dto.setAssetType(AuthService.required(dto.getAssetType(),50,"Asset type"));
        dto.setAssetName(AuthService.required(dto.getAssetName(),150,"Asset name"));
        dto.setConditionNote(AuthService.required(dto.getConditionNote(),255,"Condition"));
    }
    @Transactional
    public Asset create(Employee actor,AssetRequestDTO dto){
        actor=employees.lockAndCheck(actor);AuthService.requireAdmin(actor);validate(dto);
        int id=repository.create(actor.getCompanyId(),dto);
        repository.history(id,null,actor.getId(),"CREATED",dto.getConditionNote());
        activity.audit(actor,"ASSET_CREATED","ASSET",id,null,dto.getAssetTag());
        return get(actor,id);
    }
    @Transactional
    public Asset update(Employee actor,int id,AssetRequestDTO dto){
        actor=employees.lockAndCheck(actor);AuthService.requireAdmin(actor);validate(dto);
        Asset old=get(actor,id);
        if(old.getEmployeeId()!=null){
            if(!"ASSIGNED".equals(dto.getStatus()))throw new ApiException(409,"Return the asset before changing its status.");
        }else if(!List.of("AVAILABLE","MAINTENANCE","RETIRED").contains(dto.getStatus()))throw new IllegalArgumentException("Invalid asset status.");
        repository.update(actor.getCompanyId(),id,dto);
        repository.history(id,old.getEmployeeId(),actor.getId(),"UPDATED",dto.getConditionNote());
        activity.audit(actor,"ASSET_UPDATED","ASSET",id,old.getAssetTag()+" / "+old.getStatus(),dto.getAssetTag()+" / "+dto.getStatus());
        return get(actor,id);
    }
    @Transactional
    public Asset assign(Employee actor,int id,AssetRequestDTO dto){
        actor=employees.lockAndCheck(actor);AuthService.requireAdmin(actor);get(actor,id);
        if(dto.getEmployeeId()==null)throw new IllegalArgumentException("Select employee.");
        Employee owner=employees.get(actor.getCompanyId(),dto.getEmployeeId());
        String state=lifecycle.state(owner.getId());
        if(!owner.isActive()||List.of("OFFBOARDING","OFFBOARDED").contains(state))throw new ApiException(409,"Cannot assign an asset to an exiting or inactive employee.");
        String condition=AuthService.required(dto.getConditionNote(),255,"Condition");
        if(!repository.assign(actor.getCompanyId(),id,owner.getId(),condition))throw new ApiException(409,"Asset is not available.");
        repository.history(id,owner.getId(),actor.getId(),"ASSIGNED",condition);
        activity.audit(actor,"ASSET_ASSIGNED","ASSET",id,"AVAILABLE","Employee "+owner.getId());
        activity.notify(owner,"You have been assigned asset #"+id+".",true);
        return get(actor,id);
    }
    @Transactional
    public Asset returnAsset(Employee actor,int id,AssetRequestDTO dto){
        actor=employees.lockAndCheck(actor);AuthService.requireAdmin(actor);Asset asset=get(actor,id);
        String condition=AuthService.required(dto.getConditionNote(),255,"Condition");
        if(!List.of("AVAILABLE","MAINTENANCE","RETIRED").contains(dto.getStatus()))throw new IllegalArgumentException("Choose a return status.");
        if(!repository.returnAsset(actor.getCompanyId(),id,condition,dto.getStatus()))throw new ApiException(409,"Asset is not assigned.");
        repository.history(id,asset.getEmployeeId(),actor.getId(),"RETURNED",condition);
        activity.audit(actor,"ASSET_RETURNED","ASSET",id,"Employee "+asset.getEmployeeId(),dto.getStatus());
        Employee owner=employees.get(actor.getCompanyId(),asset.getEmployeeId());
        activity.notify(owner,"Return of asset "+asset.getAssetTag()+" recorded.",true);
        return get(actor,id);
    }
}
