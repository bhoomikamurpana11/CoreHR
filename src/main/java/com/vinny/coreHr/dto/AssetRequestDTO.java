package com.vinny.coreHr.dto;
import lombok.Getter;
import lombok.Setter;
@Getter @Setter
public class AssetRequestDTO {
    private String assetTag,assetType,assetName,conditionNote,status;
    private Integer employeeId;
}
