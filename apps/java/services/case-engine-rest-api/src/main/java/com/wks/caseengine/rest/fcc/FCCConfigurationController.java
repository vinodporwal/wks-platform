package com.wks.caseengine.rest.fcc;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.wks.caseengine.fcc.dto.FilterCriteriaDTO;
import com.wks.caseengine.fcc.dto.ThermocyclingDTO;
import com.wks.caseengine.fcc.service.FCCConfigurationService;
import com.wks.caseengine.message.vm.AOPMessageVM;

@RestController
@RequestMapping("task")
public class FCCConfigurationController {

    @Autowired 
    private FCCConfigurationService fccConfigurationService;


    @GetMapping ("/thermocycling")
    public ResponseEntity<AOPMessageVM> getThermocyclingData(@RequestParam String plantId, @RequestParam String aopYear) {
        return ResponseEntity.ok(fccConfigurationService.getThermocyclingData(plantId, aopYear));
    }

    @PostMapping ("/thermocycling")
    public AOPMessageVM saveThermocyclingData(@RequestBody List<ThermocyclingDTO> thermocyclingDTOList, @RequestParam String plantId, @RequestParam String aopYear) {
       List<ThermocyclingDTO> failedList = fccConfigurationService.saveThermocyclingData(thermocyclingDTOList, plantId, aopYear);
      
       if (failedList.isEmpty()) {
        return new AOPMessageVM(200, "All data has been saved", null);
    } else {
        return new AOPMessageVM(400, "Partial data has been saved", failedList);
    }
    }
    
    @GetMapping ("/filter-criteria")
    public ResponseEntity<AOPMessageVM> getFilterCriteria(@RequestParam String plantId, @RequestParam String aopYear) {
        return ResponseEntity.ok(fccConfigurationService.getFilterCriteria(plantId, aopYear));
    }
    
    @PostMapping ("/filter-criteria")
    public AOPMessageVM saveFilterCriteriaData(@RequestBody List<FilterCriteriaDTO> filterCriteriaDTOList, @RequestParam String plantId, @RequestParam String aopYear) {
        return fccConfigurationService.saveFilterCriteriaData(filterCriteriaDTOList, plantId, aopYear);
    }
}
