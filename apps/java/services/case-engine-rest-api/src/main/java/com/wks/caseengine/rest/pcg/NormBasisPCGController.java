package com.wks.caseengine.rest.pcg;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.wks.caseengine.pcg.service.NormBasisPCGService;
import com.wks.caseengine.pcg.dto.GasifierDropdownAopBasisDTO;
import com.wks.caseengine.pcg.dto.GasifierO2DafFilterDTO;
import com.wks.caseengine.pcg.dto.OtherMonthlyInputs;
import com.wks.caseengine.pcg.dto.TCGTransactionDTO;
import com.wks.caseengine.pcg.dto.TargetActualDafThroughtFilterDTO;
import com.wks.caseengine.pcg.dto.TargetGasifierFilterDTO;
import com.wks.caseengine.message.vm.AOPMessageVM;

import org.springframework.web.bind.annotation.RequestMapping;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.wks.caseengine.dto.NormBasisPCGDTO;

@RestController
@RequestMapping("task")
public class NormBasisPCGController {
    
    @Autowired
    private NormBasisPCGService normBasisService;


    @GetMapping("/norm-basis-filters")
    public ResponseEntity<List<NormBasisPCGDTO>> getAllNormBasis(@RequestParam String plantId, @RequestParam String aopYear) {

        if (plantId == null || plantId.isEmpty() || aopYear == null || aopYear.isEmpty()) {
           throw new IllegalArgumentException("Plant ID and AOP Year are required");
        }

        List<NormBasisPCGDTO> normBasisDTOs = normBasisService.getAllNormBasis(UUID.fromString(plantId), aopYear);
        return ResponseEntity.ok(normBasisDTOs);
    }

    @PostMapping("/norm-basis-filters")
    public ResponseEntity<AOPMessageVM> updateNormBasis(@RequestBody List<NormBasisPCGDTO> normBasisDTOs, @RequestParam String plantId, @RequestParam String aopYear) {
        AOPMessageVM aopMessageVM = normBasisService.saveNormBasis(normBasisDTOs,aopYear, plantId);
        return ResponseEntity.ok(aopMessageVM);
    }

    @GetMapping("/gasifier-filter-dropdown-aop-basis")
    public ResponseEntity<AOPMessageVM> getGasifierDropdownAopBasis(
            @RequestParam String plantId,
            @RequestParam String aopYear) {

        if (plantId == null || plantId.isEmpty() || aopYear == null || aopYear.isEmpty()) {
            throw new IllegalArgumentException("Plant ID and AOP Year are required");
        }

        List<GasifierDropdownAopBasisDTO> result = normBasisService.getGasifierDropdownAopBasis(
                UUID.fromString(plantId), aopYear);
        AOPMessageVM aopMessageVM = new AOPMessageVM();
        aopMessageVM.setCode(200);
        aopMessageVM.setData(result);
        aopMessageVM.setMessage("Gasifier Dropdown AOP Basis Fetched Successfully");
        return ResponseEntity.ok(aopMessageVM);
    }

    @GetMapping("/target-gasifier-filters")
    public ResponseEntity<AOPMessageVM> getTargetGasifierFilters(
            @RequestParam String plantId,
            @RequestParam String aopYear) {

        if (plantId == null || plantId.isEmpty() || aopYear == null || aopYear.isEmpty()) {
            throw new IllegalArgumentException("Plant ID and AOP Year are required");
        }

        List<TargetGasifierFilterDTO> result = normBasisService.getTargetGasifierFilters(
                UUID.fromString(plantId), aopYear);
       
        AOPMessageVM aopMessageVM = new AOPMessageVM();
        aopMessageVM.setCode(200);
        aopMessageVM.setData(result);
        aopMessageVM.setMessage("Target Gasifier Filters Fetched Successfully");
        return ResponseEntity.ok(aopMessageVM);
    }


