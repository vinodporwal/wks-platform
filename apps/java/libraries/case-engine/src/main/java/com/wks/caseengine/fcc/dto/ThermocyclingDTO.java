package com.wks.caseengine.fcc.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data 
@NoArgsConstructor 
@AllArgsConstructor 
@Builder 
public class ThermocyclingDTO {
    
    private String normParameterFKId;
    private String description;
    private String uom;
    private String historianValue;
    private String value;
    private String normParameterTypeDisplayName;
    private String remarks;
    private Boolean isEditable;
    private Boolean isVisible;


}
