package com.vinny.coreHr.model;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDate;
@Getter @Setter
public class ExpenseClaim {
    private Integer approverId;
    private int id,employeeId;
    private String employeeName,category,description,status,receiptName;
    private BigDecimal amount;
    private boolean payrollReserved;
    private LocalDate expenseDate;
}
