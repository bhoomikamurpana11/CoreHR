package com.vinny.coreHr.service;

import com.vinny.coreHr.dto.*;
import com.vinny.coreHr.model.*;
import com.vinny.coreHr.repository.*;
import com.vinny.coreHr.exceptions.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class WorkflowService {
    private final WorkflowRepository repository;
    private final EmployeeRepository employeeRepository;
    private final EmployeeService employees;
    private final ActivityService activity;
    private final ActivityRepository activityRepository;
    public WorkflowService(WorkflowRepository repository,EmployeeRepository employeeRepository,EmployeeService employees,ActivityService activity,ActivityRepository activityRepository){
        this.repository=repository;this.employeeRepository=employeeRepository;this.employees=employees;this.activity=activity;this.activityRepository=activityRepository;
    }
    public Map<String,Object> balances(Employee actor){return repository.balances(actor.getId());}
    public List<LeaveRequest> leaves(Employee actor,boolean own){return repository.leaves(actor,own);}
    public List<ExpenseClaim> expenses(Employee actor,boolean own){return repository.expenses(actor,own);}
    private Employee manager(Employee employee){
        if(employee.getManagerId()==null)throw new IllegalArgumentException("Assign a reporting manager before submitting a request.");
        Employee manager=employees.get(employee.getCompanyId(),employee.getManagerId());
        if(!manager.isActive()||"EMPLOYEE".equals(manager.getRole()))throw new IllegalArgumentException("Your reporting manager is unavailable.");
        return manager;
    }
    @Transactional
    public LeaveRequest apply(Employee actor,LeaveRequestDTO dto){
        actor=employees.lockAndCheck(actor);
        Employee manager=manager(actor);
        String type=AuthService.required(dto.getLeaveType(),20,"Leave type").toUpperCase(Locale.ROOT);
        if(!List.of("CASUAL","SICK","EARNED").contains(type))throw new IllegalArgumentException("Choose Casual, Sick or Earned leave.");
        dto.setLeaveType(type);dto.setReason(AuthService.required(dto.getReason(),1000,"Reason"));
        if(dto.getStartDate()==null||dto.getEndDate()==null||dto.getEndDate().isBefore(dto.getStartDate()))throw new IllegalArgumentException("Invalid leave date range.");
        long days=ChronoUnit.DAYS.between(dto.getStartDate(),dto.getEndDate())+1;
        int balance=((Number)repository.balances(actor.getId()).get(type.toLowerCase(Locale.ROOT))).intValue();
        if(days>balance-repository.reserved(actor.getId(),type))throw new IllegalArgumentException("Insufficient available leave (including pending requests).");
        if(repository.overlaps(actor.getId(),dto.getStartDate(),dto.getEndDate()))throw new ApiException(409,"Leave dates overlap an existing request.");
        int id=repository.insertLeave(actor.getId(),dto,(int)days);
        activity.audit(actor,"LEAVE_SUBMITTED","LEAVE",id,null,"PENDING");
        activity.notify(actor,"Leave #"+id+" submitted.",true);activity.notify(manager,actor.getName()+" submitted leave #"+id+".",true);
        return repository.leave(actor.getCompanyId(),id);
    }
    @Transactional
    public LeaveRequest decideLeave(Employee actor,int id,DecisionDTO dto){
        actor=employees.lockAndCheck(actor);
        LeaveRequest leave=repository.leave(actor.getCompanyId(),id);if(leave==null)throw new ApiException(404,"Leave not found.");
        Employee owner=employees.get(actor.getCompanyId(),leave.getEmployeeId());
        String previous=leave.getStatus();
        String next=transition(actor,owner,previous,dto,"PENDING",false);
        if("HR_APPROVED".equals(next)&&!repository.deduct(owner.getId(),leave.getLeaveType(),leave.getDays()))throw new ApiException(409,"Insufficient leave balance.");
        if(!repository.updateLeave(id,previous,next))throw new ApiException(409,"Leave was already processed.");
        recordDecision(actor,owner,"LEAVE",id,previous,next,dto);
        return repository.leave(actor.getCompanyId(),id);
    }
    @Transactional(rollbackFor=IOException.class)
    public ExpenseClaim submitExpense(Employee actor,ExpenseRequestDTO dto,MultipartFile receipt)throws IOException{
        actor=employees.lockAndCheck(actor);Employee manager=manager(actor);
        dto.setCategory(AuthService.required(dto.getCategory(),100,"Category"));dto.setDescription(AuthService.required(dto.getDescription(),1000,"Description"));
        if(dto.getAmount()==null||dto.getAmount().signum()<=0||dto.getAmount().scale()>2||dto.getAmount().compareTo(new BigDecimal("9999999999.99"))>0)
            throw new IllegalArgumentException("Enter a positive amount with at most two decimals.");
        if(dto.getExpenseDate()==null||dto.getExpenseDate().isAfter(LocalDate.now()))throw new IllegalArgumentException("Expense date cannot be in the future.");
        StoredFile file=receipt==null||receipt.isEmpty()?null:validateFile(receipt,false);
        int id=repository.insertExpense(actor.getId(),dto,file);
        activity.audit(actor,"EXPENSE_SUBMITTED","EXPENSE",id,null,"SUBMITTED");
        activity.notify(actor,"Expense #"+id+" submitted.",true);activity.notify(manager,actor.getName()+" submitted expense #"+id+".",true);
        return repository.expense(actor.getCompanyId(),id);
    }
    @Transactional
    public ExpenseClaim decideExpense(Employee actor,int id,DecisionDTO dto){
        actor=employees.lockAndCheck(actor);
        ExpenseClaim claim=repository.expense(actor.getCompanyId(),id);if(claim==null)throw new ApiException(404,"Expense not found.");
        Employee owner=employees.get(actor.getCompanyId(),claim.getEmployeeId());
        String previous=claim.getStatus(),next=transition(actor,owner,previous,dto,"SUBMITTED",true);
        if(!repository.updateExpense(id,previous,next))throw new ApiException(409,"Expense was already processed.");
        recordDecision(actor,owner,"EXPENSE",id,previous,next,dto);
        return repository.expense(actor.getCompanyId(),id);
    }
    // The stage determines who is permitted to act; clients cannot set an arbitrary status.
    private String transition(Employee actor,Employee owner,String previous,DecisionDTO dto,String initial,boolean expense){
        if(actor.getId()==owner.getId())throw new ApiException(403,"You cannot approve your own request.");
        String action=AuthService.required(dto.getAction(),20,"Action").toUpperCase(Locale.ROOT);
        if(dto.getReason()!=null&&dto.getReason().length()>500)throw new IllegalArgumentException("Reason must be at most 500 characters.");
        if("REJECT".equals(action))AuthService.required(dto.getReason(),500,"Rejection reason");
        if(previous.equals(initial)){
            if(!Objects.equals(owner.getManagerId(),actor.getId())||"EMPLOYEE".equals(actor.getRole()))throw new ApiException(403,"Only the reporting manager can act at this stage.");
            if("APPROVE".equals(action))return "MANAGER_APPROVED";
            if("REJECT".equals(action))return "MANAGER_REJECTED";
        }else if("MANAGER_APPROVED".equals(previous)){
            AuthService.requireAdmin(actor);
            if("APPROVE".equals(action))return "HR_APPROVED";
            if("REJECT".equals(action))return "HR_REJECTED";
        }else if(expense&&"HR_APPROVED".equals(previous)){
            AuthService.requireAdmin(actor);
            if("REIMBURSE".equals(action))return "REIMBURSED";
        }
        throw new ApiException(409,"Action is not valid for the current status.");
    }
    private void recordDecision(Employee actor,Employee owner,String type,int id,String previous,String next,DecisionDTO dto){
        String reason=dto.getReason()==null||dto.getReason().isBlank()?"":" — "+dto.getReason().trim();
        activity.audit(actor,type+"_"+next,type,id,previous,next+reason);
        activity.notify(owner,type+" #"+id+": "+next.replace('_',' ')+reason,true);
        if("MANAGER_APPROVED".equals(next)){
            for(Employee hr:employeeRepository.list(actor.getCompanyId(),null,null,null,null,null)){
                if(AuthService.admin(hr)&&hr.isActive()&&!hr.isPasswordResetPending()&&hr.getId()!=owner.getId())activity.notify(hr,type+" #"+id+" awaits HR approval.",true);
            }
        }
    }
    private void canView(Employee actor,int ownerId){
        Employee owner=employees.get(actor.getCompanyId(),ownerId);
        if(actor.getId()!=ownerId&&!AuthService.admin(actor)&&!("MANAGER".equals(actor.getRole())&&Objects.equals(owner.getManagerId(),actor.getId())))
            throw new ApiException(403,"You cannot access this record.");
    }
    public List<Map<String,Object>> history(Employee actor,String type,int id){
        if("LEAVE".equals(type)){
            LeaveRequest l=repository.leave(actor.getCompanyId(),id);if(l==null)throw new ApiException(404,"Leave not found.");canView(actor,l.getEmployeeId());
        }else if("EXPENSE".equals(type)){
            ExpenseClaim e=repository.expense(actor.getCompanyId(),id);if(e==null)throw new ApiException(404,"Expense not found.");canView(actor,e.getEmployeeId());
        }else throw new IllegalArgumentException("Unknown record type.");
        return activityRepository.history(actor.getCompanyId(),type,id);
    }
    public StoredFile receipt(Employee actor,int id){
        ExpenseClaim e=repository.expense(actor.getCompanyId(),id);if(e==null)throw new ApiException(404,"Expense not found.");canView(actor,e.getEmployeeId());
        StoredFile file=repository.receipt(id);if(file==null)throw new ApiException(404,"No receipt attached.");return file;
    }
    public List<Map<String,Object>> payslips(Employee actor){return repository.payslips(actor.getId());}
    public StoredFile payslip(Employee actor,int id){
        StoredFile f=repository.payslip(actor.getId(),id);if(f==null)throw new ApiException(404,"Payslip not found.");return f;
    }
    @Transactional(rollbackFor=IOException.class)
    public void publishPayslip(Employee actor,int employeeId,LocalDate month,MultipartFile file)throws IOException{
        actor=employees.lockAndCheck(actor);AuthService.requireAdmin(actor);
        Employee owner=employees.get(actor.getCompanyId(),employeeId);
        if(month==null||month.getDayOfMonth()!=1)throw new IllegalArgumentException("Choose a valid pay month.");
        int id=repository.savePayslip(employeeId,month,validateFile(file,true));
        activity.audit(actor,"PAYSLIP_PUBLISHED","PAYSLIP",id,null,"Employee "+employeeId+" month "+month);
        activity.notify(owner,"Payslip for "+month+" is available.",true);
    }
    private StoredFile validateFile(MultipartFile file,boolean pdfOnly)throws IOException{
        if(file.isEmpty()||file.getSize()>5*1024*1024)throw new IllegalArgumentException("File must be between 1 byte and 5 MB.");
        byte[] b=file.getBytes();String type=null;
        if(b.length>=5&&b[0]=='%'&&b[1]=='P'&&b[2]=='D'&&b[3]=='F'&&b[4]=='-')type="application/pdf";
        else if(!pdfOnly&&b.length>=8&&(b[0]&255)==137&&b[1]=='P'&&b[2]=='N'&&b[3]=='G'&&b[4]==13&&b[5]==10&&b[6]==26&&b[7]==10)type="image/png";
        else if(!pdfOnly&&b.length>=3&&(b[0]&255)==255&&(b[1]&255)==216&&(b[2]&255)==255)type="image/jpeg";
        if(type==null)throw new IllegalArgumentException(pdfOnly?"Upload a PDF.":"Upload a PDF, PNG or JPEG.");
        String name=file.getOriginalFilename()==null?"attachment":file.getOriginalFilename().replaceAll("[^a-zA-Z0-9._-]","_");
        if(name.length()>200)name=name.substring(0,200);
        String extension=type.equals("application/pdf")?".pdf":type.equals("image/png")?".png":".jpg";
        if(!name.toLowerCase(Locale.ROOT).endsWith(extension))name+=extension;
        return new StoredFile(name,type,b);
    }
}
