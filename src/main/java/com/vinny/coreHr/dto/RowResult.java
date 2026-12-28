package com.vinny.coreHr.dto;
import lombok.Getter;
import lombok.Setter;
@Getter @Setter
public class RowResult {
    private int rowNumber;
    private String email;
    private Integer employeeId;
    private String error;
}
