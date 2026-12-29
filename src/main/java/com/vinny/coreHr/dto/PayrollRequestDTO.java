package com.vinny.coreHr.dto;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDate;
@Getter @Setter
public class PayrollRequestDTO {
    private LocalDate month;
    private String paymentReference,previewToken;
}
