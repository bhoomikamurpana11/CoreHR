package com.vinny.coreHr.dto;

import com.vinny.coreHr.model.Employee;
import lombok.Getter;

@Getter
public class EmployeeResponseDTO {
    private final int id,roleId;
    private final java.time.LocalDateTime createdAt;
    private final String companyName, name, email, phone, department, designation, managerName, role, accountStatus;
    private final Integer managerId;
    private final boolean active, passwordResetPending;
    public EmployeeResponseDTO(Employee e) {
        id = e.getId(); roleId=e.getRoleId(); createdAt=e.getCreatedAt(); companyName = e.getCompanyName(); name = e.getName(); email = e.getEmail();
        phone = e.getPhone(); department = e.getDepartment(); designation = e.getDesignation();
        managerName = e.getManagerName(); managerId = e.getManagerId(); role = e.getRole();
        accountStatus = e.getAccountStatus(); active = e.isActive(); passwordResetPending = e.isPasswordResetPending();
    }
}
