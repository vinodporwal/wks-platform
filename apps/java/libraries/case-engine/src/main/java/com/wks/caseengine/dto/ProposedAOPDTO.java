package com.wks.caseengine.dto;

import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnore;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProposedAOPDTO {
    
    private UUID id;
    private UUID normParameterId;
    private UUID normParameterTypeId;
    private String normParameterTypeDisplayName;
    private String productName;
    private String uom;
    private Double lastFY;
    private Double actualLastFY;
    private Double sysGrn;
    private Double proposed;
    private String remarks;
    private UUID plantId;
    private String aopYear;
    private UUID gradeId;
    private String sapCode;
    private Boolean isEditable;
    private String saveStatus;
    private String errDescription;

    /** Worksheet an imported row was read from; used only to build the import error file. */
    @JsonIgnore
    private String sourceSheetName;
}
