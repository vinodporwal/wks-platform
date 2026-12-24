package com.wks.caseengine.rest.crude;

import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.wks.caseengine.crude.dto.NormBasisDTO;
import com.wks.caseengine.crude.service.NormBasisService;
import com.wks.caseengine.message.vm.AOPMessageVM;

@RestController
@RequestMapping("task")
public class PIMSThroughputController {


    @Autowired
    private NormBasisService normBasisService;

    @GetMapping("/pims-throughput")
    public ResponseEntity<List<NormBasisDTO>> getAllPIMSThroughput(@RequestParam String plantId, @RequestParam String aopYear) {
        
        if (plantId == null || plantId.isEmpty() || aopYear == null || aopYear.isEmpty()) {
            throw new IllegalArgumentException("Plant ID and AOP Year are required");
         }
 
         List<NormBasisDTO> normBasisDTOs = normBasisService.getPIMSThroughput(UUID.fromString(plantId), aopYear);
         return ResponseEntity.ok(normBasisDTOs);
    }


    @PostMapping("/pims-throughput")
    public ResponseEntity<AOPMessageVM> updatePimsThroughput(@RequestBody List<NormBasisDTO> normBasisDTOs, @RequestParam String plantId, @RequestParam String aopYear, @RequestParam(required = false) String siteId, @RequestParam(required = false) String periodFrom, @RequestParam(required = false) String periodTo) {
      List<NormBasisDTO> failedList = normBasisService.updatePimsThroughput(normBasisDTOs, UUID.fromString(plantId), aopYear);
      if(failedList.isEmpty()) {
        return ResponseEntity.ok(new AOPMessageVM(200, "Data saved successfully", null));
       } else {
        return ResponseEntity.ok(new AOPMessageVM(400, "Partial Data Updated", failedList));
       }
    }
}