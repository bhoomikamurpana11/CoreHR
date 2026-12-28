package com.vinny.coreHr.model;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDate;
@Getter @Setter
public class LeaveRequest {
    private int id,employeeId,days;
    private String employeeName,leaveType,reason,status;
    private LocalDate startDate,endDate;
}
