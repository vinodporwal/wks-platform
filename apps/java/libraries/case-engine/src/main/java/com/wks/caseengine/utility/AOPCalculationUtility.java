package com.wks.caseengine.utility;

import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.wks.caseengine.entity.AopCalculation;
import com.wks.caseengine.entity.ScreenMapping;
import com.wks.caseengine.repository.AopCalculationRepository;
import com.wks.caseengine.repository.ScreenMappingRepository;

@Component 
public class AOPCalculationUtility {

    @Autowired 
    private AopCalculationRepository aopCalculationRepository;

    @Autowired
    private ScreenMappingRepository screenMappingRepository;
    
    public void enableCalculateButton(String plantId, String year, String dependentScreen) { 

        List<ScreenMapping> screenMappingList = screenMappingRepository.findByDependentScreen(dependentScreen);

        for (ScreenMapping screenMapping : screenMappingList) {
            AopCalculation aopCalculation = new AopCalculation();
            aopCalculation.setAopYear(year);
            aopCalculation.setIsChanged(true);
            aopCalculation.setCalculationScreen(screenMapping.getCalculationScreen());
            aopCalculation.setPlantId(UUID.fromString(plantId));
            aopCalculation.setUpdatedScreen(screenMapping.getDependentScreen());
            aopCalculationRepository.save(aopCalculation);
        }
    }

    public String resolveDependentScreen(String prefix, String verticalName) { 

        return prefix + "-" + verticalName;
    }
}