    @PostMapping("/target-gasifier-filters")
    public ResponseEntity<AOPMessageVM> saveTargetGasifierFilters(@RequestBody TargetGasifierFilterDTO targetGasifierFilterDTO, @RequestParam String year) {
        AOPMessageVM aopMessageVM = normBasisService.saveTargetGasifierFilters(targetGasifierFilterDTO, year);
        return ResponseEntity.ok(aopMessageVM);
    }

    @GetMapping("/gasifier-target-actual-daf-throughput")
    public ResponseEntity<AOPMessageVM> getTargetActualDafThroughtFilter(
            @RequestParam String plantId,
            @RequestParam String aopYear) {

        if (plantId == null || plantId.isEmpty() || aopYear == null || aopYear.isEmpty()) {
            throw new IllegalArgumentException("Plant ID and AOP Year are required");
        }

        List<TargetActualDafThroughtFilterDTO> result = normBasisService.getTargetActualDafThroughtFilter(
                UUID.fromString(plantId), aopYear);

        AOPMessageVM aopMessageVM = new AOPMessageVM();
        aopMessageVM.setCode(200);
        aopMessageVM.setData(result);
        aopMessageVM.setMessage("Target Actual DAF Throught Filter Fetched Successfully");
        return ResponseEntity.ok(aopMessageVM);
    }

    @PostMapping("/gasifier-target-actual-daf-throughput")
    public ResponseEntity<AOPMessageVM> saveTargetActualDafThroughtFilter(@RequestBody List<TargetActualDafThroughtFilterDTO> targetActualDafThroughtFilterDTOList, @RequestParam String year) {
        AOPMessageVM aopMessageVM = normBasisService.saveTargetActualDafThroughtFilter(targetActualDafThroughtFilterDTOList, year);
        return ResponseEntity.ok(aopMessageVM);
    }

    @GetMapping("/gasifier-o2-daf-filter")
    public ResponseEntity<AOPMessageVM> getGasifierO2DafFilter(
            @RequestParam String plantId,
            @RequestParam String aopYear) {

        if (plantId == null || plantId.isEmpty() || aopYear == null || aopYear.isEmpty()) {
            throw new IllegalArgumentException("Plant ID and AOP Year are required");
        }

        Map<String, Object> result = normBasisService.getGasifierO2DafFilter(
                UUID.fromString(plantId), aopYear);

        AOPMessageVM aopMessageVM = new AOPMessageVM();
        aopMessageVM.setCode(200);
        aopMessageVM.setData(result);
        aopMessageVM.setMessage("Gasifier O2/DAF Filter Fetched Successfully");
        return ResponseEntity.ok(aopMessageVM);
    }

    @PostMapping("/gasifier-o2-daf-filter")
    public ResponseEntity<AOPMessageVM> saveGasifierO2DafFilter(
            @RequestBody List<GasifierO2DafFilterDTO> gasifierO2DafFilterDTOList,
            @RequestParam String year) {
        AOPMessageVM aopMessageVM = normBasisService.saveGasifierO2DafFilter(gasifierO2DafFilterDTOList, year);
        return ResponseEntity.ok(aopMessageVM);
    }

    @GetMapping("/load-button-norm-calculation-pcg")
    public ResponseEntity<AOPMessageVM> loadButtonNormCalculation(@RequestParam String plantId, @RequestParam String aopYear, @RequestParam String siteId, @RequestParam String periodFrom, @RequestParam String periodTo) {
        AOPMessageVM aopMessageVM = normBasisService.LoadButtonNormCalculation(UUID.fromString(plantId), aopYear, UUID.fromString(siteId), periodFrom, periodTo);
        return ResponseEntity.ok(aopMessageVM);
    }


    @GetMapping("/tgc-on-transaction")
    public ResponseEntity<AOPMessageVM> getTCGTransactionData(@RequestParam String plantId, @RequestParam String aopYear) {
        AOPMessageVM aopMessageVM = normBasisService.getTCGTransactionData(plantId, aopYear);
        return ResponseEntity.ok(aopMessageVM);
    }

