package com.vinny.coreHr.dto;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDate;
@Getter @Setter
public class LeaveRequestDTO {
    private String leaveType,reason;
    private LocalDate startDate,endDate;
}
