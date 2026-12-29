package com.vinny.coreHr.model;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;
@Getter @Setter
public class Asset {
    private int id;
    private String assetTag,assetType,assetName,conditionNote,status,employeeName;
    private Integer employeeId;
    private LocalDateTime assignedAt;
}
