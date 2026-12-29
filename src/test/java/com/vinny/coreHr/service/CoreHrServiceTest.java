package com.vinny.coreHr.service;

import com.vinny.coreHr.dto.*;
import com.vinny.coreHr.exceptions.ApiException;
import com.vinny.coreHr.model.*;
import com.vinny.coreHr.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CoreHrServiceTest {
    private Employee employee(int id,String role,Integer manager) {
        Employee e=new Employee();
        e.setId(id);e.setCompanyId(10);e.setCompanyName("Test company");e.setName("Person "+id);
        e.setEmail("person"+id+"@example.com");e.setPhone("123");e.setDepartment("Engineering");
        e.setDesignation(role);e.setRole(role);e.setManagerId(manager);e.setActive(true);return e;
    }

    private DelegationService directDelegation(){
        DelegationService service=mock(DelegationService.class);
        when(service.effectiveApprover(any(Employee.class),anyString())).thenAnswer(invocation->((Employee)invocation.getArgument(0)).getManagerId());
        return service;
    }

    @Test
    void pendingPasswordCannotAccessMainApplicationAndOldVersionCannotLogin() {
        EmployeeRepository repo=mock(EmployeeRepository.class);
        AuthService auth=new AuthService(mock(AuthRepository.class),repo,mock(PasswordEncoder.class),mock(EmailService.class),mock(ActivityService.class),mock(LifecycleRepository.class));
        Employee e=employee(2,"EMPLOYEE",1);e.setPasswordResetPending(true);
        when(repo.findByEmail(e.getEmail())).thenReturn(e);
        EmployeePrincipal principal=new EmployeePrincipal(e,"dummy");
        var authentication=new UsernamePasswordAuthenticationToken(principal,null,principal.getAuthorities());
        assertEquals(e,auth.current(authentication,true));
        assertEquals(403,assertThrows(ApiException.class,()->auth.current(authentication,false)).getStatus());
        e.setPasswordResetPending(false);e.setAuthVersion(1);
        assertEquals(401,assertThrows(ApiException.class,()->auth.current(authentication,true)).getStatus());
    }

    @Test
    void directReportsAndSelfReportingCannotBeChangedByCreatingCycle() {
        EmployeeRepository repo=mock(EmployeeRepository.class);
        EmployeeService service=new EmployeeService(repo,mock(EmailService.class),mock(PasswordEncoder.class),mock(ActivityService.class),mock(LifecycleRepository.class),mock(DelegationRepository.class));
        Employee admin=employee(1,"SUPER_ADMIN",null),manager=employee(2,"MANAGER",1);
        when(repo.findById(10,1)).thenReturn(admin);
        when(repo.findById(10,2)).thenReturn(manager);
        when(repo.findByEmail(manager.getEmail())).thenReturn(manager);
        EmployeeRequestDTO dto=new EmployeeRequestDTO();
        dto.setName(manager.getName());dto.setEmail(manager.getEmail());dto.setPhone("123");dto.setDepartment("Engineering");dto.setDesignation("Manager");
        dto.setRole("MANAGER");dto.setManagerId(2);
        assertTrue(assertThrows(IllegalArgumentException.class,()->service.update(admin,2,dto)).getMessage().contains("Circular"));
        verify(repo,never()).update(anyInt(),anyInt(),any(),anyInt());
    }

    @Test
    void bulkCSVReportsPartialSuccessAndInvalidRecords() throws Exception {
        EmployeeService service=mock(EmployeeService.class);
        Employee admin=employee(1,"SUPER_ADMIN",null),created=employee(2,"EMPLOYEE",null);
        when(service.create(eq(admin),any())).thenReturn(new EmployeeResponseDTO(created)).thenThrow(new ApiException(409,"Duplicate email."));
        BulkEmployeeService bulk=new BulkEmployeeService(service,mock(EmployeeRepository.class));
        String csv="name,email,phone,department,designation,managerEmail,role\n"+
            "\"Asha, Rao\",a@example.com,123,Engineering,Developer,,EMPLOYEE\n"+
            "Asha,a@example.com,123,Engineering,Developer,,EMPLOYEE\n"+
            "wrong,column,count\n";
        var result=bulk.upload(admin,new MockMultipartFile("file","test.csv","text/csv",csv.getBytes(StandardCharsets.UTF_8)));
        assertEquals(3,result.getTotalRows());assertEquals(1,result.getSuccessCount());assertEquals(2,result.getFailedCount());
        assertEquals(2,result.getRows().get(0).getEmployeeId().intValue());
        assertEquals("Duplicate email.",result.getRows().get(1).getError());
        assertTrue(result.getRows().get(2).getError().contains("7 columns"));
    }

    @Test
    void managerApprovalDoesNotDeductAndHRApprovalDoes() {
        WorkflowRepository repo=mock(WorkflowRepository.class);
        EmployeeService employees=mock(EmployeeService.class);
        ActivityService activity=mock(ActivityService.class);
        EmployeeRepository employeeRepo=mock(EmployeeRepository.class);
        WorkflowService service=new WorkflowService(repo,employeeRepo,employees,activity,mock(ActivityRepository.class),directDelegation(),mock(PayrollRepository.class));
        Employee owner=employee(3,"EMPLOYEE",2),manager=employee(2,"MANAGER",1),hr=employee(1,"HR",null);
        when(employees.lockAndCheck(manager)).thenReturn(manager);
        when(employees.lockAndCheck(hr)).thenReturn(hr);
        when(employees.get(10,3)).thenReturn(owner);
        when(employeeRepo.list(eq(10),isNull(),isNull(),isNull(),isNull(),isNull())).thenReturn(List.of(hr));
        LeaveRequest leave=new LeaveRequest();leave.setId(5);leave.setEmployeeId(3);leave.setDays(2);leave.setLeaveType("CASUAL");leave.setStatus("PENDING");
        when(repo.leave(10,5)).thenReturn(leave);
        when(repo.updateLeave(5,"PENDING","MANAGER_APPROVED")).thenReturn(true);
        DecisionDTO dto=new DecisionDTO();dto.setAction("APPROVE");
        service.decideLeave(manager,5,dto);
        verify(repo,never()).deduct(anyInt(),anyString(),anyInt());
        leave.setStatus("MANAGER_APPROVED");
        when(repo.deduct(3,"CASUAL",2)).thenReturn(true);
        when(repo.updateLeave(5,"MANAGER_APPROVED","HR_APPROVED")).thenReturn(true);
        service.decideLeave(hr,5,dto);
        verify(repo).deduct(3,"CASUAL",2);
    }

    @Test
    void overlapAndPendingReservationsAreCheckedBeforeInsert() {
        WorkflowRepository repo=mock(WorkflowRepository.class);
        EmployeeService employees=mock(EmployeeService.class);
        WorkflowService service=new WorkflowService(repo,mock(EmployeeRepository.class),employees,mock(ActivityService.class),mock(ActivityRepository.class),directDelegation(),mock(PayrollRepository.class));
        Employee owner=employee(3,"EMPLOYEE",2),manager=employee(2,"MANAGER",1);
        when(employees.lockAndCheck(owner)).thenReturn(owner);
        when(employees.get(10,2)).thenReturn(manager);
        when(repo.balances(3)).thenReturn(Map.of("casual",12));
        when(repo.reserved(3,"CASUAL")).thenReturn(11);
        LeaveRequestDTO dto=new LeaveRequestDTO();dto.setLeaveType("CASUAL");dto.setReason("Test");
        dto.setStartDate(LocalDate.of(2027,1,1));dto.setEndDate(LocalDate.of(2027,1,2));
        assertThrows(IllegalArgumentException.class,()->service.apply(owner,dto));
        when(repo.reserved(3,"CASUAL")).thenReturn(0);
        when(repo.overlaps(3,dto.getStartDate(),dto.getEndDate())).thenReturn(true);
        assertEquals(409,assertThrows(ApiException.class,()->service.apply(owner,dto)).getStatus());
        verify(repo,never()).insertLeave(anyInt(),any(),anyInt());
    }

    @Test
    void wrongManagerCannotApproveExpenseAndOnlyHRCanReimburse() {
        WorkflowRepository repo=mock(WorkflowRepository.class);
        EmployeeService employees=mock(EmployeeService.class);
        WorkflowService service=new WorkflowService(repo,mock(EmployeeRepository.class),employees,mock(ActivityService.class),mock(ActivityRepository.class),directDelegation(),mock(PayrollRepository.class));
        Employee owner=employee(3,"EMPLOYEE",2),wrong=employee(4,"MANAGER",1);
        when(employees.lockAndCheck(wrong)).thenReturn(wrong);
        when(employees.get(10,3)).thenReturn(owner);
        ExpenseClaim claim=new ExpenseClaim();claim.setId(6);claim.setEmployeeId(3);claim.setStatus("SUBMITTED");
        when(repo.expense(10,6)).thenReturn(claim);
        DecisionDTO dto=new DecisionDTO();dto.setAction("APPROVE");
        assertEquals(403,assertThrows(ApiException.class,()->service.decideExpense(wrong,6,dto)).getStatus());
        claim.setStatus("HR_APPROVED");dto.setAction("REIMBURSE");
        assertEquals(403,assertThrows(ApiException.class,()->service.decideExpense(wrong,6,dto)).getStatus());
        verify(repo,never()).updateExpense(anyInt(),anyString(),anyString());
    }
}
