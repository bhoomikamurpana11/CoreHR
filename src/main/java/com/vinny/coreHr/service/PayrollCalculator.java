package com.vinny.coreHr.service;

import com.vinny.coreHr.model.PayrollLine;
import java.math.*;

/** Pure arithmetic; independent of the database. Calendar-day basis matches CoreHR leave counting. */
public class PayrollCalculator {
    private PayrollCalculator(){}
    public static void calculate(PayrollLine line){
        if(line.getCalendarDays()<1||line.getUnpaidDays()<0||line.getUnpaidDays()>line.getCalendarDays())
            throw new IllegalArgumentException("Unpaid leave days are outside the payroll period.");
        BigDecimal gross=line.getBaseSalary().add(line.getAllowances());
        BigDecimal lop=gross.multiply(BigDecimal.valueOf(line.getUnpaidDays()))
            .divide(BigDecimal.valueOf(line.getCalendarDays()),2,RoundingMode.HALF_UP);
        BigDecimal net=gross.subtract(lop).subtract(line.getOtherDeductions()).add(line.getReimbursements());
        if(net.signum()<0)throw new IllegalArgumentException("Net salary is negative; review deductions.");
        if(net.compareTo(new BigDecimal("999999999999.99"))>0||gross.compareTo(new BigDecimal("999999999999.99"))>0)
            throw new IllegalArgumentException("Payroll exceeds supported amount.");
        line.setGrossPay(gross.setScale(2,RoundingMode.HALF_UP));
        line.setLopDeduction(lop);
        line.setNetPay(net.setScale(2,RoundingMode.HALF_UP));
    }
}
