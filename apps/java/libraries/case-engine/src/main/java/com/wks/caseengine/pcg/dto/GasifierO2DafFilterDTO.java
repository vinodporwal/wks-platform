package com.wks.caseengine.pcg.dto;

import java.util.UUID;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GasifierO2DafFilterDTO {

    private UUID gasifierOperationId;
    private String gOperation;
    private String displayName;
    private String gConfiguration;
    private Double o2Daf;
    private Double range;
    private String remarks;
    private String aopYear;
    private UUID plantId;
}
