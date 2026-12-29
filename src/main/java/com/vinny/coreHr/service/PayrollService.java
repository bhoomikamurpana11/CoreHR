package com.vinny.coreHr.service;

import com.vinny.coreHr.dto.*;
import com.vinny.coreHr.model.*;
import com.vinny.coreHr.repository.*;
import com.vinny.coreHr.exceptions.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.*;
import java.time.*;
import java.io.IOException;
import java.util.*;

@Service
public class PayrollService {
    private final PayrollRepository repository;
    private final WorkflowRepository workflow;
    private final EmployeeService employees;
    private final PayslipPdfService pdf;
    private final ActivityService activity;
    public PayrollService(PayrollRepository repository,WorkflowRepository workflow,EmployeeService employees,PayslipPdfService pdf,ActivityService activity){
        this.repository=repository;this.workflow=workflow;this.employees=employees;this.pdf=pdf;this.activity=activity;
    }
    public List<SalaryConfig> salaries(Employee actor){AuthService.requireAdmin(actor);return repository.salaries(actor.getCompanyId());}
    public List<Map<String,Object>> runs(Employee actor){AuthService.requireAdmin(actor);return repository.runs(actor.getCompanyId());}
    public List<Map<String,Object>> own(Employee actor){return repository.ownRecords(actor.getCompanyId(),actor.getId());}
    public List<Map<String,Object>> records(Employee actor,int runId){AuthService.requireAdmin(actor);return repository.runRecords(actor.getCompanyId(),runId);}
    private BigDecimal money(BigDecimal value,String label,boolean positive){
        if(value==null)value=BigDecimal.ZERO;
        if(value.signum()<0||(positive&&value.signum()==0)||value.scale()>2||value.compareTo(new BigDecimal("9999999999.99"))>0)
            throw new IllegalArgumentException(label+" must be a valid "+(positive?"positive":"non-negative")+" amount with up to 2 decimals.");
        return value.setScale(2);
    }
    @Transactional
    public SalaryConfig configure(Employee actor,int employeeId,SalaryRequestDTO dto){
        actor=employees.lockAndCheck(actor);AuthService.requireAdmin(actor);employees.get(actor.getCompanyId(),employeeId);
        dto.setBaseSalary(money(dto.getBaseSalary(),"Base salary",true));
        dto.setAllowances(money(dto.getAllowances(),"Allowances",false));
        dto.setOtherDeductions(money(dto.getOtherDeductions(),"Deductions",false));
        SalaryConfig old=repository.salary(actor.getCompanyId(),employeeId);
        repository.upsertSalary(employeeId,dto);
        // No amount in general audit messages; detailed salary access is payroll-admin only.
        activity.audit(actor,"SALARY_CONFIGURED","EMPLOYEE",employeeId,old==null?null:"Configured","Configured/updated");
        return repository.salary(actor.getCompanyId(),employeeId);
    }
    private LocalDate validateMonth(LocalDate month){
        if(month==null||month.getDayOfMonth()!=1||month.isAfter(LocalDate.now().withDayOfMonth(1)))throw new IllegalArgumentException("Select the first day of a current or past payroll month.");
        return month;
    }
    public Map<String,Object> preview(Employee actor,LocalDate month){
        AuthService.requireAdmin(actor);validateMonth(month);
        Map<String,Object> run=repository.run(actor.getCompanyId(),month);
        if(run!=null){
            int id=((Number)run.get("id")).intValue();
            return Map.of("month",month,"finalised",true,"run",run,"records",repository.runRecords(actor.getCompanyId(),id));
        }
        List<PayrollLine> lines=calculate(actor,month);
        BigDecimal total=BigDecimal.ZERO;int errors=0;
        for(PayrollLine line:lines){if(line.getError()!=null)errors++;else total=total.add(line.getNetPay());}
        return Map.of("month",month,"finalised",false,"records",lines,"totalNet",total,"errorCount",errors,"previewToken",previewToken(actor.getCompanyId(),month,lines));
    }
    private List<PayrollLine> calculate(Employee actor,LocalDate month){
        LocalDate end=month.plusMonths(1).minusDays(1);
        List<PayrollLine> lines=new ArrayList<>();
        for(int id:repository.eligibleEmployees(actor.getCompanyId(),month,end)){
            Employee e=employees.get(actor.getCompanyId(),id);PayrollLine line=new PayrollLine();
            line.setEmployeeId(id);line.setEmployeeName(e.getName());line.setDepartment(e.getDepartment());line.setDesignation(e.getDesignation());
            line.setCalendarDays(month.lengthOfMonth());line.setUnpaidDays(repository.unpaidDays(id,month,end));
            SalaryConfig salary=repository.salary(actor.getCompanyId(),id);
            if(salary==null){line.setError("Missing salary configuration");lines.add(line);continue;}
            line.setBaseSalary(salary.getBaseSalary());line.setAllowances(salary.getAllowances());line.setOtherDeductions(salary.getOtherDeductions());
            BigDecimal reimb=BigDecimal.ZERO;
            for(Map<String,Object> expense:repository.eligibleExpenses(id,end)){
                line.getExpenseIds().add(((Number)expense.get("id")).intValue());
                reimb=reimb.add((BigDecimal)expense.get("amount"));
            }
            line.setReimbursements(reimb);
            try{PayrollCalculator.calculate(line);}catch(IllegalArgumentException ex){line.setError(ex.getMessage());}
            if(repository.pendingUnpaid(id,month,end))line.setError("Resolve pending unpaid leaves for this period.");
            if(repository.payslipExists(id,month))line.setError("A manually uploaded payslip already exists for this employee and month.");
            lines.add(line);
        }
        return lines;
    }
    // Prevent finalising calculations different from the ones HR reviewed.
    private String previewToken(int companyId,LocalDate month,List<PayrollLine> lines){
        StringBuilder data=new StringBuilder().append(companyId).append('|').append(month);
        for(PayrollLine p:lines){
            data.append('|').append(p.getEmployeeId()).append('|').append(p.getBaseSalary()).append('|').append(p.getAllowances())
                .append('|').append(p.getUnpaidDays()).append('|').append(p.getOtherDeductions()).append('|').append(p.getReimbursements())
                .append('|').append(p.getExpenseIds()).append('|').append(p.getNetPay()).append('|').append(p.getError());
        }
        try {
            byte[] hash=java.security.MessageDigest.getInstance("SHA-256").digest(data.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(hash);
        } catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException("SHA-256 unavailable.",e);}
    }
    @Transactional(rollbackFor=IOException.class)
    public Map<String,Object> finalise(Employee actor,LocalDate month,String token)throws IOException{
        actor=employees.lockAndCheck(actor);AuthService.requireAdmin(actor);validateMonth(month);
        if(repository.run(actor.getCompanyId(),month)!=null)throw new ApiException(409,"Payroll is already finalised for this month.");
        List<PayrollLine> lines=calculate(actor,month);
        if(lines.isEmpty())throw new ApiException(409,"No employees eligible for the selected period.");
        if(token==null||!previewToken(actor.getCompanyId(),month,lines).equals(token))throw new ApiException(409,"Payroll data changed or preview is missing. Generate and review a new preview.");
        for(PayrollLine line:lines)if(line.getError()!=null)throw new ApiException(409,"Resolve payroll preview errors before finalisation: "+line.getEmployeeName()+": "+line.getError());
        int runId=repository.insertRun(actor.getCompanyId(),month,actor.getId());
        for(PayrollLine line:lines){
            StoredFile file=pdf.generate(actor.getCompanyName(),month,line);
            int payslipId=workflow.savePayslip(line.getEmployeeId(),month,file);
            int recordId=repository.insertRecord(runId,line,payslipId);
            for(int claimId:line.getExpenseIds())repository.reserveExpense(recordId,claimId);
            Employee employee=employees.get(actor.getCompanyId(),line.getEmployeeId());
            activity.audit(actor,"PAYSLIP_GENERATED","PAYSLIP",payslipId,null,"Payroll run "+runId);
            activity.notify(employee,"Your "+month.toString().substring(0,7)+" payroll statement is available.",true);
        }
        activity.audit(actor,"PAYROLL_FINALISED","PAYROLL",runId,null,"FINALISED "+month+" (payment pending)");
        return Map.of("runId",runId,"body","Payroll finalised and payslips generated.");
    }
    @Transactional
    public void markPaid(Employee actor,LocalDate month,String reference){
        actor=employees.lockAndCheck(actor);AuthService.requireAdmin(actor);validateMonth(month);
        reference=AuthService.required(reference,100,"Payment reference");
        Map<String,Object> run=repository.run(actor.getCompanyId(),month);
        if(run==null||!"FINALISED".equals(run.get("status")))throw new ApiException(409,"Only finalised, unpaid payroll may be marked paid.");
        int runId=((Number)run.get("id")).intValue();
        for(Map<String,Object> claim:repository.reservedClaims(actor.getCompanyId(),runId)){
            int id=((Number)claim.get("id")).intValue();
            if(!workflow.updateExpense(id,"HR_APPROVED","REIMBURSED"))throw new ApiException(409,"A reserved claim is no longer eligible; payroll was not marked paid.");
            repository.payment(actor.getCompanyId(),id,(BigDecimal)claim.get("amount"),"PAYROLL",reference,actor.getId());
            activity.audit(actor,"EXPENSE_REIMBURSED","EXPENSE",id,"HR_APPROVED","REIMBURSED via payroll "+runId);
        }
        if(!repository.markPaid(actor.getCompanyId(),runId,actor.getId(),reference))throw new ApiException(409,"Payroll already processed.");
        activity.audit(actor,"PAYROLL_PAID","PAYROLL",runId,"FINALISED","PAID; reference "+reference);
        for(Map<String,Object> record:repository.runRecords(actor.getCompanyId(),runId)){
            Employee employee=employees.get(actor.getCompanyId(),((Number)record.get("employee_id")).intValue());
            activity.notify(employee,"Payroll for "+month.toString().substring(0,7)+" marked paid, including reserved reimbursements.",true);
        }
    }
}
