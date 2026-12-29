package com.vinny.coreHr.service;

import com.vinny.coreHr.dto.*;
import com.vinny.coreHr.exceptions.ApiException;
import com.vinny.coreHr.model.Employee;
import com.vinny.coreHr.repository.EmployeeRepository;
import com.vinny.coreHr.repository.LifecycleRepository;
import com.vinny.coreHr.repository.DelegationRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
public class EmployeeService {
    private final EmployeeRepository repository;
    private final EmailService email;
    private final PasswordEncoder encoder;
    private final ActivityService activity;
    private final LifecycleRepository lifecycle;
    private final DelegationRepository delegations;
    public EmployeeService(EmployeeRepository repository,EmailService email,PasswordEncoder encoder,ActivityService activity,LifecycleRepository lifecycle,DelegationRepository delegations){
        this.repository=repository;this.email=email;this.encoder=encoder;this.activity=activity;this.lifecycle=lifecycle;this.delegations=delegations;
    }
    public Employee get(int companyId,int id){
        Employee e=repository.findById(companyId,id);
        if(e==null)throw new ApiException(404,"Employee not found.");
        return e;
    }
    // Serialize dependent writes for this company: simple locking for a small HR system.
    public Employee lockAndCheck(Employee actor){
        repository.lockCompany(actor.getCompanyId());
        Employee fresh=get(actor.getCompanyId(),actor.getId());
        if(!fresh.isActive()||fresh.isPasswordResetPending()||fresh.getAuthVersion()!=actor.getAuthVersion())
            throw new ApiException(401,"Session expired. Sign in again.");
        return fresh;
    }
    public List<EmployeeResponseDTO> list(Employee actor,String search,String dept,String designation,String role){
        Integer managerId=null;
        if(!AuthService.admin(actor)){
            if(!"MANAGER".equals(actor.getRole()))throw new ApiException(403,"Employee directory requires manager or HR access.");
            managerId=actor.getId();
        }
        List<EmployeeResponseDTO> result=new ArrayList<>();
        for(Employee e:repository.list(actor.getCompanyId(),managerId,search,dept,designation,role))result.add(new EmployeeResponseDTO(e));
        return result;
    }
    public EmployeeResponseDTO profile(Employee actor,int id){
        Employee e=get(actor.getCompanyId(),id);
        if(id!=actor.getId()&&!AuthService.admin(actor)&&!("MANAGER".equals(actor.getRole())&&Objects.equals(e.getManagerId(),actor.getId())))
            throw new ApiException(403,"You cannot view this profile.");
        return new EmployeeResponseDTO(e);
    }
    public List<EmployeeResponseDTO> hierarchy(Employee actor){
        AuthService.requireAdmin(actor);
        return list(actor,null,null,null,null);
    }
    private void validate(Employee actor,EmployeeRequestDTO request,Integer targetId){
        request.setName(AuthService.required(request.getName(),255,"Name"));
        request.setEmail(AuthService.validEmail(request.getEmail()));
        request.setDepartment(AuthService.required(request.getDepartment(),100,"Department"));
        request.setDesignation(AuthService.required(request.getDesignation(),100,"Designation"));
        if(targetId!=null && "SUPER_ADMIN".equals(get(actor.getCompanyId(),targetId).getRole()) && (request.getPhone()==null||request.getPhone().isBlank())) request.setPhone("");
        else request.setPhone(AuthService.required(request.getPhone(),30,"Phone"));
        request.setRole(AuthService.required(request.getRole(),30,"Role").toUpperCase(Locale.ROOT));
        if(!List.of("SUPER_ADMIN","HR","MANAGER","EMPLOYEE").contains(request.getRole()))throw new IllegalArgumentException("Invalid role.");
        Employee duplicate=repository.findByEmail(request.getEmail());
        if(duplicate!=null&&!Objects.equals(duplicate.getId(),targetId))throw new ApiException(409,"Employee email already exists.");
        Integer managerId=request.getManagerId();
        if(managerId!=null){
            Employee manager=get(actor.getCompanyId(),managerId);
            if(!manager.isActive()||"EMPLOYEE".equals(manager.getRole()))throw new IllegalArgumentException("Select an active manager, HR or Super Admin.");
            Set<Integer> seen=new HashSet<>();
            while(managerId!=null){
                if(Objects.equals(managerId,targetId)||!seen.add(managerId))throw new IllegalArgumentException("Circular reporting relationship is not allowed.");
                managerId=get(actor.getCompanyId(),managerId).getManagerId();
            }
        }
    }
    private void allowedRole(Employee actor,String role){
        if("SUPER_ADMIN".equals(role)||("HR".equals(role)&&!"SUPER_ADMIN".equals(actor.getRole())))
            throw new ApiException(403,"You cannot assign or modify this role.");
    }
    @Transactional
    public EmployeeResponseDTO create(Employee actor,EmployeeRequestDTO request){
        actor=lockAndCheck(actor);AuthService.requireAdmin(actor);
        validate(actor,request,null);allowedRole(actor,request.getRole());
        String temporary=email.generatePassword();
        int id=repository.create(actor.getCompanyId(),request,repository.roleId(request.getRole()),encoder.encode(temporary));
        lifecycle.initialize(actor.getCompanyId(),id,false);
        Employee e=get(actor.getCompanyId(),id);
        activity.audit(actor,"EMPLOYEE_CREATED","EMPLOYEE",id,null,snapshot(e));
        activity.audit(actor,"ONBOARDING_CREATED","LIFECYCLE",id,null,"ONBOARDING; four tasks created");
        activity.notify(e,"Your onboarding checklist is ready.",false);
        activity.notify(e,"Account created. Reset your temporary password to activate.",false);
        // If SMTP fails this row rolls back, including audit and leave balance.
        email.sendMail(e.getEmail(),temporary);
        return new EmployeeResponseDTO(e);
    }
    @Transactional
    public EmployeeResponseDTO update(Employee actor,int id,EmployeeRequestDTO request){
        actor=lockAndCheck(actor);AuthService.requireAdmin(actor);
        Employee old=get(actor.getCompanyId(),id);
        validate(actor,request,id);
        if("SUPER_ADMIN".equals(old.getRole())){
            if(actor.getId()!=id||!"SUPER_ADMIN".equals(request.getRole())||request.getManagerId()!=null)
                throw new ApiException(403,"Super Admin role and reporting line cannot be modified.");
        } else {allowedRole(actor,old.getRole());allowedRole(actor,request.getRole());}
        if(actor.getId()==id&&!old.getRole().equals(request.getRole()))throw new ApiException(403,"You cannot change your own role.");
        // The login address is intentionally immutable: changing it requires a separate verified flow.
        if(!old.getEmail().equals(request.getEmail()))throw new IllegalArgumentException("Login email cannot be changed here.");
        if("EMPLOYEE".equals(request.getRole())&&!repository.list(actor.getCompanyId(),id,null,null,null,null).isEmpty())
            throw new IllegalArgumentException("Reassign direct reports before changing this role.");
        repository.update(actor.getCompanyId(),id,request,repository.roleId(request.getRole()));
        if(!old.getRole().equals(request.getRole()))delegations.preventOffboardedDelegations(actor.getCompanyId(),id);
        Employee updated=get(actor.getCompanyId(),id);
        activity.audit(actor,"EMPLOYEE_UPDATED","EMPLOYEE",id,snapshot(old),snapshot(updated));
        if(!Objects.equals(old.getManagerId(),updated.getManagerId()))activity.audit(actor,"MANAGER_CHANGED","EMPLOYEE",id,String.valueOf(old.getManagerId()),String.valueOf(updated.getManagerId()));
        return new EmployeeResponseDTO(updated);
    }
    @Transactional
    public EmployeeResponseDTO setActive(Employee actor,int id,boolean active){
        actor=lockAndCheck(actor);AuthService.requireAdmin(actor);
        Employee old=get(actor.getCompanyId(),id);allowedRole(actor,old.getRole());
        if(id==actor.getId())throw new ApiException(403,"You cannot deactivate your own account.");
        if(active&&"OFFBOARDED".equals(lifecycle.state(id)))throw new ApiException(409,"Offboarded employees cannot be reactivated. Historical records are retained.");
        if(!active&&!repository.list(actor.getCompanyId(),id,null,null,null,null).isEmpty())
            throw new IllegalArgumentException("Reassign direct reports before deactivation.");
        if(old.isActive()!=active){
            repository.setActive(actor.getCompanyId(),id,active);
            if(!active)delegations.preventOffboardedDelegations(actor.getCompanyId(),id);
            activity.audit(actor,active?"ACCOUNT_REACTIVATED":"ACCOUNT_DEACTIVATED","EMPLOYEE",id,String.valueOf(old.isActive()),String.valueOf(active));
            activity.notify(old,active?"Your account has been reactivated.":"Your account has been deactivated.",true);
        }
        return new EmployeeResponseDTO(get(actor.getCompanyId(),id));
    }
    @Transactional
    public void reissueCredentials(Employee actor,int id){
        actor=lockAndCheck(actor);
        AuthService.requireAdmin(actor);
        Employee target=get(actor.getCompanyId(),id);
        allowedRole(actor,target.getRole());
        if(!target.isActive()||!target.isPasswordResetPending())throw new ApiException(409,"Only active accounts awaiting activation can receive new temporary credentials.");
        String temporary=email.generatePassword();
        repository.reissuePassword(id,encoder.encode(temporary));
        activity.audit(actor,"TEMPORARY_CREDENTIALS_REISSUED","EMPLOYEE",id,null,"PASSWORD_RESET_PENDING");
        activity.notify(target,"New temporary credentials have been issued. Reset your password to activate.",false);
        email.sendMail(target.getEmail(),temporary);
    }
    private String snapshot(Employee e){
        return "name="+e.getName()+"; email="+e.getEmail()+"; phone="+e.getPhone()+"; department="+e.getDepartment()+"; designation="+e.getDesignation()+"; role="+e.getRole()+"; managerId="+e.getManagerId();
    }
}
