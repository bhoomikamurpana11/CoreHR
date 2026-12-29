package com.vinny.coreHr.service;

import com.vinny.coreHr.dto.LifecycleRequestDTO;
import com.vinny.coreHr.exceptions.ApiException;
import com.vinny.coreHr.model.*;
import com.vinny.coreHr.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import java.time.LocalDate;
import java.io.IOException;
import java.util.*;

@Service
public class LifecycleService {
    private final LifecycleRepository repository;
    private final EmployeeRepository employeeRepository;
    private final EmployeeService employees;
    private final AssetRepository assets;
    private final ActivityService activity;
    private final DelegationRepository delegations;
    public LifecycleService(LifecycleRepository repository,EmployeeRepository employeeRepository,EmployeeService employees,AssetRepository assets,ActivityService activity,DelegationRepository delegations){
        this.repository=repository;this.employeeRepository=employeeRepository;this.employees=employees;this.assets=assets;this.activity=activity;this.delegations=delegations;
    }
    public List<Map<String,Object>> list(Employee actor){AuthService.requireAdmin(actor);return repository.list(actor.getCompanyId());}
    private Employee authorized(Employee actor,int id){
        Employee target=employees.get(actor.getCompanyId(),id);
        if(actor.getId()!=id&&!AuthService.admin(actor))throw new ApiException(403,"You can only view your own checklist.");
        return target;
    }
    private void canModify(Employee actor,Employee target){
        AuthService.requireAdmin(actor);
        if(target.getId()==actor.getId()||"SUPER_ADMIN".equals(target.getRole())
            ||("HR".equals(target.getRole())&&!"SUPER_ADMIN".equals(actor.getRole())))
            throw new ApiException(403,"You cannot manage this employee's lifecycle.");
    }
    public Map<String,Object> detail(Employee actor,int id){
        authorized(actor,id);
        return Map.of("employee",repository.detail(actor.getCompanyId(),id),"tasks",repository.tasks(id));
    }
    @Transactional
    public void startOffboarding(Employee actor,int id,LifecycleRequestDTO dto){
        actor=employees.lockAndCheck(actor);Employee target=authorized(actor,id);canModify(actor,target);
        if(!"ACTIVE".equals(repository.state(id))&&!"ONBOARDING".equals(repository.state(id)))throw new ApiException(409,"Offboarding is already started or complete.");
        if(dto.getLastWorkingDay()==null)throw new IllegalArgumentException("Last working day is required.");
        String reason=AuthService.required(dto.getExitReason(),500,"Exit reason");
        String old=repository.state(id);
        repository.startOffboarding(id,dto.getLastWorkingDay(),reason);
        activity.audit(actor,"OFFBOARDING_STARTED","LIFECYCLE",id,old,"OFFBOARDING; last day "+dto.getLastWorkingDay());
        activity.notify(target,"Offboarding checklist started. Open My lifecycle.",true);
    }
    private LifecycleTask getTask(Employee actor,int employeeId,int taskId){
        authorized(actor,employeeId);
        LifecycleTask task=repository.task(employeeId,taskId);
        if(task==null)throw new ApiException(404,"Task not found.");
        return task;
    }
    private void requireOpen(LifecycleTask task){
        String state=repository.state(task.getEmployeeId());
        if(!task.getPhase().equals(state))throw new ApiException(409,"Checklist is no longer active.");
        if("COMPLETED".equals(task.getStatus()))throw new ApiException(409,"Task is already complete.");
        if(!repository.previousComplete(task))throw new ApiException(409,"Complete the previous tasks first.");
    }
    @Transactional(rollbackFor=IOException.class)
    public void submit(Employee actor,int employeeId,int taskId,String comments,MultipartFile file)throws IOException{
        actor=employees.lockAndCheck(actor);
        if(actor.getId()!=employeeId)throw new ApiException(403,"Only the employee may submit their own task.");
        LifecycleTask task=getTask(actor,employeeId,taskId);requireOpen(task);
        if(!"EMPLOYEE".equals(task.getOwnerRole())||!"PENDING".equals(task.getStatus()))throw new ApiException(409,"Task is not awaiting employee submission.");
        StoredFile document=file==null||file.isEmpty()?null:FileValidation.validateFile(file,false);
        String note=comments==null?"":comments.trim();
        if(note.length()>1000)throw new IllegalArgumentException("Comments max 1000 characters.");
        if("DOCUMENT_VERIFICATION".equals(task.getTaskCode())&&document==null)throw new IllegalArgumentException("Upload a document for verification.");
        if("HANDOVER".equals(task.getTaskCode())&&note.isBlank())throw new IllegalArgumentException("Add a handover note.");
        repository.submit(taskId,note,document);
        activity.audit(actor,"LIFECYCLE_TASK_SUBMITTED","LIFECYCLE_TASK",taskId,"PENDING","SUBMITTED");
        for(Employee hr:employeeRepository.list(actor.getCompanyId(),null,null,null,null,null))
            if(AuthService.admin(hr)&&hr.isActive()&&!hr.isPasswordResetPending()&&hr.getId()!=actor.getId())activity.notify(hr,actor.getName()+" submitted "+task.getTaskName()+".",true);
    }
    @Transactional
    public void decide(Employee actor,int employeeId,int taskId,LifecycleRequestDTO dto){
        actor=employees.lockAndCheck(actor);Employee target=authorized(actor,employeeId);canModify(actor,target);
        LifecycleTask task=getTask(actor,employeeId,taskId);requireOpen(task);
        String action=AuthService.required(dto.getAction(),20,"Action");
        String comments=dto.getComments()==null?"":dto.getComments().trim();
        if(comments.length()>500)throw new IllegalArgumentException("Review comments max 500 characters.");
        if("RETURN".equals(action)){
            if(!"SUBMITTED".equals(task.getStatus()))throw new ApiException(409,"Only submitted tasks may be returned.");
            repository.returnForCorrection(taskId,AuthService.required(comments,500,"Reason"));
            activity.audit(actor,"LIFECYCLE_TASK_RETURNED","LIFECYCLE_TASK",taskId,"SUBMITTED","PENDING: "+comments);
            activity.notify(target,task.getTaskName()+" requires correction: "+comments,true);return;
        }
        if(!"COMPLETE".equals(action))throw new IllegalArgumentException("Invalid action.");
        if("EMPLOYEE".equals(task.getOwnerRole())&&!"SUBMITTED".equals(task.getStatus())){
            if(!"HANDOVER".equals(task.getTaskCode())||target.isActive())throw new ApiException(409,"Wait for employee submission.");
            AuthService.required(comments,500,"Document why HR is recording the handover for an inactive employee");
        }
        if("ASSET_ASSIGNED".equals(task.getTaskCode())&&assets.assignedCount(actor.getCompanyId(),employeeId)==0){
            if(!dto.isNoAssetRequired())throw new ApiException(409,"Assign an asset in Inventory, or explicitly mark no asset required.");
            AuthService.required(comments,500,"Reason no asset required");
        }
        if("ASSET_RETURN".equals(task.getTaskCode())&&assets.assignedCount(actor.getCompanyId(),employeeId)>0)throw new ApiException(409,"Return all assigned assets first.");
        if("EXPENSE_REVIEW".equals(task.getTaskCode())&&repository.unresolvedWorkflows(employeeId))throw new ApiException(409,"Resolve outstanding leave and expense requests first.");
        if("FINAL_SETTLEMENT".equals(task.getTaskCode()))AuthService.required(comments,500,"Settlement confirmation/reference");
        if("ACTIVE".equals(task.getTaskCode())&&(!target.isActive()||target.isPasswordResetPending()))throw new ApiException(409,"Employee must first activate their login account.");
        if("ACCESS_REVOCATION".equals(task.getTaskCode())){
            Object dateValue=repository.detail(actor.getCompanyId(),employeeId).get("last_working_day");
            LocalDate lastDay=dateValue==null?null:LocalDate.parse(dateValue.toString());
            if(lastDay==null)throw new ApiException(409,"Last working day is missing.");
            if(LocalDate.now().isBefore(lastDay))throw new ApiException(409,"Cannot revoke access before the last working day.");
            if(!employeeRepository.list(actor.getCompanyId(),employeeId,null,null,null,null).isEmpty())throw new ApiException(409,"Reassign direct reports first.");
            if(assets.assignedCount(actor.getCompanyId(),employeeId)>0||repository.unresolvedWorkflows(employeeId))throw new ApiException(409,"Resolve newly assigned assets or outstanding requests first.");
            delegations.preventOffboardedDelegations(actor.getCompanyId(),employeeId);
            employeeRepository.setActive(actor.getCompanyId(),employeeId,false);
            repository.setState(employeeId,"OFFBOARDED");
            activity.audit(actor,"OFFBOARDING_COMPLETED","LIFECYCLE",employeeId,"OFFBOARDING","OFFBOARDED");
            activity.audit(actor,"ACCOUNT_DEACTIVATED","EMPLOYEE",employeeId,String.valueOf(target.isActive()),"false; offboarding complete");
        }
        repository.complete(taskId,actor.getId(),comments);
        if("ACTIVE".equals(task.getTaskCode())){
            repository.setState(employeeId,"ACTIVE");
            activity.audit(actor,"ONBOARDING_COMPLETED","LIFECYCLE",employeeId,"ONBOARDING","ACTIVE");
        }
        activity.audit(actor,"LIFECYCLE_TASK_COMPLETED","LIFECYCLE_TASK",taskId,task.getStatus(),"COMPLETED: "+task.getTaskName());
        activity.notify(target,task.getTaskName()+" completed.",true);
    }
    public StoredFile document(Employee actor,int employeeId,int taskId){
        getTask(actor,employeeId,taskId);
        StoredFile file=repository.document(employeeId,taskId);
        if(file==null)throw new ApiException(404,"No document attached.");
        return file;
    }
}
