package com.vinny.coreHr.dto;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;
@Getter @Setter
public class DelegationRequestDTO {
    private Integer delegateId;
    private String approvalType;
    private LocalDateTime startsAt,endsAt;
}
