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
    private final DelegationService delegation;
    private final PayrollRepository payroll;
    public WorkflowService(WorkflowRepository repository,EmployeeRepository employeeRepository,EmployeeService employees,ActivityService activity,ActivityRepository activityRepository,DelegationService delegation,PayrollRepository payroll){
        this.repository=repository;this.employeeRepository=employeeRepository;this.employees=employees;this.activity=activity;this.activityRepository=activityRepository;this.delegation=delegation;this.payroll=payroll;
    }
    public Map<String,Object> balances(Employee actor){return repository.balances(actor.getId());}
    public List<LeaveRequest> leaves(Employee actor,boolean own){
        Map<Integer,LeaveRequest> rows=new LinkedHashMap<>();
        for(LeaveRequest l:repository.leaves(actor,own))rows.put(l.getId(),l);
        if(!own){
            for(int managerId:delegation.delegators(actor,"LEAVE"))
                for(LeaveRequest l:repository.delegatedLeaves(actor.getCompanyId(),managerId)){
                    Employee owner=employees.get(actor.getCompanyId(),l.getEmployeeId());
                    if(Objects.equals(delegation.effectiveApprover(owner,"LEAVE"),actor.getId())&&owner.getId()!=actor.getId())rows.put(l.getId(),l);
                }
        }
        List<LeaveRequest> result=new ArrayList<>(rows.values());
        for(LeaveRequest l:result)if("PENDING".equals(l.getStatus()))l.setApproverId(delegation.effectiveApprover(employees.get(actor.getCompanyId(),l.getEmployeeId()),"LEAVE"));
        result.sort(Comparator.comparingInt(LeaveRequest::getId).reversed());
        return result;
    }
    public List<ExpenseClaim> expenses(Employee actor,boolean own){
        Map<Integer,ExpenseClaim> rows=new LinkedHashMap<>();
        for(ExpenseClaim x:repository.expenses(actor,own))rows.put(x.getId(),x);
        if(!own){
            for(int managerId:delegation.delegators(actor,"EXPENSE"))
                for(ExpenseClaim x:repository.delegatedExpenses(actor.getCompanyId(),managerId)){
                    Employee owner=employees.get(actor.getCompanyId(),x.getEmployeeId());
                    if(Objects.equals(delegation.effectiveApprover(owner,"EXPENSE"),actor.getId())&&owner.getId()!=actor.getId())rows.put(x.getId(),x);
                }
        }
        List<ExpenseClaim> result=new ArrayList<>(rows.values());
        for(ExpenseClaim x:result){
            if("SUBMITTED".equals(x.getStatus()))x.setApproverId(delegation.effectiveApprover(employees.get(actor.getCompanyId(),x.getEmployeeId()),"EXPENSE"));
            if("HR_APPROVED".equals(x.getStatus()))x.setPayrollReserved(payroll.reservedExpense(x.getId()));
        }
        result.sort(Comparator.comparingInt(ExpenseClaim::getId).reversed());
        return result;
    }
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
        Integer approver=delegation.effectiveApprover(actor,"LEAVE");
        if(approver!=null)manager=employees.get(actor.getCompanyId(),approver);
        String type=AuthService.required(dto.getLeaveType(),20,"Leave type").toUpperCase(Locale.ROOT);
        if(!List.of("CASUAL","SICK","EARNED","UNPAID").contains(type))throw new IllegalArgumentException("Choose Casual, Sick, Earned or Unpaid leave.");
        dto.setLeaveType(type);dto.setReason(AuthService.required(dto.getReason(),1000,"Reason"));
        if(dto.getStartDate()==null||dto.getEndDate()==null||dto.getEndDate().isBefore(dto.getStartDate()))throw new IllegalArgumentException("Invalid leave date range.");
        long days=ChronoUnit.DAYS.between(dto.getStartDate(),dto.getEndDate())+1;
        if("UNPAID".equals(type)&&payroll.closedPeriodForLeave(actor.getCompanyId(),dto.getStartDate(),dto.getEndDate()))throw new ApiException(409,"An overlapping payroll period is finalised. Contact HR for corrections.");
        if(!"UNPAID".equals(type)){
            int balance=((Number)repository.balances(actor.getId()).get(type.toLowerCase(Locale.ROOT))).intValue();
            if(days>balance-repository.reserved(actor.getId(),type))throw new IllegalArgumentException("Insufficient available leave (including pending requests).");
        }
        if(days>366)throw new IllegalArgumentException("A leave request cannot exceed 366 calendar days.");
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
        if("HR_APPROVED".equals(next)&&"UNPAID".equals(leave.getLeaveType())&&payroll.closedPeriodForLeave(actor.getCompanyId(),leave.getStartDate(),leave.getEndDate()))throw new ApiException(409,"Payroll for the leave period is finalised.");
        if("HR_APPROVED".equals(next)&&!"UNPAID".equals(leave.getLeaveType())&&!repository.deduct(owner.getId(),leave.getLeaveType(),leave.getDays()))throw new ApiException(409,"Insufficient leave balance.");
        if(!repository.updateLeave(id,previous,next))throw new ApiException(409,"Leave was already processed.");
        recordDecision(actor,owner,"LEAVE",id,previous,next,dto);
        return repository.leave(actor.getCompanyId(),id);
    }
    @Transactional(rollbackFor=IOException.class)
    public ExpenseClaim submitExpense(Employee actor,ExpenseRequestDTO dto,MultipartFile receipt)throws IOException{
        actor=employees.lockAndCheck(actor);Employee manager=manager(actor);
        Integer approver=delegation.effectiveApprover(actor,"EXPENSE");
        if(approver!=null)manager=employees.get(actor.getCompanyId(),approver);
        dto.setCategory(AuthService.required(dto.getCategory(),100,"Category"));dto.setDescription(AuthService.required(dto.getDescription(),1000,"Description"));
        if(dto.getAmount()==null||dto.getAmount().signum()<=0||dto.getAmount().scale()>2||dto.getAmount().compareTo(new BigDecimal("9999999999.99"))>0)
            throw new IllegalArgumentException("Enter a positive amount with at most two decimals.");
        if(dto.getExpenseDate()==null||dto.getExpenseDate().isAfter(LocalDate.now()))throw new IllegalArgumentException("Expense date cannot be in the future.");
        StoredFile file=receipt==null||receipt.isEmpty()?null:FileValidation.validateFile(receipt,false);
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
        if("REIMBURSED".equals(next)&&payroll.reservedExpense(id))throw new ApiException(409,"This claim is reserved for finalised payroll. Mark the payroll paid instead.");
        if(!repository.updateExpense(id,previous,next))throw new ApiException(409,"Expense was already processed.");
        if("REIMBURSED".equals(next))payroll.payment(actor.getCompanyId(),id,claim.getAmount(),"MANUAL",dto.getReason()==null?null:dto.getReason().substring(0,Math.min(100,dto.getReason().length())),actor.getId());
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
            if(!Objects.equals(delegation.effectiveApprover(owner,expense?"EXPENSE":"LEAVE"),actor.getId())||"EMPLOYEE".equals(actor.getRole()))throw new ApiException(403,"Only the current authorised approver can act at this stage.");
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
        String delegationNote=next.startsWith("MANAGER_")&&!Objects.equals(owner.getManagerId(),actor.getId())?" (delegated from manager "+owner.getManagerId()+")":"";
        activity.audit(actor,type+"_"+next,type,id,previous,next+reason+delegationNote);
        activity.notify(owner,type+" #"+id+": "+next.replace('_',' ')+reason,true);
        if("MANAGER_APPROVED".equals(next)){
            for(Employee hr:employeeRepository.list(actor.getCompanyId(),null,null,null,null,null)){
                if(AuthService.admin(hr)&&hr.isActive()&&!hr.isPasswordResetPending()&&hr.getId()!=owner.getId())activity.notify(hr,type+" #"+id+" awaits HR approval.",true);
            }
        }
    }
    private void canView(Employee actor,int ownerId,String type,String status){
        Employee owner=employees.get(actor.getCompanyId(),ownerId);
        boolean originalManager="MANAGER".equals(actor.getRole())&&Objects.equals(owner.getManagerId(),actor.getId());
        boolean delegated="MANAGER".equals(actor.getRole())&&("PENDING".equals(status)||"SUBMITTED".equals(status))
            &&Objects.equals(delegation.effectiveApprover(owner,type),actor.getId());
        if(actor.getId()!=ownerId&&!AuthService.admin(actor)&&!originalManager&&!delegated)
            throw new ApiException(403,"You cannot access this record.");
    }
    public List<Map<String,Object>> history(Employee actor,String type,int id){
        if("LEAVE".equals(type)){
            LeaveRequest l=repository.leave(actor.getCompanyId(),id);if(l==null)throw new ApiException(404,"Leave not found.");canView(actor,l.getEmployeeId(),"LEAVE",l.getStatus());
        }else if("EXPENSE".equals(type)){
            ExpenseClaim e=repository.expense(actor.getCompanyId(),id);if(e==null)throw new ApiException(404,"Expense not found.");canView(actor,e.getEmployeeId(),"EXPENSE",e.getStatus());
        }else throw new IllegalArgumentException("Unknown record type.");
        return activityRepository.history(actor.getCompanyId(),type,id);
    }
    public StoredFile receipt(Employee actor,int id){
        ExpenseClaim e=repository.expense(actor.getCompanyId(),id);if(e==null)throw new ApiException(404,"Expense not found.");canView(actor,e.getEmployeeId(),"EXPENSE",e.getStatus());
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
        int id=repository.savePayslip(employeeId,month,FileValidation.validateFile(file,true));
        activity.audit(actor,"PAYSLIP_PUBLISHED","PAYSLIP",id,null,"Employee "+employeeId+" month "+month);
        activity.notify(owner,"Payslip for "+month+" is available.",true);
    }
}
