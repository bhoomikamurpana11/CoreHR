package com.vinny.coreHr.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class PayrollLine {
    private int employeeId;
    private int calendarDays;
    private int unpaidDays;
    private String employeeName;
    private String department;
    private String designation;
    private BigDecimal baseSalary;
    private BigDecimal allowances;
    private BigDecimal grossPay;
    private BigDecimal lopDeduction;
    private BigDecimal otherDeductions;
    private BigDecimal reimbursements;
    private BigDecimal netPay;
    private List<Integer> expenseIds=new ArrayList<>();
    private String error;

    public int getEmployeeId() { return employeeId; }
    public void setEmployeeId(int employeeId) { this.employeeId=employeeId; }
    public int getCalendarDays() { return calendarDays; }
    public void setCalendarDays(int calendarDays) { this.calendarDays=calendarDays; }
    public int getUnpaidDays() { return unpaidDays; }
    public void setUnpaidDays(int unpaidDays) { this.unpaidDays=unpaidDays; }
    public String getEmployeeName() { return employeeName; }
    public void setEmployeeName(String employeeName) { this.employeeName=employeeName; }
    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department=department; }
    public String getDesignation() { return designation; }
    public void setDesignation(String designation) { this.designation=designation; }
    public BigDecimal getBaseSalary() { return baseSalary; }
    public void setBaseSalary(BigDecimal baseSalary) { this.baseSalary=baseSalary; }
    public BigDecimal getAllowances() { return allowances; }
    public void setAllowances(BigDecimal allowances) { this.allowances=allowances; }
    public BigDecimal getGrossPay() { return grossPay; }
    public void setGrossPay(BigDecimal grossPay) { this.grossPay=grossPay; }
    public BigDecimal getLopDeduction() { return lopDeduction; }
    public void setLopDeduction(BigDecimal lopDeduction) { this.lopDeduction=lopDeduction; }
    public BigDecimal getOtherDeductions() { return otherDeductions; }
    public void setOtherDeductions(BigDecimal otherDeductions) { this.otherDeductions=otherDeductions; }
    public BigDecimal getReimbursements() { return reimbursements; }
    public void setReimbursements(BigDecimal reimbursements) { this.reimbursements=reimbursements; }
    public BigDecimal getNetPay() { return netPay; }
    public void setNetPay(BigDecimal netPay) { this.netPay=netPay; }
    public List<Integer> getExpenseIds() { return expenseIds; }
    public void setExpenseIds(List<Integer> expenseIds) { this.expenseIds=expenseIds; }
    public String getError() { return error; }
    public void setError(String error) { this.error=error; }
}
