package com.vinny.coreHr.dto;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDate;
@Getter @Setter
public class LifecycleRequestDTO {
    private LocalDate lastWorkingDay;
    private String exitReason,comments,action;
    private boolean noAssetRequired;
}
