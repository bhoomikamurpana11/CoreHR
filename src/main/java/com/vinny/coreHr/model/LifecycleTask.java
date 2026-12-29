package com.vinny.coreHr.model;
import lombok.Getter;
import lombok.Setter;
import java.time.*;
@Getter @Setter
public class LifecycleTask {
    private int id,employeeId,sequenceNo;
    private String phase,taskCode,taskName,ownerRole,status,comments,documentName,completedByName;
    private LocalDate dueDate;
    private LocalDateTime completedAt;
}
