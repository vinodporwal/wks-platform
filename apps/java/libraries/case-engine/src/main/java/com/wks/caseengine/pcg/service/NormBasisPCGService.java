package com.wks.caseengine.pcg.service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.web.multipart.MultipartFile;

import com.wks.caseengine.dto.NormBasisPCGDTO;
import com.wks.caseengine.message.vm.AOPMessageVM;
import com.wks.caseengine.pcg.dto.GasifierDropdownAopBasisDTO;
import com.wks.caseengine.pcg.dto.GasifierO2DafFilterDTO;
import com.wks.caseengine.pcg.dto.OtherMonthlyInputs;
import com.wks.caseengine.pcg.dto.TCGTransactionDTO;
import com.wks.caseengine.pcg.dto.TCGTransactionDropDownDTO;
import com.wks.caseengine.pcg.dto.TargetActualDafThroughtFilterDTO;
import com.wks.caseengine.pcg.dto.TargetGasifierFilterDTO;

public interface NormBasisPCGService {
    
    public List<NormBasisPCGDTO> getAllNormBasis(UUID plantId, String aopYear);

    public AOPMessageVM saveNormBasis(List<NormBasisPCGDTO> normBasisDTOList, String aopYear, String plantId);

    public AOPMessageVM LoadButtonNormCalculation(UUID plantId, String aopYear, UUID siteId, String periodFrom, String periodTo);

    public List<GasifierDropdownAopBasisDTO> getGasifierDropdownAopBasis(UUID plantId, String aopYear);

    public List<TargetGasifierFilterDTO> getTargetGasifierFilters(UUID plantId, String aopYear);

    public AOPMessageVM saveTargetGasifierFilters(TargetGasifierFilterDTO targetGasifierFilterDTO, String year);

    public List<TargetActualDafThroughtFilterDTO> getTargetActualDafThroughtFilter(UUID plantId, String aopYear);

    public AOPMessageVM getTCGTransactionData(String plantId, String aopYear);

    public AOPMessageVM getTCGTransactionDropDownData(String plantId, String aopYear);

    public AOPMessageVM getTCGTransactionDropDownParameterWiseData(String plantId, String aopYear);

    public AOPMessageVM saveTargetActualDafThroughtFilter(List<TargetActualDafThroughtFilterDTO> targetActualDafThroughtFilterDTOList, String year);

    public Map<String, Object> getGasifierO2DafFilter(UUID plantId, String aopYear);

    public AOPMessageVM saveGasifierO2DafFilter(List<GasifierO2DafFilterDTO> gasifierO2DafFilterDTOList, String year);

    public AOPMessageVM saveTCGTransactionData(List<TCGTransactionDTO> tcgTransactionDTOList, String plantId, String aopYear);

    public List<OtherMonthlyInputs> getOtherMonthlyInputs(UUID plantId, String aopYear);

    public void updateOtherMonthlyInputs(List<OtherMonthlyInputs> dtos, UUID plantId, String aopYear);

    public byte[] exportOtherMonthlyInputs(UUID plantId, String aopYear, boolean isAfterSave, List<OtherMonthlyInputs> dtoList);

    public AOPMessageVM importOtherMonthlyInputs(UUID plantId, String aopYear, MultipartFile file);

}
