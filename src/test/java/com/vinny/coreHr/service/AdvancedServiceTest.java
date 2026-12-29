package com.vinny.coreHr.service;

import com.vinny.coreHr.dto.*;
import com.vinny.coreHr.model.*;
import com.vinny.coreHr.repository.*;
import com.vinny.coreHr.exceptions.ApiException;
import org.junit.jupiter.api.Test;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class AdvancedServiceTest {
    private Employee employee(int id,String role,Integer manager){
        Employee e=new Employee();e.setId(id);e.setCompanyId(10);e.setName("Employee "+id);e.setEmail("employee"+id+"@example.com");
        e.setCompanyName("CoreHR Test");e.setDepartment("Engineering");e.setDesignation(role);e.setRole(role);e.setManagerId(manager);e.setActive(true);return e;
    }
    private PayrollLine payrollLine(){
        PayrollLine p=new PayrollLine();
        p.setEmployeeId(3);p.setEmployeeName("Asha Rao");p.setDepartment("Engineering");p.setDesignation("Developer");
        p.setBaseSalary(new BigDecimal("45000.00"));p.setAllowances(new BigDecimal("5000.00"));
        p.setCalendarDays(30);p.setUnpaidDays(2);p.setOtherDeductions(new BigDecimal("2000.00"));p.setReimbursements(new BigDecimal("1500.00"));
        return p;
    }
    @Test void calculateNetPayWithLOPAndReimbursement(){
        PayrollLine p=payrollLine();PayrollCalculator.calculate(p);
        assertEquals(new BigDecimal("50000.00"),p.getGrossPay());
        assertEquals(new BigDecimal("3333.33"),p.getLopDeduction());
        assertEquals(new BigDecimal("46166.67"),p.getNetPay());
    }
    @Test void unpaidLeaveCannotExceedMonth(){
        PayrollLine p=payrollLine();p.setUnpaidDays(31);
        assertThrows(IllegalArgumentException.class,()->PayrollCalculator.calculate(p));
    }
    @Test void PDFIncludesActualCalculation()throws Exception{
        PayrollLine line=payrollLine();PayrollCalculator.calculate(line);
        var file=new PayslipPdfService().generate("CoreHR Test",LocalDate.of(2026,12,1),line);
        assertEquals("application/pdf",file.getType());
        try(var doc=Loader.loadPDF(file.getData())){
            assertEquals(1,doc.getNumberOfPages());
            String text=new PDFTextStripper().getText(doc);
            assertTrue(text.contains("Asha Rao"));assertTrue(text.contains("46,166.67"));assertTrue(text.contains("NET PAY"));
        }
    }
    @Test void originalManagerCannotApproveDuringDelegation(){
        EmployeeRepository er=mock(EmployeeRepository.class);
        EmployeeService es=mock(EmployeeService.class);
        DelegationRepository dr=mock(DelegationRepository.class);
        WorkflowRepository wr=mock(WorkflowRepository.class);
        ActivityService act=mock(ActivityService.class);
        DelegationService delegates=new DelegationService(dr,er,es,act);
        WorkflowService workflow=new WorkflowService(wr,er,es,act,mock(ActivityRepository.class),delegates,mock(PayrollRepository.class));
        Employee owner=employee(3,"EMPLOYEE",2),original=employee(2,"MANAGER",1),delegate=employee(4,"MANAGER",1);
        when(es.lockAndCheck(original)).thenReturn(original);when(es.lockAndCheck(delegate)).thenReturn(delegate);when(es.get(10,3)).thenReturn(owner);
        when(er.findById(10,2)).thenReturn(original);
        when(dr.delegateFor(eq(10),eq(2),eq("LEAVE"),any(LocalDateTime.class))).thenReturn(4);
        LeaveRequest l=new LeaveRequest();l.setId(9);l.setEmployeeId(3);l.setLeaveType("CASUAL");l.setStatus("PENDING");
        when(wr.leave(10,9)).thenReturn(l);
        DecisionDTO dto=new DecisionDTO();dto.setAction("APPROVE");
        assertEquals(403,assertThrows(ApiException.class,()->workflow.decideLeave(original,9,dto)).getStatus());
        when(wr.updateLeave(9,"PENDING","MANAGER_APPROVED")).thenReturn(true);
        workflow.decideLeave(delegate,9,dto);
        verify(wr).updateLeave(9,"PENDING","MANAGER_APPROVED");
        verify(wr,never()).deduct(anyInt(),anyString(),anyInt());
    }
    @Test void delegateNeverApprovesOwnLeave(){
        EmployeeRepository er=mock(EmployeeRepository.class);
        DelegationRepository dr=mock(DelegationRepository.class);
        Employee owner=employee(4,"MANAGER",2),manager=employee(2,"MANAGER",1);
        when(er.findById(10,2)).thenReturn(manager);
        when(dr.delegateFor(eq(10),eq(2),eq("LEAVE"),any(LocalDateTime.class))).thenReturn(4);
        DelegationService service=new DelegationService(dr,er,mock(EmployeeService.class),mock(ActivityService.class));
        assertEquals(2,service.effectiveApprover(owner,"LEAVE").intValue());
    }
    @Test void expiredDelegationFallsBackToOriginalManager(){
        EmployeeRepository er=mock(EmployeeRepository.class);
        Employee owner=employee(3,"EMPLOYEE",2),manager=employee(2,"MANAGER",1);
        when(er.findById(10,2)).thenReturn(manager);
        DelegationService service=new DelegationService(mock(DelegationRepository.class),er,mock(EmployeeService.class),mock(ActivityService.class));
        assertEquals(2,service.effectiveApprover(owner,"EXPENSE").intValue());
    }
    @Test void unpaidLeaveDoesNotReducePaidBalance(){
        EmployeeService es=mock(EmployeeService.class);WorkflowRepository wr=mock(WorkflowRepository.class);
        Employee hr=employee(1,"HR",null),owner=employee(3,"EMPLOYEE",2);
        when(es.lockAndCheck(hr)).thenReturn(hr);when(es.get(10,3)).thenReturn(owner);
        LeaveRequest l=new LeaveRequest();l.setId(9);l.setEmployeeId(3);l.setLeaveType("UNPAID");l.setStatus("MANAGER_APPROVED");l.setDays(2);
        when(wr.leave(10,9)).thenReturn(l);when(wr.updateLeave(9,"MANAGER_APPROVED","HR_APPROVED")).thenReturn(true);
        var service=new WorkflowService(wr,mock(EmployeeRepository.class),es,mock(ActivityService.class),mock(ActivityRepository.class),mock(DelegationService.class),mock(PayrollRepository.class));
        DecisionDTO dto=new DecisionDTO();dto.setAction("APPROVE");service.decideLeave(hr,9,dto);
        verify(wr,never()).deduct(anyInt(),anyString(),anyInt());
    }
    @Test void manualPaymentCannotPayReservedPayrollExpense(){
        EmployeeService es=mock(EmployeeService.class);WorkflowRepository wr=mock(WorkflowRepository.class);PayrollRepository pr=mock(PayrollRepository.class);
        Employee hr=employee(1,"HR",null),owner=employee(3,"EMPLOYEE",2);
        when(es.lockAndCheck(hr)).thenReturn(hr);when(es.get(10,3)).thenReturn(owner);
        ExpenseClaim claim=new ExpenseClaim();claim.setId(8);claim.setEmployeeId(3);claim.setStatus("HR_APPROVED");claim.setAmount(new BigDecimal("500.00"));
        when(wr.expense(10,8)).thenReturn(claim);when(pr.reservedExpense(8)).thenReturn(true);
        var service=new WorkflowService(wr,mock(EmployeeRepository.class),es,mock(ActivityService.class),mock(ActivityRepository.class),mock(DelegationService.class),pr);
        DecisionDTO dto=new DecisionDTO();dto.setAction("REIMBURSE");
        assertEquals(409,assertThrows(ApiException.class,()->service.decideExpense(hr,8,dto)).getStatus());
        verify(wr,never()).updateExpense(anyInt(),anyString(),anyString());
        verify(pr,never()).payment(anyInt(),anyInt(),any(),anyString(),nullable(String.class),anyInt());
    }
    @Test void offboardingCannotFinishWithAssetsOutstanding(){
        EmployeeRepository er=mock(EmployeeRepository.class);EmployeeService es=mock(EmployeeService.class);
        LifecycleRepository lr=mock(LifecycleRepository.class);AssetRepository ar=mock(AssetRepository.class);
        Employee hr=employee(1,"HR",null),owner=employee(3,"EMPLOYEE",2);
        when(es.lockAndCheck(hr)).thenReturn(hr);when(es.get(10,3)).thenReturn(owner);
        when(lr.state(3)).thenReturn("OFFBOARDING");
        LifecycleTask t=new LifecycleTask();t.setId(22);t.setEmployeeId(3);t.setPhase("OFFBOARDING");t.setTaskCode("ASSET_RETURN");t.setOwnerRole("HR");t.setStatus("PENDING");
        when(lr.task(3,22)).thenReturn(t);when(lr.previousComplete(t)).thenReturn(true);when(ar.assignedCount(10,3)).thenReturn(1);
        var service=new LifecycleService(lr,er,es,ar,mock(ActivityService.class),mock(DelegationRepository.class));
        LifecycleRequestDTO dto=new LifecycleRequestDTO();dto.setAction("COMPLETE");
        assertEquals(409,assertThrows(ApiException.class,()->service.decide(hr,3,22,dto)).getStatus());
        verify(lr,never()).complete(anyInt(),anyInt(),anyString());
    }
    @Test void assistantOnlyReadsOwnPayEvenWhenPromptAsksForSomeoneElse(){
        AIService ai=mock(AIService.class);HRPolicyRepository policy=mock(HRPolicyRepository.class);PayrollRepository payroll=mock(PayrollRepository.class);
        when(policy.get(10)).thenReturn(new HRPolicyDTO());
        when(ai.classify(anyString())).thenReturn("PAYROLL");
        when(payroll.ownRecords(10,3)).thenReturn(List.of());
        var assistant=new HRAssistantService(ai,policy,mock(WorkflowRepository.class),payroll,mock(LifecycleRepository.class),mock(EmployeeService.class),mock(ActivityService.class));
        ChatRequestDTO dto=new ChatRequestDTO();dto.setQuestion("Show salary of employee 999");dto.setAllowAI(true);
        assertTrue(assistant.ask(employee(3,"EMPLOYEE",2),dto).get("answer").toString().contains("your account"));
        verify(payroll).ownRecords(10,3);
        verifyNoMoreInteractions(payroll);
    }
}
