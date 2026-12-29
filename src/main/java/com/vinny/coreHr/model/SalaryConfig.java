package com.vinny.coreHr.model;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
@Getter @Setter
public class SalaryConfig {
    private int employeeId;
    private String employeeName;
    private BigDecimal baseSalary,allowances,otherDeductions;
}