    @GetMapping("/tgc-on-dropdown")
    public ResponseEntity<AOPMessageVM> getTCGTransactionDropDownData(@RequestParam String plantId, @RequestParam String aopYear) {
        AOPMessageVM aopMessageVM = normBasisService.getTCGTransactionDropDownData(plantId, aopYear);
        return ResponseEntity.ok(aopMessageVM);
    }

    @GetMapping("/tgc-on-dropdown-parameter-wise")
    public ResponseEntity<AOPMessageVM> getTCGTransactionDropDownParameterWiseData(@RequestParam String plantId, @RequestParam String aopYear) {
        AOPMessageVM aopMessageVM = normBasisService.getTCGTransactionDropDownParameterWiseData(plantId, aopYear);
        return ResponseEntity.ok(aopMessageVM);
    }

    @PostMapping("/tgc-on-transaction")
    public ResponseEntity<AOPMessageVM> saveTCGTransactionData(@RequestBody List<TCGTransactionDTO> tcgTransactionDTOList, @RequestParam String plantId, @RequestParam String aopYear) {
        AOPMessageVM aopMessageVM = normBasisService.saveTCGTransactionData(tcgTransactionDTOList, plantId, aopYear);
        return ResponseEntity.ok(aopMessageVM);
    }

    @GetMapping("/other-monthly-inputs")
    public ResponseEntity<List<OtherMonthlyInputs>> getAllOtherMonthlyInputs(
            @RequestParam String plantId, 
            @RequestParam String aopYear) {
        
        if (plantId == null || plantId.isEmpty() || aopYear == null || aopYear.isEmpty()) {
            throw new IllegalArgumentException("Plant ID and AOP Year are required");
        }

        List<OtherMonthlyInputs> dtos = normBasisService.getOtherMonthlyInputs(UUID.fromString(plantId), aopYear);
        return ResponseEntity.ok(dtos);
    }

    @PostMapping("/other-monthly-inputs")
    public ResponseEntity<Void> updateOtherMonthlyInputs(
            @RequestBody List<OtherMonthlyInputs> dtos, 
            @RequestParam String plantId, 
            @RequestParam String aopYear) {
        normBasisService.updateOtherMonthlyInputs(dtos, UUID.fromString(plantId), aopYear);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/other-monthly-inputs-export")
    public ResponseEntity<byte[]> exportOtherMonthlyInputs(

            @RequestParam(value = "plantId") String plantId,
            @RequestParam(value = "aopYear") String aopYear
           ) {
        try {
        

            if (plantId == null || plantId.isEmpty() || aopYear == null || aopYear.isEmpty()) {
                throw new IllegalArgumentException("Plant ID and AOP Year are required for export");
            }

            byte[] excelBytes = normBasisService.exportOtherMonthlyInputs(UUID.fromString(plantId), aopYear, false, null);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType(
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
            headers.setContentDisposition(ContentDisposition.builder("attachment")
                    .filename("Production_Norms_PIMS_Monthly_Throughput_" + aopYear + ".xlsx")
                    .build());
            headers.setContentLength(excelBytes.length);

            return new ResponseEntity<>(excelBytes, headers, HttpStatus.OK);
        } catch (Exception e) {
            return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @PostMapping(value = {
        "/other-monthly-inputs-import"
    }, consumes = "multipart/form-data")
    public AOPMessageVM importOtherMonthlyInputs(
            @RequestParam(value = "plantId") String plantId,
            @RequestParam(value = "aopYear") String aopYear,
            @RequestParam("file") MultipartFile file) {
        
        if (plantId == null || plantId.isEmpty() || aopYear == null || aopYear.isEmpty()) {
            throw new IllegalArgumentException("Plant ID and AOP Year are required for import");
        }

        return normBasisService.importOtherMonthlyInputs(UUID.fromString(plantId), aopYear, file);
    }
}
