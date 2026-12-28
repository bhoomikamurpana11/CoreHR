package com.vinny.coreHr.model;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class Employee {
    private int id;
    private int companyId;
    private String companyName;
    private String name;
    private String email;
    private String phone;
    private String department;
    private String designation;
    private Integer managerId;
    private String managerName;
    private int roleId;
    private String role;
    private boolean active;
    private boolean passwordResetPending;
    private int authVersion;
    private java.time.LocalDateTime createdAt;

    public String getAccountStatus() {
        if (!active) return "DEACTIVATED";
        if (passwordResetPending) return "PASSWORD_RESET_PENDING";
        return "ACTIVE";
    }
}
