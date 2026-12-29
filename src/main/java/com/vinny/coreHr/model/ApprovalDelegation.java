package com.vinny.coreHr.model;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;
@Getter @Setter
public class ApprovalDelegation {
    private int id,delegatorId,delegateId;
    private String delegatorName,delegateName,approvalType,status;
    private LocalDateTime startsAt,endsAt;
    private boolean revoked;
}
