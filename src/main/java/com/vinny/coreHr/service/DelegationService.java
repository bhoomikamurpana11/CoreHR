package com.vinny.coreHr.service;

import com.vinny.coreHr.dto.DelegationRequestDTO;
import com.vinny.coreHr.dto.EmployeeResponseDTO;
import com.vinny.coreHr.model.*;
import com.vinny.coreHr.repository.*;
import com.vinny.coreHr.exceptions.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;

@Service
public class DelegationService {
    private final DelegationRepository repository;
    private final EmployeeRepository employeeRepository;
    private final EmployeeService employees;
    private final ActivityService activity;
    public DelegationService(DelegationRepository repository,EmployeeRepository employeeRepository,EmployeeService employees,ActivityService activity){
        this.repository=repository;this.employeeRepository=employeeRepository;this.employees=employees;this.activity=activity;
    }
    private void requireManager(Employee actor){
        if(!AuthService.admin(actor)&&!"MANAGER".equals(actor.getRole()))throw new ApiException(403,"Manager access required.");
    }
    public List<Map<String,Object>> candidates(Employee actor){
        requireManager(actor);
        List<Map<String,Object>> result=new ArrayList<>();
        for(Employee e:employeeRepository.list(actor.getCompanyId(),null,null,null,null,"MANAGER"))
            if(e.getId()!=actor.getId()&&e.isActive()&&!e.isPasswordResetPending())result.add(Map.of("id",e.getId(),"name",e.getName(),"department",e.getDepartment(),"designation",e.getDesignation()));
        return result;
    }
    public List<ApprovalDelegation> list(Employee actor){
        requireManager(actor);LocalDateTime now=LocalDateTime.now();
        List<ApprovalDelegation> list=repository.list(actor.getCompanyId(),AuthService.admin(actor)?null:actor.getId());
        for(ApprovalDelegation d:list)d.setStatus(d.isRevoked()?"REVOKED":!now.isBefore(d.getEndsAt())?"EXPIRED":now.isBefore(d.getStartsAt())?"SCHEDULED":"ACTIVE");
        return list;
    }
    @Transactional
    public ApprovalDelegation create(Employee actor,DelegationRequestDTO dto){
        actor=employees.lockAndCheck(actor);requireManager(actor);
        if(dto.getDelegateId()==null||dto.getDelegateId()==actor.getId())throw new IllegalArgumentException("Select another manager.");
        Employee delegate=employees.get(actor.getCompanyId(),dto.getDelegateId());
        if(!"MANAGER".equals(delegate.getRole())||!delegate.isActive()||delegate.isPasswordResetPending())throw new IllegalArgumentException("Delegate must be an active, activated manager in this company.");
        String type=AuthService.required(dto.getApprovalType(),20,"Approval type").toUpperCase(Locale.ROOT);
        if(!List.of("LEAVE","EXPENSE","BOTH").contains(type))throw new IllegalArgumentException("Invalid approval type.");
        dto.setApprovalType(type);
        LocalDateTime now=LocalDateTime.now();
        if(dto.getStartsAt()==null||dto.getEndsAt()==null||!dto.getEndsAt().isAfter(dto.getStartsAt())
            ||!dto.getEndsAt().isAfter(now)||dto.getEndsAt().isAfter(dto.getStartsAt().plusDays(90)))
            throw new IllegalArgumentException("Choose a valid interval of up to 90 days, ending in the future.");
        if(repository.overlapping(actor.getCompanyId(),actor.getId(),delegate.getId(),dto))throw new ApiException(409,"Conflicting delegation or delegation chain for this period and type.");
        int id=repository.create(actor.getCompanyId(),actor.getId(),dto);
        activity.audit(actor,"APPROVAL_DELEGATED","DELEGATION",id,null,type+" to employee "+delegate.getId()+" until "+dto.getEndsAt());
        activity.notify(delegate,actor.getName()+" delegated "+type+" approvals from "+dto.getStartsAt()+" to "+dto.getEndsAt()+".",true);
        activity.notify(actor,"Delegation scheduled for "+delegate.getName()+".",false);
        return repository.find(actor.getCompanyId(),id);
    }
    @Transactional
    public void revoke(Employee actor,int id){
        actor=employees.lockAndCheck(actor);requireManager(actor);
        ApprovalDelegation delegation=repository.find(actor.getCompanyId(),id);
        if(delegation==null)throw new ApiException(404,"Delegation not found.");
        if(actor.getId()!=delegation.getDelegatorId()&&!AuthService.admin(actor))throw new ApiException(403,"Only the delegator or HR may revoke this delegation.");
        if(!repository.revoke(actor.getCompanyId(),id))throw new ApiException(409,"Delegation already revoked.");
        activity.audit(actor,"DELEGATION_REVOKED","DELEGATION",id,"ACTIVE/SCHEDULED","REVOKED");
        activity.notify(employees.get(actor.getCompanyId(),delegation.getDelegateId()),"Approval delegation #"+id+" has been revoked.",true);
    }
    // No chaining: delegate handles only the original manager's assigned reports.
    // Never route a request to its own employee.
    public Integer effectiveApprover(Employee owner,String type){
        Integer managerId=owner.getManagerId();
        if(managerId==null)return null;
        Employee manager=employeeRepository.findById(owner.getCompanyId(),managerId);
        if(manager==null||!manager.isActive()||manager.isPasswordResetPending()||"EMPLOYEE".equals(manager.getRole()))return managerId;
        Integer delegate=repository.delegateFor(owner.getCompanyId(),managerId,type,LocalDateTime.now());
        return delegate==null||delegate==owner.getId()?managerId:delegate;
    }
    public List<Integer> delegators(Employee actor,String type){
        if(!"MANAGER".equals(actor.getRole()))return List.of();
        return repository.delegatorsFor(actor.getCompanyId(),actor.getId(),type,LocalDateTime.now());
    }
}
