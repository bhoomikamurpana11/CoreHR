package com.vinny.coreHr.dto;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
@Getter @Setter
public class SalaryRequestDTO {
    private BigDecimal baseSalary,allowances,otherDeductions;
}
