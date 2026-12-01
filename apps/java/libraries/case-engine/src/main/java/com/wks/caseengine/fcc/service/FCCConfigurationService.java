package com.wks.caseengine.fcc.service;

import com.wks.caseengine.fcc.dto.ThermocyclingDTO;
import com.wks.caseengine.fcc.dto.FilterCriteriaDTO;
import com.wks.caseengine.message.vm.AOPMessageVM;
import java.util.List;

public interface FCCConfigurationService {
    
    AOPMessageVM getThermocyclingData(String plantId, String aopYear);

    List<ThermocyclingDTO> saveThermocyclingData(List<ThermocyclingDTO> thermocyclingDTOList, String plantId, String aopYear);

    AOPMessageVM getFilterCriteria(String plantId, String aopYear);

    AOPMessageVM saveFilterCriteriaData(List<FilterCriteriaDTO> filterCriteriaDTOList, String plantId, String aopYear);
}
