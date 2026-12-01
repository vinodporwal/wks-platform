package com.wks.caseengine.fcc.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data 
@NoArgsConstructor 
@AllArgsConstructor 
@Builder 
public class FilterCriteriaDTO {
    
    private String normParameterFKId;
    private String description;
    private String uom;
    private String upsetValue;
    private String thermalCyclicValue;
    private Boolean isUpsetEditable;
    private Boolean isThermalCyclicEditable;
    private String remarks;
    private String normParameterTypeDisplayName;
    private Boolean isEditable;
    private Boolean isVisible;
}
