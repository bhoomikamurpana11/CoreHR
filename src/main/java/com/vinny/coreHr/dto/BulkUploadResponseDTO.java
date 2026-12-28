package com.vinny.coreHr.dto;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
@Getter @Setter
public class BulkUploadResponseDTO {
    private int totalRows,successCount,failedCount;
    private List<RowResult> rows;
}
