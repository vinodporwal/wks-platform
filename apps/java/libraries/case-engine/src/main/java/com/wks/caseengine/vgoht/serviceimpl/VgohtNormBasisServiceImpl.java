package com.wks.caseengine.vgoht.serviceimpl;


import java.math.BigDecimal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.wks.caseengine.dto.ManualExclusionDatesDTO;
import com.wks.caseengine.entity.NormAttributeTransactions;
import com.wks.caseengine.entity.NormParameters;
import com.wks.caseengine.entity.Plants;
import com.wks.caseengine.entity.Sites;
import com.wks.caseengine.entity.Verticals;
import com.wks.caseengine.exception.RestInvalidArgumentException;
import com.wks.caseengine.message.vm.AOPMessageVM;
import com.wks.caseengine.repository.NormAttributeTransactionsRepository;
import com.wks.caseengine.repository.NormParametersRepository;
import com.wks.caseengine.repository.PlantsRepository;
import com.wks.caseengine.repository.SiteRepository;
import com.wks.caseengine.repository.VerticalsRepository;
import com.wks.caseengine.utility.AOPCalculationUtility;
import com.wks.caseengine.utility.Utility;
import com.wks.caseengine.vgoht.dto.ShutDownCatChemDTO;
import com.wks.caseengine.vgoht.dto.VgohtNormConfigurationDTO;
import com.wks.caseengine.vgoht.service.VgohtHelperService;
import com.wks.caseengine.vgoht.service.VgohtNormBasisService;
import jakarta.persistence.Query;
import jakarta.transaction.Transactional;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;

import org.apache.poi.ss.usermodel.*;

@Service
public class VgohtNormBasisServiceImpl implements VgohtNormBasisService {

    @Autowired
	private PlantsRepository plantsRepository;

    @Autowired
	private SiteRepository siteRepository;

    @Autowired
	private VerticalsRepository verticalRepository;

	@Autowired
	private VgohtHelperService vgohtHelperService;

    @Autowired
	private JdbcTemplate jdbcTemplate;

    @PersistenceContext
	private EntityManager entityManager;

	@Autowired
	private NormAttributeTransactionsRepository normAttributeTransactionsRepository;

	@Autowired
	private NormParametersRepository normParametersRepository;

	@Autowired
	private AOPCalculationUtility aopCalculationUtility;
    
	public AOPMessageVM getConfigurationData(String year, UUID plantFKId,String version) {
		try {
			String verticalName = plantsRepository.findVerticalNameByPlantId(plantFKId);
			String viewName = "vwScrn" + verticalName + "GetConfigTypes";
			Plants plant = plantsRepository.findById((plantFKId))
	                .orElseThrow(() -> new IllegalArgumentException("Invalid plant ID"));
			Sites site = siteRepository.findById(plant.getSiteFkId()).get();
			Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
		    // boolean pvc= vertical.getName().equalsIgnoreCase("PVC") && site.getName().equalsIgnoreCase("VMD");
			List<Object[]> obj = new ArrayList<>();
			// if ((verticalName.equalsIgnoreCase("MEG"))
			// 		|| (verticalName.equalsIgnoreCase("CRACKER"))) {

			// 	String procedureName = verticalName + "_GetConfiguration";
			// 	obj = findByYearAndPlantFkIdMEG(year, plantFKId, procedureName);
			// }else if(verticalName.equalsIgnoreCase("AROMATICS")) {		
			// 	obj = findByYearAndPlantFkIdAROMATICS(year, plantFKId, viewName,getVersion(year,plantFKId));
			// } else {
			obj = findByYearAndPlantFkId(year, plantFKId, viewName);
			// }
			
			List<VgohtNormConfigurationDTO> vgohtNormConfigurationDTOList = new ArrayList<>();
			int i = 0;
			for (Object[] row : obj) {
				VgohtNormConfigurationDTO vgohtNormConfigurationDTO = new VgohtNormConfigurationDTO();
				vgohtNormConfigurationDTO.setNormParameterFKId(row[0] != null ? row[0].toString() : "");

				vgohtNormConfigurationDTO.setJan(
						(row[1] != null && !row[1].toString().trim().isEmpty())
								? Double.parseDouble(row[1].toString().trim())
								: 0.0);
				vgohtNormConfigurationDTO.setFeb(
						(row[2] != null && !row[2].toString().trim().isEmpty()) ? Double.parseDouble(row[2].toString())
								: 0.0);
				vgohtNormConfigurationDTO.setMar(
						(row[3] != null && !row[3].toString().trim().isEmpty()) ? Double.parseDouble(row[3].toString())
								: 0.0);
				vgohtNormConfigurationDTO.setApr(
						(row[4] != null && !row[4].toString().trim().isEmpty()) ? Double.parseDouble(row[4].toString())
								: 0.0);
				vgohtNormConfigurationDTO.setMay(
						(row[5] != null && !row[5].toString().trim().isEmpty()) ? Double.parseDouble(row[5].toString())
								: 0.0);
				vgohtNormConfigurationDTO.setJun(
						(row[6] != null && !row[6].toString().trim().isEmpty()) ? Double.parseDouble(row[6].toString())
								: 0.0);
				vgohtNormConfigurationDTO.setJul(
						(row[7] != null && !row[7].toString().trim().isEmpty()) ? Double.parseDouble(row[7].toString())
								: 0.0);
				vgohtNormConfigurationDTO.setAug(
						(row[8] != null && !row[8].toString().trim().isEmpty()) ? Double.parseDouble(row[8].toString())
								: 0.0);
				vgohtNormConfigurationDTO.setSep(
						(row[9] != null && !row[9].toString().trim().isEmpty()) ? Double.parseDouble(row[9].toString())
								: 0.0);
				vgohtNormConfigurationDTO.setOct((row[10] != null && !row[10].toString().trim().isEmpty())
						? Double.parseDouble(row[10].toString())
						: 0.0);
				vgohtNormConfigurationDTO.setNov((row[11] != null && !row[11].toString().trim().isEmpty())
						? Double.parseDouble(row[11].toString())
						: 0.0);
				vgohtNormConfigurationDTO.setDec((row[12] != null && !row[12].toString().trim().isEmpty())
						? Double.parseDouble(row[12].toString())
						: 0.0);
				vgohtNormConfigurationDTO.setRemarks((row[13] != null ? row[13].toString() : ""));

				// if (verticalName.equalsIgnoreCase("PE") || verticalName.equalsIgnoreCase("PP") || verticalName.equalsIgnoreCase("PET") || verticalName.equalsIgnoreCase("PTA") || (verticalName.equalsIgnoreCase("VCM")) || (verticalName.equalsIgnoreCase("AROMATICS")) || (verticalName.equalsIgnoreCase("ELASTOMER")) || pvc) {
					vgohtNormConfigurationDTO.setId(row[14] != null ? row[14].toString() : i + "#");

					vgohtNormConfigurationDTO.setAuditYear(row[15] != null ? row[15].toString() : "");
					vgohtNormConfigurationDTO.setUOM(row[16] != null ? row[16].toString() : "");

					vgohtNormConfigurationDTO.setConfigTypeDisplayName(row[17] != null ? row[17].toString() : "");
					vgohtNormConfigurationDTO.setTypeDisplayName(row[18] != null ? row[18].toString() : "");
					// vgohtNormConfigurationDTO.setConfigTypeName(row[19] != null ? row[19].toString() : "");
					// vgohtNormConfigurationDTO.setTypeName(row[20] != null ? row[20].toString() : "");
					vgohtNormConfigurationDTO.setProductName(row[19] != null ? row[19].toString() : "");
					vgohtNormConfigurationDTO.setProductDisplayOrder(row[20] != null ? row[20].toString() : "");

				// }
				/*
				 * if(verticalName.equalsIgnoreCase("AROMATICS")) {
				 * vgohtNormConfigurationDTO.setVersion(row[22] != null ? row[22].toString() : ""); }
				 */

				// if (verticalName.equalsIgnoreCase("MEG")
				// 		|| verticalName.equalsIgnoreCase("CRACKER")) {

				// 	vgohtNormConfigurationDTO.setAuditYear(row[14] != null ? row[14].toString() : "");
				// 	vgohtNormConfigurationDTO.setUOM(row[15] != null ? row[15].toString() : "");
				// 	vgohtNormConfigurationDTO.setNormType(row[16] != null ? row[16].toString() : "");
				// 	vgohtNormConfigurationDTO.setIsEditable(row[17] != null ? ((Boolean) row[17]).booleanValue() : null);
				// 	vgohtNormConfigurationDTO.setProductName(row[18] != null ? row[18].toString() : "");
				// }
				vgohtNormConfigurationDTOList.add(vgohtNormConfigurationDTO);
				if (row[14] == null) {
					i++;
				}

			}
			AOPMessageVM aopMessageVM = new AOPMessageVM();
			aopMessageVM.setCode(200);
			aopMessageVM.setData(vgohtNormConfigurationDTOList);
			aopMessageVM.setMessage("Data fetched successfully");
			return aopMessageVM;
		} catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format for Plant ID", e);
		} catch (Exception ex) {
			ex.printStackTrace();
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}

	public List<Object[]> findByYearAndPlantFkId(String year, UUID plantFKId, String viewName) {
		try {

				String sql = "SELECT " + "    NP.Id AS NormParameter_FK_Id, "
					+ "    MAX(CASE WHEN NAT.AOPMonth = '1' THEN NAT.AttributeValue ELSE NULL END) AS Jan, "
					+ "    MAX(CASE WHEN NAT.AOPMonth = '2' THEN NAT.AttributeValue ELSE NULL END) AS Feb, "
					+ "    MAX(CASE WHEN NAT.AOPMonth = '3' THEN NAT.AttributeValue ELSE NULL END) AS Mar, "
					+ "    MAX(CASE WHEN NAT.AOPMonth = '4' THEN NAT.AttributeValue ELSE NULL END) AS Apr, "
					+ "    MAX(CASE WHEN NAT.AOPMonth = '5' THEN NAT.AttributeValue ELSE NULL END) AS May, "
					+ "    MAX(CASE WHEN NAT.AOPMonth = '6' THEN NAT.AttributeValue ELSE NULL END) AS Jun, "
					+ "    MAX(CASE WHEN NAT.AOPMonth = '7' THEN NAT.AttributeValue ELSE NULL END) AS Jul, "
					+ "    MAX(CASE WHEN NAT.AOPMonth = '8' THEN NAT.AttributeValue ELSE NULL END) AS Aug, "
					+ "    MAX(CASE WHEN NAT.AOPMonth = '9' THEN NAT.AttributeValue ELSE NULL END) AS Sep, "
					+ "    MAX(CASE WHEN NAT.AOPMonth = '10' THEN NAT.AttributeValue ELSE NULL END) AS Oct, "
					+ "    MAX(CASE WHEN NAT.AOPMonth = '11' THEN NAT.AttributeValue ELSE NULL END) AS Nov, "
					+ "    MAX(CASE WHEN NAT.AOPMonth = '12' THEN NAT.AttributeValue ELSE NULL END) AS Dec, "
					+ "    MAX(NAT.Remarks) AS Remarks, " + "    MAX(NAT.Id) AS NormAttributeTransaction_Id, "
					+ "    MAX(NAT.AuditYear) AS AuditYear, " + "    MAX(NP.UOM) AS UOM, "
					+ "    CP.DisplayName AS ConfigTypeDisplayName, "
					+ "    NPT.DisplayName AS TypeDisplayName, " + "    NP.DisplayName AS DisplayName, NP.DisplayOrder AS DisplayOrder "
					// + "    NP.TypeName AS TypeName, MAX(NP.DisplayName) "
					+ "    FROM NormParameters NP "
					+ "    JOIN NormParameterType NPT ON NP.NormParameterType_FK_Id = NPT.Id"
					+ "    JOIN ConfigurationTypes_NormParameter_Mapping CPJ ON CPJ.NormParameter_FK_Id=NP.Id  AND CPJ.NormParamterType_FK_Id = NPT.Id"
					+ "    JOIN ConfigurationTypes CP ON CP.Id = CPJ.ConfigurationType_FK_Id"
					+ "    LEFT JOIN NormAttributeTransactions NAT ON NAT.NormParameter_FK_Id = NP.Id "
					+ "    AND NAT.AuditYear = :year " 
					// + "WHERE (NPT.Name = 'Configuration'  OR NPT.Name = 'Constant') "
					+ "  WHERE NP.Plant_FK_Id = :plantFKId AND (NPT.Name = 'UtilityConsumption'  OR NPT.Name = 'CatChem') " + "GROUP BY " + "   NP.Id,  NP.NormParameterType_FK_Id, "
					+ "    NP.DisplayName, " + "    NP.DisplayOrder, " + "    CP.DisplayName, "
					+ "    NPT.DisplayName, " + "    NPT.DisplayOrder "
					+ "ORDER BY NPT.DisplayOrder, NP.DisplayOrder";

					                          

			Query query = entityManager.createNativeQuery(sql);
			query.setParameter("year", year);
			query.setParameter("plantFKId", plantFKId);

			return query.getResultList();
		} catch (Exception e) {
			throw new RuntimeException("Error fetching data with dynamic view name", e);
		}
	}
	

	
	public AOPMessageVM saveConfigurationData(String year, UUID plantFKId, String version,
			List<VgohtNormConfigurationDTO> vgohtNormConfigurationDTOList, String periodFrom, String periodTo) {
		try {	
			vgohtHelperService.saveConfigurationDataOnlyModified(year, plantFKId, version, vgohtNormConfigurationDTOList, periodFrom, periodTo);
			AOPMessageVM response = new AOPMessageVM();
			response.setCode(200);
			response.setMessage("Configuration saved successfully");
			return response;
		} catch (Exception e) {
			throw new RuntimeException("Error saving configuration data", e);
		}
	}

	public AOPMessageVM calculateNorms(String year, UUID plantFKId, String version, String periodFrom, String periodTo) {
		try {	
			String errorMessage = loadSP(year, plantFKId, version, periodFrom, periodTo);
			if(errorMessage != null ) { 
				throw new RuntimeException("Stored Procedure Error: " + errorMessage);
			}
			AOPMessageVM response = new AOPMessageVM();
			response.setCode(200);
			response.setMessage("Calculate Norms Successfully");
			return response;
		} catch (Exception e) {
			throw new RuntimeException("Error saving configuration data", e);
		}
	}
	
		
	public String loadSP(String year, UUID plantFKId, String version, String periodFrom, String periodTo) {
		Plants plant = plantsRepository.findById(plantFKId).get();
		Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
		Sites site = siteRepository.findById(plant.getSiteFkId()).get();
		// VGOHT_DTA_VGOHT1_NormCalculation
		String procedureName = vertical.getName()+"_"+site.getName()+"_"+  plant.getName() +"_"+"NormCalculation";
		String errorMessage = vgohtHelperService.executeNormCalculationProcedure(plantFKId, year, site.getId(), periodFrom, periodTo, procedureName );
		return errorMessage;
	}


	@Transactional
	public AOPMessageVM saveYearlyValues(String year, UUID plantFKId, List<VgohtNormConfigurationDTO> dtoList, String periodFrom, String periodTo) { 

		try {
			for (VgohtNormConfigurationDTO dto : dtoList) {
				if (dto.getValue() != null) {
					saveYearlyValue(dto.getNormParameterFKId(), year, dto.getValue(), dto.getRemarks());
				}
			}

			
        // // call the norm calculation procedure

        // Plants plant = plantsRepository.findById(plantFKId).get();
		// Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
		// Sites site = siteRepository.findById(plant.getSiteFkId()).get();

		// // VGOHT_DTA_VGOHT1_NormCalculation
		// String procedureName = vertical.getName()+"_"+site.getName()+"_"+  plant.getName() +"_"+"NormCalculation";

		// String errorMessage = executeNormCalculationProcedure(plantFKId, year, site.getId(), periodFrom, periodTo, procedureName );

		// AOPMessageVM aopMessageVM = new AOPMessageVM();

		// if(errorMessage != null ) { 
		// 	aopMessageVM.setCode(422);
		// 	aopMessageVM.setMessage(errorMessage);
		// 	return aopMessageVM;
		// }

		Plants plant = plantsRepository.findById(plantFKId).get();
		Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
		String dependentScreen = aopCalculationUtility.resolveDependentScreen("configuration", vertical.getName());
		aopCalculationUtility.enableCalculateButton(plantFKId.toString(), year, dependentScreen);

		AOPMessageVM response = new AOPMessageVM();
		response.setCode(200);
		response.setMessage("Yearly values saved successfully");
		return response;

		} catch (Exception e) {
			throw new RuntimeException("Error saving yearly values", e);
		}
	}
	private void saveYearlyValue(String normParameterId, String year, String value, String remarks) {
		String sql = """
			MERGE INTO NormAttributeTransactions AS target
			USING (SELECT :normParameterId AS NormParameter_FK_Id,
						:year AS AuditYear) AS source
			ON target.NormParameter_FK_Id = source.NormParameter_FK_Id
			AND target.AuditYear = source.AuditYear
			AND target.AOPMonth = 4
			WHEN MATCHED THEN
				UPDATE SET AttributeValue = :value,
						Remarks = :remarks
			WHEN NOT MATCHED THEN
				INSERT (Id, NormParameter_FK_Id, AuditYear, AOPMonth, AttributeValue, Remarks)
				VALUES (NEWID(), :normParameterId, :year, 4, :value, :remarks);
		""";

		Query query = entityManager.createNativeQuery(sql);
		query.setParameter("normParameterId", normParameterId);
		query.setParameter("year", year);
		query.setParameter("value", value);
		query.setParameter("remarks", remarks);
		query.executeUpdate();
	}

	@Transactional
	public AOPMessageVM saveProductionDemand(String year, UUID plantFKId, List<VgohtNormConfigurationDTO> dtoList) { 

		Plants plant = plantsRepository.findById(plantFKId).get();
		Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();

			for (VgohtNormConfigurationDTO dto : dtoList) {
				
				saveProductionDemandValues(dto.getNormParameterFKId(), year, String.valueOf(dto.getApr()), dto.getRemarks(), 4);
				saveProductionDemandValues(dto.getNormParameterFKId(), year, String.valueOf(dto.getOct()), dto.getRemarks(), 10);
				
			}

			String dependentScreen = aopCalculationUtility.resolveDependentScreen("configuration", vertical.getName());
			aopCalculationUtility.enableCalculateButton(plantFKId.toString(), year, dependentScreen);

		AOPMessageVM response = new AOPMessageVM();
		response.setCode(200);
		response.setMessage("Production demand saved successfully");
		return response;

	

		
	}

	@Transactional
	public List<VgohtNormConfigurationDTO> saveConfigurationDataWithThreeValues(String year, UUID plantFKId, List<VgohtNormConfigurationDTO> dtoList) { 

		Map<String, VgohtNormConfigurationDTO> existingMap = fetchExistingConstantDataWithThreeRecords(year, dtoList);

		List<VgohtNormConfigurationDTO> activeInactiveFailedRecords = validateActiveInactiveValues(dtoList, existingMap);

		List<VgohtNormConfigurationDTO> remarkFailedRecords = validateConstantRemarksWithThreeRecords(dtoList, existingMap);

		List<VgohtNormConfigurationDTO> failedRecords = new ArrayList<>();
		failedRecords.addAll(activeInactiveFailedRecords);
		failedRecords.addAll(remarkFailedRecords);

		Set<String> failedIds = failedRecords.stream().map(VgohtNormConfigurationDTO::getNormParameterFKId).collect(Collectors.toSet());
	
			for (VgohtNormConfigurationDTO dto : dtoList) {
				if (failedIds.contains(dto.getNormParameterFKId())) continue;
				saveConfigurationData(dto.getNormParameterFKId(), year, String.valueOf(dto.getApr()), dto.getRemarks(), 4);
				saveConfigurationData(dto.getNormParameterFKId(), year, String.valueOf(dto.getMay()), dto.getRemarks(), 5);
				saveConfigurationData(dto.getNormParameterFKId(), year, String.valueOf(dto.getJun()), dto.getRemarks(), 6);
			}
			Plants plant = plantsRepository.findById((plantFKId)).get();
	    	Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
	    	String dependentScreen = aopCalculationUtility.resolveDependentScreen("configuration", vertical.getName());
	        aopCalculationUtility.enableCalculateButton(plantFKId.toString(), year, dependentScreen);
		return failedRecords;
	}
	
	@Transactional
	public List<VgohtNormConfigurationDTO> saveConfigurationDataWithTwoValues(String year, UUID plantFKId, List<VgohtNormConfigurationDTO> dtoList) { 

		Map<String, VgohtNormConfigurationDTO> existingMap = fetchExistingConstantData(year, dtoList);

		List<VgohtNormConfigurationDTO> failedRecords = validateConstantRemarks(dtoList, existingMap);

		Set<String> failedIds = failedRecords.stream().map(VgohtNormConfigurationDTO::getNormParameterFKId).collect(Collectors.toSet());
	
			for (VgohtNormConfigurationDTO dto : dtoList) {
				if (failedIds.contains(dto.getNormParameterFKId())) continue;
				saveConfigurationData(dto.getNormParameterFKId(), year, String.valueOf(dto.getApr()), dto.getRemarks(), 4);
				saveConfigurationData(dto.getNormParameterFKId(), year, String.valueOf(dto.getMay()), dto.getRemarks(), 5);
				
			}
			Plants plant = plantsRepository.findById(plantFKId).get();
			Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
			String dependentScreen = aopCalculationUtility.resolveDependentScreen("configuration", vertical.getName());
			aopCalculationUtility.enableCalculateButton(plantFKId.toString(), year, dependentScreen);	
		    
		return failedRecords;
	}


	private void saveProductionDemandValues(String normParameterId, String year, String value, String remarks, int month) {
		String sql = """
			MERGE INTO NormAttributeTransactions AS target
			USING (SELECT :normParameterId AS NormParameter_FK_Id,
						:year AS AuditYear) AS source
			ON target.NormParameter_FK_Id = source.NormParameter_FK_Id
			AND target.AuditYear = source.AuditYear
			AND target.AOPMonth = :month
			WHEN MATCHED THEN
				UPDATE SET AttributeValue = :value,
						Remarks = :remarks
			WHEN NOT MATCHED THEN
				INSERT (Id, NormParameter_FK_Id, AuditYear, AOPMonth, AttributeValue, Remarks)
				VALUES (NEWID(), :normParameterId, :year, :month, :value, :remarks);
		""";

		Query query = entityManager.createNativeQuery(sql);
		query.setParameter("normParameterId", normParameterId);
		query.setParameter("year", year);
		query.setParameter("value", value);
		query.setParameter("remarks", remarks);
		query.setParameter("month", month);
		query.executeUpdate();
	}

	private void saveConfigurationData(String normParameterId, String year, String value, String remarks, int month) {
		String sql = """
			MERGE INTO NormAttributeTransactions AS target
			USING (SELECT :normParameterId AS NormParameter_FK_Id,
						:year AS AuditYear) AS source
			ON target.NormParameter_FK_Id = source.NormParameter_FK_Id
			AND target.AuditYear = source.AuditYear
			AND target.AOPMonth = :month
			WHEN MATCHED THEN
				UPDATE SET AttributeValue = :value,
						Remarks = :remarks
			WHEN NOT MATCHED THEN
				INSERT (Id, NormParameter_FK_Id, AuditYear, AOPMonth, AttributeValue, Remarks)
				VALUES (NEWID(), :normParameterId, :year, :month, :value, :remarks);
		""";

		Query query = entityManager.createNativeQuery(sql);
		query.setParameter("normParameterId", normParameterId);
		query.setParameter("year", year);
		query.setParameter("value", value);
		query.setParameter("remarks", remarks);
		query.setParameter("month", month);
		query.executeUpdate();
	}

	private List<VgohtNormConfigurationDTO> validateConstantRemarks(
			List<VgohtNormConfigurationDTO> dtoList,
			Map<String, VgohtNormConfigurationDTO> existingMap) {

		List<VgohtNormConfigurationDTO> failedRecords = new ArrayList<>();

		for (VgohtNormConfigurationDTO dto : dtoList) {

			VgohtNormConfigurationDTO existing = existingMap.get(dto.getNormParameterFKId());

			double existingApr = (existing != null && existing.getApr() != null) ? existing.getApr() : 0.0;
			double existingOct = (existing != null && existing.getMay() != null) ? existing.getMay() : 0.0;
			double existingJun = (existing != null && existing.getJun() != null) ? existing.getJun() : 0.0;
			String existingRemarks = (existing != null && existing.getRemarks() != null) ? existing.getRemarks().trim() : "";

			double incomingApr = dto.getApr() != null ? dto.getApr() : 0.0;
			double incomingOct = dto.getMay() != null ? dto.getMay() : 0.0;
			double incomingJun = dto.getJun() != null ? dto.getJun() : 0.0;
			String incomingRemarks = dto.getRemarks() != null ? dto.getRemarks().trim() : "";

			boolean aprChanged = Double.compare(incomingApr, existingApr) != 0;
			boolean octChanged = Double.compare(incomingOct, existingOct) != 0;
			boolean junChanged = Double.compare(incomingJun, existingJun) != 0;

			if ((aprChanged || octChanged || junChanged) && incomingRemarks.equals(existingRemarks)) {
				dto.setSaveStatus("FAILED");
				dto.setErrDescription("Please update remarks.");
				failedRecords.add(dto);
			}
		}

		return failedRecords;
	}
	
	private List<VgohtNormConfigurationDTO> validateConstantRemarksWithThreeRecords(
			List<VgohtNormConfigurationDTO> dtoList,
			Map<String, VgohtNormConfigurationDTO> existingMap) {

		List<VgohtNormConfigurationDTO> failedRecords = new ArrayList<>();

		for (VgohtNormConfigurationDTO dto : dtoList) {

			if("FAILED".equalsIgnoreCase(dto.getSaveStatus())) continue;

			VgohtNormConfigurationDTO existing = existingMap.get(dto.getNormParameterFKId());

			double existingApr = (existing != null && existing.getApr() != null) ? existing.getApr() : 0.0;
			double existingOct = (existing != null && existing.getMay() != null) ? existing.getMay() : 0.0;
			double existingJun = (existing != null && existing.getJun() != null) ? existing.getJun() : 0.0;
			String existingRemarks = (existing != null && existing.getRemarks() != null) ? existing.getRemarks().trim() : "";

			double incomingApr = dto.getApr() != null ? dto.getApr() : 0.0;
			double incomingOct = dto.getMay() != null ? dto.getMay() : 0.0;
			double incomingJun = dto.getJun() != null ? dto.getJun() : 0.0;
			String incomingRemarks = dto.getRemarks() != null ? dto.getRemarks().trim() : "";

			boolean aprChanged = Double.compare(incomingApr, existingApr) != 0;
			boolean octChanged = Double.compare(incomingOct, existingOct) != 0;
			boolean junChanged = Double.compare(incomingJun, existingJun) != 0;

			if ((aprChanged || octChanged || junChanged) && incomingRemarks.equals(existingRemarks)) {
				dto.setSaveStatus("FAILED");
				dto.setErrDescription("Please update remarks.");
				failedRecords.add(dto);
			}
		}

		return failedRecords;
	}

	private List<VgohtNormConfigurationDTO> validateActiveInactiveValues(
		List<VgohtNormConfigurationDTO> dtoList,
		Map<String, VgohtNormConfigurationDTO> existingMap) {

	List<VgohtNormConfigurationDTO> failedRecords = new ArrayList<>();

	for (VgohtNormConfigurationDTO dto : dtoList) {

		if("FAILED".equalsIgnoreCase(dto.getSaveStatus())) continue;

		VgohtNormConfigurationDTO existing = existingMap.get(dto.getNormParameterFKId());

		

		if (!"boolean".equalsIgnoreCase(existing.getUOM())) continue;

		if (!((dto.getApr() == null || dto.getApr() == 0.0 || dto.getApr() == 1.0)
			&& (dto.getMay() == null || dto.getMay() == 0.0 || dto.getMay() == 1.0)
			&& (dto.getJun() == null || dto.getJun() == 0.0 || dto.getJun() == 1.0))) {
			dto.setSaveStatus("FAILED");
			dto.setErrDescription("Active/Inactive values must be either 0 or 1");
			failedRecords.add(dto);
		}
	}
	 

	return failedRecords;
}


	// considered april and oct as summer and winter
	private List<VgohtNormConfigurationDTO> validateUtilityConsumptionRemarks(
		List<VgohtNormConfigurationDTO> dtoList,
		Map<String, VgohtNormConfigurationDTO> existingMap) {

	List<VgohtNormConfigurationDTO> failedRecords = new ArrayList<>();

	for (VgohtNormConfigurationDTO dto : dtoList) {

		VgohtNormConfigurationDTO existing = existingMap.get(dto.getNormParameterFKId());

		double existingApr = (existing != null && existing.getApr() != null) ? existing.getApr() : 0.0;
		double existingOct = (existing != null && existing.getOct() != null) ? existing.getOct() : 0.0;
		String existingRemarks = (existing != null && existing.getRemarks() != null) ? existing.getRemarks().trim() : "";

		double incomingApr = dto.getApr() != null ? dto.getApr() : 0.0;
		double incomingOct = dto.getOct() != null ? dto.getOct() : 0.0;
		String incomingRemarks = dto.getRemarks() != null ? dto.getRemarks().trim() : "";

		boolean aprChanged = Double.compare(incomingApr, existingApr) != 0;
		boolean octChanged = Double.compare(incomingOct, existingOct) != 0;

		if ((aprChanged || octChanged) && incomingRemarks.equals(existingRemarks)) {
			dto.setSaveStatus("FAILED");
			dto.setErrDescription("Please update remarks.");
			failedRecords.add(dto);
		}
	}

	return failedRecords;
}

	private Map<String, VgohtNormConfigurationDTO> fetchExistingConstantData(
			String year,
			List<VgohtNormConfigurationDTO> dtoList) {

		List<String> normParameterIds = dtoList.stream()
				.map(VgohtNormConfigurationDTO::getNormParameterFKId)
				.filter(id -> id != null && !id.isEmpty())
				.collect(Collectors.toList());

		if (normParameterIds.isEmpty()) {
			return new HashMap<>();
		}

		String inClause = normParameterIds.stream()
				.map(id -> "'" + id + "'")
				.collect(Collectors.joining(", "));

		String sql = "SELECT NP.Id, " +
				"MAX(CASE WHEN NAT.AOPMonth = 4 THEN NAT.AttributeValue END) AS Apr, " +
				"MAX(CASE WHEN NAT.AOPMonth = 5 THEN NAT.AttributeValue END) AS May, " +
				"MAX(CASE WHEN NAT.AOPMonth = 6 THEN NAT.AttributeValue END) AS Jun, " +
				"MAX(NAT.Remarks) AS Remarks " +
				"FROM NormParameters NP " +
				"LEFT JOIN NormAttributeTransactions NAT " +
				"    ON NAT.NormParameter_FK_Id = NP.Id " +
				"    AND NAT.AuditYear = :year " +
				"WHERE NP.Id IN (" + inClause + ") " +
				"GROUP BY NP.Id";

		Query query = entityManager.createNativeQuery(sql);
		query.setParameter("year", year);

		@SuppressWarnings("unchecked")
		List<Object[]> results = query.getResultList();
		Map<String, VgohtNormConfigurationDTO> existingMap = new HashMap<>();

		for (Object[] row : results) {
			VgohtNormConfigurationDTO existing = new VgohtNormConfigurationDTO();
			existing.setNormParameterFKId(row[0] != null ? row[0].toString() : "");
			existing.setApr(parseDouble(row[1]));
			existing.setMay(parseDouble(row[2]));
			existing.setJun(parseDouble(row[3]));
			existing.setRemarks(row[4] != null ? row[4].toString() : "");
			existingMap.put(existing.getNormParameterFKId(), existing);
		}

		return existingMap;
	}

	private Map<String, VgohtNormConfigurationDTO> fetchExistingConstantDataWithThreeRecords(
			String year,
			List<VgohtNormConfigurationDTO> dtoList) {

		List<String> normParameterIds = dtoList.stream()
				.map(VgohtNormConfigurationDTO::getNormParameterFKId)
				.filter(id -> id != null && !id.isEmpty())
				.collect(Collectors.toList());

		if (normParameterIds.isEmpty()) {
			return new HashMap<>();
		}

		String inClause = normParameterIds.stream()
				.map(id -> "'" + id + "'")
				.collect(Collectors.joining(", "));

		String sql = "SELECT NP.Id, " +
				"MAX(CASE WHEN NAT.AOPMonth = 4 THEN NAT.AttributeValue END) AS Apr, " +
				"MAX(CASE WHEN NAT.AOPMonth = 5 THEN NAT.AttributeValue END) AS May, " +
				"MAX(CASE WHEN NAT.AOPMonth = 6 THEN NAT.AttributeValue END) AS Jun, " +
				"MAX(NAT.Remarks) AS Remarks, " +
				"MAX(NP.Type) AS Type " +
				"FROM NormParameters NP " +
				"LEFT JOIN NormAttributeTransactions NAT " +
				"    ON NAT.NormParameter_FK_Id = NP.Id " +
				"    AND NAT.AuditYear = :year " +
				"WHERE NP.Id IN (" + inClause + ") " +
				"GROUP BY NP.Id";

		Query query = entityManager.createNativeQuery(sql);
		query.setParameter("year", year);

		@SuppressWarnings("unchecked")
		List<Object[]> results = query.getResultList();
		Map<String, VgohtNormConfigurationDTO> existingMap = new HashMap<>();

		for (Object[] row : results) {
			VgohtNormConfigurationDTO existing = new VgohtNormConfigurationDTO();
			existing.setNormParameterFKId(row[0] != null ? row[0].toString() : "");
			existing.setApr(parseDouble(row[1]));
			existing.setMay(parseDouble(row[2]));
			existing.setJun(parseDouble(row[3]));
			existing.setRemarks(row[4] != null ? row[4].toString() : "");
			existing.setType(row[5] != null ? row[5].toString() : "");
			existingMap.put(existing.getNormParameterFKId(), existing);
		}

		return existingMap;
	}

	private Map<String, VgohtNormConfigurationDTO> fetchExistingUtilityConsumptionData(
		String year,
		List<VgohtNormConfigurationDTO> dtoList) {

	List<String> normParameterIds = dtoList.stream()
			.map(VgohtNormConfigurationDTO::getNormParameterFKId)
			.filter(id -> id != null && !id.isEmpty())
			.collect(Collectors.toList());

	if (normParameterIds.isEmpty()) {
		return new HashMap<>();
	}

	String inClause = normParameterIds.stream()
			.map(id -> "'" + id + "'")
			.collect(Collectors.joining(", "));

	String sql = "SELECT NP.Id, " +
			"MAX(CASE WHEN NAT.AOPMonth = 4 THEN NAT.AttributeValue END) AS Apr, " +
			"MAX(CASE WHEN NAT.AOPMonth = 10 THEN NAT.AttributeValue END) AS Oct, " +
			"MAX(NAT.Remarks) AS Remarks " +
			"FROM NormParameters NP " +
			"LEFT JOIN NormAttributeTransactions NAT " +
			"    ON NAT.NormParameter_FK_Id = NP.Id " +
			"    AND NAT.AuditYear = :year " +
			"WHERE NP.Id IN (" + inClause + ") " +
			"GROUP BY NP.Id";

	Query query = entityManager.createNativeQuery(sql);
	query.setParameter("year", year);

	@SuppressWarnings("unchecked")
	List<Object[]> results = query.getResultList();
	Map<String, VgohtNormConfigurationDTO> existingMap = new HashMap<>();

	for (Object[] row : results) {
		VgohtNormConfigurationDTO existing = new VgohtNormConfigurationDTO();
		existing.setNormParameterFKId(row[0] != null ? row[0].toString() : "");
		existing.setApr(parseDouble(row[1]));
		existing.setOct(parseDouble(row[2]));
		existing.setRemarks(row[3] != null ? row[3].toString() : "");
		existingMap.put(existing.getNormParameterFKId(), existing);
	}

	return existingMap;
}


	@Transactional
	public AOPMessageVM importYearlyValues(
			String year,
			UUID plantFKId,
			String periodFrom,
			String periodTo,
			MultipartFile file
	) {

		try (Workbook workbook = new XSSFWorkbook(file.getInputStream())) {

			Sheet sheet = workbook.getSheetAt(0);

			if (sheet == null || sheet.getPhysicalNumberOfRows() == 0) {
				throw new RuntimeException("Excel sheet is empty");
			}

			// ✅ Read header
			Row headerRow = sheet.getRow(0);
			Map<String, Integer> headerMap = getHeaderMap(headerRow);

			// ✅ Validate required headers
			validateHeaders(headerMap);

			// ✅ Preload parameter mapping (Performance Optimization 🔥)
			Map<String, String> parameterMap = getNormParameterMap(plantFKId);

			List<VgohtNormConfigurationDTO> dtoList = new ArrayList<>();

			// ✅ Read data rows
			for (int i = 1; i <= sheet.getLastRowNum(); i++) {

				Row row = sheet.getRow(i);
				if (row == null) continue;

				String parameterName = getCellString(getCell(row, headerMap, "parameter"));
				String value = getCellString(getCell(row, headerMap, "value"));
				String remarks = getCellString(getCell(row, headerMap, "remarks"));

				if (parameterName.isEmpty()) continue;

				// ✅ Map name → ID
				String normParameterId = parameterMap.get(parameterName.toLowerCase());

				if (normParameterId == null) {
					throw new RuntimeException("Invalid Parameter at row " + (i + 1) + ": " + parameterName);
				}

				VgohtNormConfigurationDTO dto = new VgohtNormConfigurationDTO();
				dto.setNormParameterFKId(normParameterId);
				dto.setProductName(parameterName);
				dto.setValue(value);
				dto.setRemarks(remarks);

				dtoList.add(dto);
			}

			// ✅ Call existing save method
			return saveYearlyValues(year, plantFKId, dtoList, periodFrom, periodTo);

		} catch (Exception e) {
			throw new RuntimeException("Error importing yearly values: " + e.getMessage(), e);
		}
	}

	@Transactional
	public AOPMessageVM saveMonthlyValues(
			String year,
			UUID plantFKId,
			List<VgohtNormConfigurationDTO> dtoList,
			String periodFrom,
			String periodTo) {

		try {

			for (VgohtNormConfigurationDTO dto : dtoList) {

				saveMonthlyValue(dto.getNormParameterFKId(), year, 4, dto.getApr(), dto.getRemarks());
				saveMonthlyValue(dto.getNormParameterFKId(), year, 5, dto.getMay(), dto.getRemarks());
				saveMonthlyValue(dto.getNormParameterFKId(), year, 6, dto.getJun(), dto.getRemarks());
				saveMonthlyValue(dto.getNormParameterFKId(), year, 7, dto.getJul(), dto.getRemarks());
				saveMonthlyValue(dto.getNormParameterFKId(), year, 8, dto.getAug(), dto.getRemarks());
				saveMonthlyValue(dto.getNormParameterFKId(), year, 9, dto.getSep(), dto.getRemarks());
				saveMonthlyValue(dto.getNormParameterFKId(), year, 10, dto.getOct(), dto.getRemarks());
				saveMonthlyValue(dto.getNormParameterFKId(), year, 11, dto.getNov(), dto.getRemarks());
				saveMonthlyValue(dto.getNormParameterFKId(), year, 12, dto.getDec(), dto.getRemarks());
				saveMonthlyValue(dto.getNormParameterFKId(), year, 1, dto.getJan(), dto.getRemarks());
				saveMonthlyValue(dto.getNormParameterFKId(), year, 2, dto.getFeb(), dto.getRemarks());
				saveMonthlyValue(dto.getNormParameterFKId(), year, 3, dto.getMar(), dto.getRemarks());
			}

			Plants plant = plantsRepository.findById(plantFKId).get();
			Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
			String dependentScreen = aopCalculationUtility.resolveDependentScreen("configuration", vertical.getName());
			aopCalculationUtility.enableCalculateButton(plantFKId.toString(), year, dependentScreen);

			AOPMessageVM response = new AOPMessageVM();
			response.setCode(200);
			response.setMessage("Monthly values saved successfully");

			return response;

		} catch (Exception e) {
			throw new RuntimeException("Error saving monthly values", e);
		}
	}


	private void saveMonthlyValue(
			String normParameterId,
			String year,
			Integer month,
			Double value,
			String remarks) {

		if (value == null) {
			return;
		}

		String sql = """
			MERGE INTO NormAttributeTransactions AS target
			USING (
				SELECT
					:normParameterId AS NormParameter_FK_Id,
					:year AS AuditYear,
					:month AS AOPMonth
			) AS source

			ON target.NormParameter_FK_Id = source.NormParameter_FK_Id
			AND target.AuditYear = source.AuditYear
			AND target.AOPMonth = source.AOPMonth

			WHEN MATCHED THEN
				UPDATE SET
					AttributeValue = :value,
					Remarks = :remarks

			WHEN NOT MATCHED THEN
				INSERT (
					Id,
					NormParameter_FK_Id,
					AuditYear,
					AOPMonth,
					AttributeValue,
					Remarks
				)
				VALUES (
					NEWID(),
					:normParameterId,
					:year,
					:month,
					:value,
					:remarks
				);
			""";

		Query query = entityManager.createNativeQuery(sql);

		query.setParameter("normParameterId", normParameterId);
		query.setParameter("year", year);
		query.setParameter("month", month);
		query.setParameter("value", value);
		query.setParameter("remarks", remarks);

		query.executeUpdate();
	}

	
	@Transactional
	public AOPMessageVM importMonthlyValues(
			String year,
			UUID plantFKId,
			String periodFrom,
			String periodTo,
			MultipartFile file) {

		try (Workbook workbook = new XSSFWorkbook(file.getInputStream())) {

			Sheet sheet = workbook.getSheetAt(0);

			if (sheet == null || sheet.getPhysicalNumberOfRows() == 0) {
				throw new RuntimeException("Excel sheet is empty");
			}

			Row headerRow = sheet.getRow(0);
			Map<String, Integer> headerMap = getHeaderMap(headerRow);

			validateMonthlyHeaders(headerMap);

			Map<String, String> parameterMap = getNormParameterMap(plantFKId);

			List<VgohtNormConfigurationDTO> dtoList = new ArrayList<>();

			for (int i = 1; i <= sheet.getLastRowNum(); i++) {

				Row row = sheet.getRow(i);

				if (row == null) {
					continue;
				}

				String parameterName =
						getCellString(getCell(row, headerMap, "parameter"));

				if (parameterName.isEmpty()) {
					continue;
				}

				String normParameterId =
						parameterMap.get(parameterName.toLowerCase());

				if (normParameterId == null) {
					throw new RuntimeException(
							"Invalid Parameter at row " + (i + 1) + " : " + parameterName);
				}

				VgohtNormConfigurationDTO dto = new VgohtNormConfigurationDTO();

				dto.setNormParameterFKId(normParameterId);
				dto.setProductName(parameterName);

				dto.setApr(getCellDouble(getCell(row, headerMap, "apr")));
				dto.setMay(getCellDouble(getCell(row, headerMap, "may")));
				dto.setJun(getCellDouble(getCell(row, headerMap, "jun")));
				dto.setJul(getCellDouble(getCell(row, headerMap, "jul")));
				dto.setAug(getCellDouble(getCell(row, headerMap, "aug")));
				dto.setSep(getCellDouble(getCell(row, headerMap, "sep")));
				dto.setOct(getCellDouble(getCell(row, headerMap, "oct")));
				dto.setNov(getCellDouble(getCell(row, headerMap, "nov")));
				dto.setDec(getCellDouble(getCell(row, headerMap, "dec")));
				dto.setJan(getCellDouble(getCell(row, headerMap, "jan")));
				dto.setFeb(getCellDouble(getCell(row, headerMap, "feb")));
				dto.setMar(getCellDouble(getCell(row, headerMap, "mar")));

				dto.setRemarks(
						getCellString(getCell(row, headerMap, "remarks")));

				dtoList.add(dto);
			}

			return saveMonthlyValue(
					year,
					plantFKId,
					dtoList,
					periodFrom,
					periodTo);

		} catch (Exception e) {
			throw new RuntimeException(
					"Error importing monthly values : " + e.getMessage(), e);
		}
	}

	private void validateMonthlyHeaders(Map<String, Integer> headerMap) {

		List<String> requiredHeaders = new ArrayList<>();
		java.util.Collections.addAll(requiredHeaders,
				"parameter",
				"apr",
				"may",
				"jun",
				"jul",
				"aug",
				"sep",
				"oct",
				"nov",
				"dec",
				"jan",
				"feb",
				"mar",
				"remarks"
		);

		for (String header : requiredHeaders) {

			if (!headerMap.containsKey(header.toLowerCase())) {
				throw new RuntimeException(
						"Missing required column: " + header);
			}
		}
	}

	public AOPMessageVM saveMonthlyValue(
			String year,
			UUID plantFKId,
			List<VgohtNormConfigurationDTO> dtoList,
			String periodFrom,
			String periodTo) {

		for (VgohtNormConfigurationDTO dto : dtoList) {

			saveMonth(dto.getNormParameterFKId(), year, 4, dto.getApr(), dto.getRemarks());
			saveMonth(dto.getNormParameterFKId(), year, 5, dto.getMay(), dto.getRemarks());
			saveMonth(dto.getNormParameterFKId(), year, 6, dto.getJun(), dto.getRemarks());
			saveMonth(dto.getNormParameterFKId(), year, 7, dto.getJul(), dto.getRemarks());
			saveMonth(dto.getNormParameterFKId(), year, 8, dto.getAug(), dto.getRemarks());
			saveMonth(dto.getNormParameterFKId(), year, 9, dto.getSep(), dto.getRemarks());
			saveMonth(dto.getNormParameterFKId(), year, 10, dto.getOct(), dto.getRemarks());
			saveMonth(dto.getNormParameterFKId(), year, 11, dto.getNov(), dto.getRemarks());
			saveMonth(dto.getNormParameterFKId(), year, 12, dto.getDec(), dto.getRemarks());
			saveMonth(dto.getNormParameterFKId(), year, 1, dto.getJan(), dto.getRemarks());
			saveMonth(dto.getNormParameterFKId(), year, 2, dto.getFeb(), dto.getRemarks());
			saveMonth(dto.getNormParameterFKId(), year, 3, dto.getMar(), dto.getRemarks());
		}

		Plants plant = plantsRepository.findById(plantFKId).get();
		Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
		String dependentScreen = aopCalculationUtility.resolveDependentScreen("configuration", vertical.getName());
		aopCalculationUtility.enableCalculateButton(plantFKId.toString(), year, dependentScreen);

		AOPMessageVM vm = new AOPMessageVM();
		vm.setCode(200);
		vm.setMessage("Monthly values imported successfully");
		return vm;
	}

	private void saveMonth(String normParameterId,
                       String year,
                       Integer month,
                       Double value,
                       String remarks) {

    String sql = """
        MERGE INTO NormAttributeTransactions AS target
        USING (
            SELECT :normParameterId AS NormParameter_FK_Id,
                   :year AS AuditYear,
                   :month AS AOPMonth
        ) AS source
        ON target.NormParameter_FK_Id = source.NormParameter_FK_Id
        AND target.AuditYear = source.AuditYear
        AND target.AOPMonth = source.AOPMonth

        WHEN MATCHED THEN
            UPDATE SET
                AttributeValue = :value,
                Remarks = :remarks

        WHEN NOT MATCHED THEN
            INSERT (
                Id,
                NormParameter_FK_Id,
                AuditYear,
                AOPMonth,
                AttributeValue,
                Remarks
            )
            VALUES (
                NEWID(),
                :normParameterId,
                :year,
                :month,
                :value,
                :remarks
            );
        """;

    entityManager.createNativeQuery(sql)
            .setParameter("normParameterId", normParameterId)
            .setParameter("year", year)
            .setParameter("month", month)
            .setParameter("value", value)
            .setParameter("remarks", remarks)
            .executeUpdate();
}
	public AOPMessageVM getMonthlyValues(String year, UUID plantFKId) {

		try {

			String sql = """
				SELECT
					NP.Id AS NormParameter_FK_Id,
					NP.DisplayName,

					MAX(CASE WHEN NAT.AOPMonth = 4 THEN NAT.AttributeValue END) AS Apr,
					MAX(CASE WHEN NAT.AOPMonth = 5 THEN NAT.AttributeValue END) AS May,
					MAX(CASE WHEN NAT.AOPMonth = 6 THEN NAT.AttributeValue END) AS Jun,
					MAX(CASE WHEN NAT.AOPMonth = 7 THEN NAT.AttributeValue END) AS Jul,
					MAX(CASE WHEN NAT.AOPMonth = 8 THEN NAT.AttributeValue END) AS Aug,
					MAX(CASE WHEN NAT.AOPMonth = 9 THEN NAT.AttributeValue END) AS Sep,
					MAX(CASE WHEN NAT.AOPMonth = 10 THEN NAT.AttributeValue END) AS Oct,
					MAX(CASE WHEN NAT.AOPMonth = 11 THEN NAT.AttributeValue END) AS Nov,
					MAX(CASE WHEN NAT.AOPMonth = 12 THEN NAT.AttributeValue END) AS Dec,
					MAX(CASE WHEN NAT.AOPMonth = 1 THEN NAT.AttributeValue END) AS Jan,
					MAX(CASE WHEN NAT.AOPMonth = 2 THEN NAT.AttributeValue END) AS Feb,
					MAX(CASE WHEN NAT.AOPMonth = 3 THEN NAT.AttributeValue END) AS Mar,

					MAX(NAT.Remarks) AS Remarks,
					NP.UOM,
					MAX(NPT.DisplayName) AS NormParameterTypeDisplayName,
					NP.Type

				FROM NormParameters NP
				JOIN NormParameterType NPT
					ON NP.NormParameterType_FK_Id = NPT.Id

				LEFT JOIN NormAttributeTransactions NAT
					ON NAT.NormParameter_FK_Id = NP.Id
					AND NAT.AuditYear = :year

				WHERE NP.Plant_FK_Id = :plantFKId
					AND NPT.Name = 'Manual Entry'

				GROUP BY
					NP.Id,
					NP.DisplayName,
					NP.DisplayOrder,
					NP.UOM,
					NP.Type

				ORDER BY NP.DisplayOrder
				""";

			Query query = entityManager.createNativeQuery(sql);
			query.setParameter("year", year);
			query.setParameter("plantFKId", plantFKId);

			List<Object[]> resultList = query.getResultList();
			List<VgohtNormConfigurationDTO> dtoList = new ArrayList<>();

			for (Object[] row : resultList) {

				VgohtNormConfigurationDTO dto = new VgohtNormConfigurationDTO();

				dto.setNormParameterFKId(row[0] != null ? row[0].toString() : "");
				dto.setProductName(row[1] != null ? row[1].toString() : "");

				dto.setApr(parseDouble(row[2]));
				dto.setMay(parseDouble(row[3]));
				dto.setJun(parseDouble(row[4]));
				dto.setJul(parseDouble(row[5]));
				dto.setAug(parseDouble(row[6]));
				dto.setSep(parseDouble(row[7]));
				dto.setOct(parseDouble(row[8]));
				dto.setNov(parseDouble(row[9]));
				dto.setDec(parseDouble(row[10]));
				dto.setJan(parseDouble(row[11]));
				dto.setFeb(parseDouble(row[12]));
				dto.setMar(parseDouble(row[13]));

				dto.setRemarks(row[14] != null ? row[14].toString() : "");
				dto.setUOM(row[15] != null ? row[15].toString() : "");
				dto.setTypeDisplayName(row[16] != null ? row[16].toString() : "");
				dto.setType(row[17] != null ? row[17].toString() : "");

				dtoList.add(dto);
			}

			AOPMessageVM response = new AOPMessageVM();
			response.setCode(200);
			response.setData(dtoList);
			response.setMessage("Monthly values fetched successfully");

			return response;

		} catch (Exception e) {
			throw new RuntimeException("Failed to fetch monthly values", e);
		}
	}

	public AOPMessageVM getProductionDemand(String year, UUID plantFKId) {

		try {

			String sql = """
				SELECT
					NP.Id AS NormParameter_FK_Id,
					NP.DisplayName,

					MAX(CASE WHEN NAT.AOPMonth = 4 THEN NAT.AttributeValue END) AS Apr,
					MAX(CASE WHEN NAT.AOPMonth = 10 THEN NAT.AttributeValue END) AS Oct,

					MAX(NAT.Remarks) AS Remarks,
					NP.UOM,
					MAX(NPT.DisplayName) AS NormParameterTypeDisplayName,
					NP.Type

				FROM NormParameters NP
				JOIN NormParameterType NPT
					ON NP.NormParameterType_FK_Id = NPT.Id

				LEFT JOIN NormAttributeTransactions NAT
					ON NAT.NormParameter_FK_Id = NP.Id
					AND NAT.AuditYear = :year

				WHERE NP.Plant_FK_Id = :plantFKId
					AND NPT.Name = 'Production Demand'

				GROUP BY
					NP.Id,
					NP.DisplayName,
					NP.DisplayOrder,
					NP.UOM,
					NP.Type

				ORDER BY NP.DisplayOrder
				""";

			Query query = entityManager.createNativeQuery(sql);
			query.setParameter("year", year);
			query.setParameter("plantFKId", plantFKId);

			List<Object[]> resultList = query.getResultList();
			List<VgohtNormConfigurationDTO> dtoList = new ArrayList<>();

			for (Object[] row : resultList) {

				VgohtNormConfigurationDTO dto = new VgohtNormConfigurationDTO();

				dto.setNormParameterFKId(row[0] != null ? row[0].toString() : "");
				dto.setProductName(row[1] != null ? row[1].toString() : "");

				dto.setApr(parseDouble(row[2]));
				dto.setOct(parseDouble(row[3]));

				dto.setRemarks(row[4] != null ? row[4].toString() : "");
				dto.setUOM(row[5] != null ? row[5].toString() : "");
				dto.setTypeDisplayName(row[6] != null ? row[6].toString() : "");
				dto.setType(row[7] != null ? row[7].toString() : "");

				dtoList.add(dto);
			}

			AOPMessageVM response = new AOPMessageVM();
			response.setCode(200);
			response.setData(dtoList);
			response.setMessage("Monthly values fetched successfully");

			return response;

		} catch (Exception e) {
			throw new RuntimeException("Failed to fetch monthly values", e);
		}
	}

	public AOPMessageVM getConfigurationDataWithThreeValues(String year, UUID plantFKId) {

		try {

			String sql = """
				SELECT
					NP.Id AS NormParameter_FK_Id,
					NP.DisplayName,

					MAX(CASE WHEN NAT.AOPMonth = 4 THEN NAT.AttributeValue END) AS Apr,
					MAX(CASE WHEN NAT.AOPMonth = 5 THEN NAT.AttributeValue END) AS May,
					MAX(CASE WHEN NAT.AOPMonth = 6 THEN NAT.AttributeValue END) AS Jun,
					MAX(NAT.Remarks) AS Remarks,
					NP.UOM,
					MAX(NPT.DisplayName) AS NormParameterTypeDisplayName,
					NP.Type

				FROM NormParameters NP
				JOIN NormParameterType NPT
					ON NP.NormParameterType_FK_Id = NPT.Id

				LEFT JOIN NormAttributeTransactions NAT
					ON NAT.NormParameter_FK_Id = NP.Id
					AND NAT.AuditYear = :year

				WHERE NP.Plant_FK_Id = :plantFKId
					AND NPT.Name = 'Constant'

				GROUP BY
					NP.Id,
					NP.DisplayName,
					NP.DisplayOrder,
					NP.UOM,
					NP.Type

				ORDER BY NP.DisplayOrder
				""";

			Query query = entityManager.createNativeQuery(sql);
			query.setParameter("year", year);
			query.setParameter("plantFKId", plantFKId);

			List<Object[]> resultList = query.getResultList();
			List<VgohtNormConfigurationDTO> dtoList = new ArrayList<>();

			for (Object[] row : resultList) {

				VgohtNormConfigurationDTO dto = new VgohtNormConfigurationDTO();

				dto.setNormParameterFKId(row[0] != null ? row[0].toString() : "");
				dto.setProductName(row[1] != null ? row[1].toString() : "");

				dto.setApr(parseDouble(row[2]));
				dto.setMay(parseDouble(row[3]));
				dto.setJun(parseDouble(row[4]));
				dto.setRemarks(row[5] != null ? row[5].toString() : "");
				dto.setUOM(row[6] != null ? row[6].toString() : "");
				dto.setTypeDisplayName(row[7] != null ? row[7].toString() : "");
				dto.setType(row[8] != null ? row[8].toString() : "");

				dtoList.add(dto);
			}

			AOPMessageVM response = new AOPMessageVM();
			response.setCode(200);
			response.setData(dtoList);
			response.setMessage("Monthly values fetched successfully");
			return response;

		} catch (Exception e) {
			throw new RuntimeException("Failed to fetch monthly values", e);
		}
	}
	
	public AOPMessageVM getConfigurationDataWithTwoValues(String year, UUID plantFKId) {

		try {

			String sql = """
				SELECT
					NP.Id AS NormParameter_FK_Id,
					NP.DisplayName,

					MAX(CASE WHEN NAT.AOPMonth = 4 THEN NAT.AttributeValue END) AS Apr,
					MAX(CASE WHEN NAT.AOPMonth = 5 THEN NAT.AttributeValue END) AS May,

					MAX(NAT.Remarks) AS Remarks,
					NP.UOM,
					MAX(NPT.DisplayName) AS NormParameterTypeDisplayName,
					NP.Type

				FROM NormParameters NP
				JOIN NormParameterType NPT
					ON NP.NormParameterType_FK_Id = NPT.Id

				LEFT JOIN NormAttributeTransactions NAT
					ON NAT.NormParameter_FK_Id = NP.Id
					AND NAT.AuditYear = :year

				WHERE NP.Plant_FK_Id = :plantFKId
					AND NPT.Name = 'Constant'

				GROUP BY
					NP.Id,
					NP.DisplayName,
					NP.DisplayOrder,
					NP.UOM,
					NP.Type

				ORDER BY NP.DisplayOrder
				""";

			Query query = entityManager.createNativeQuery(sql);
			query.setParameter("year", year);
			query.setParameter("plantFKId", plantFKId);

			List<Object[]> resultList = query.getResultList();
			List<VgohtNormConfigurationDTO> dtoList = new ArrayList<>();

			for (Object[] row : resultList) {

				VgohtNormConfigurationDTO dto = new VgohtNormConfigurationDTO();

				dto.setNormParameterFKId(row[0] != null ? row[0].toString() : "");
				dto.setProductName(row[1] != null ? row[1].toString() : "");

				dto.setApr(parseDouble(row[2]));
				dto.setMay(parseDouble(row[3]));

				dto.setRemarks(row[4] != null ? row[4].toString() : "");
				dto.setUOM(row[5] != null ? row[5].toString() : "");
				dto.setTypeDisplayName(row[6] != null ? row[6].toString() : "");
				dto.setType(row[7] != null ? row[7].toString() : "");

				dtoList.add(dto);
			}

			AOPMessageVM response = new AOPMessageVM();
			response.setCode(200);
			response.setData(dtoList);
			response.setMessage("Monthly values fetched successfully");

			return response;

		} catch (Exception e) {
			throw new RuntimeException("Failed to fetch monthly values", e);
		}
	}


	public Double parseDouble(Object value) {

		if (value == null) {
			return 0.0;
		}

		try {
			return Double.parseDouble(value.toString().trim());
		} catch (Exception e) {
			return 0.0;
		}
	}
	
	public AOPMessageVM getYearlyValues(String year, UUID plantFKId) {

		try {

			Plants plant = plantsRepository.findById(plantFKId).get();
			Sites site = siteRepository.findById(plant.getSiteFkId()).get();
			Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();

			String procedureName = vertical.getName()+ "_GetConstantData";

			List<VgohtNormConfigurationDTO> dtoList = new ArrayList<>();

			// 1. Check whether the stored procedure Crude_GetConstantData exists
			boolean spExists = checkStoredProcedureExists(procedureName);

			if (spExists) {
				// 2a. SP path: execute Crude_GetConstantData
				String spSql = "EXEC " +  "[" + procedureName + "]" + " @plantId = ?, @aopYear = ?";
				dtoList = jdbcTemplate.query(spSql, (rs, rowNum) -> {
					VgohtNormConfigurationDTO dto = new VgohtNormConfigurationDTO();
					dto.setNormParameterFKId(rs.getString("NormParameter_FK_Id") != null ? rs.getString("NormParameter_FK_Id") : null);
					dto.setProductName(rs.getString("DisplayName") != null ? rs.getString("DisplayName") : null);
					String rawValue = rs.getString("value");
					if (rawValue != null && !rawValue.trim().isEmpty()) {
						try {
							dto.setValue(new BigDecimal(rawValue.trim()).toPlainString());
						} catch (NumberFormatException e) {
							dto.setValue(rawValue.trim());
						}
					} else {
						dto.setValue("");
					}
					dto.setRemarks(rs.getString("remarks") != null ? rs.getString("remarks") : null);
					dto.setUOM(rs.getString("UOM") != null ? rs.getString("UOM") : null);
					dto.setTypeDisplayName(rs.getString("NormParameterTypeDisplayName") != null ? rs.getString("NormParameterTypeDisplayName") : null);
					dto.setType(rs.getString("Type") != null ? rs.getString("Type") : null);
					return dto;
				}, plantFKId.toString(), year);

			} else {
				// 2b. Fallback: execute existing Java query (unchanged behavior)
				String sql = """
					SELECT NP.Id AS NormParameter_FK_Id,
						NP.DisplayName,
						MAX(NAT.AttributeValue) AS value,
						MAX(NAT.Remarks) AS remarks,
						NP.UOM,
						MAX(NPT.DisplayName) AS NormParameterTypeDisplayName,
						NP.Type
					FROM NormParameters NP
					JOIN NormParameterType NPT on NP.NormParameterType_FK_Id = NPT.Id
					LEFT JOIN NormAttributeTransactions NAT
						ON NAT.NormParameter_FK_Id = NP.Id
						AND NAT.AuditYear = :year
						AND NAT.AOPMonth = 4
					WHERE NP.Plant_FK_Id = :plantFKId AND NPT.Name = 'Constant'
					GROUP BY NP.Id, NP.DisplayName, NP.DisplayOrder, NP.UOM, NP.Type
					ORDER BY NP.DisplayOrder
				""";

				Query query = entityManager.createNativeQuery(sql);
				query.setParameter("year", year);
				query.setParameter("plantFKId", plantFKId);

				List<Object[]> resultList = query.getResultList();

				for (Object[] row : resultList) {
					VgohtNormConfigurationDTO dto = new VgohtNormConfigurationDTO();
					dto.setNormParameterFKId(row[0] != null ? row[0].toString() : null);
					dto.setProductName(row[1] != null ? row[1].toString() : "");
					if (row[2] != null) {
						String rawValue = row[2].toString().trim();
						try {
							dto.setValue(new BigDecimal(rawValue).toPlainString());
						} catch (NumberFormatException e) {
							dto.setValue(rawValue);
						}
					} else {
						dto.setValue("");
					}
					dto.setRemarks(row[3] != null ? row[3].toString() : "");
					dto.setUOM(row[4] != null ? row[4].toString() : "");
					dto.setTypeDisplayName(row[5] != null ? row[5].toString() : "");
					dto.setType(row[6] != null ? row[6].toString() : "");
					dtoList.add(dto);
				}
			}

			AOPMessageVM response = new AOPMessageVM();
			response.setCode(200);
			response.setData(dtoList);
			response.setMessage("Yearly values fetched successfully");

			return response;

		} catch (Exception e) {
			// System.out.println(e);
			throw new RuntimeException("Failed to fetch yearly values", e);
		}
	}


	private boolean checkStoredProcedureExists(String procedureName) {
		String checkSql = "SELECT CASE WHEN OBJECT_ID(?, 'P') IS NOT NULL THEN 1 ELSE 0 END";
		Integer result = jdbcTemplate.queryForObject(checkSql, Integer.class, procedureName);
		return result != null && result == 1;
	}

	public byte[] exportMonthlyValues(String year, UUID plantFKId) {

		AOPMessageVM response = getMonthlyValues(year, plantFKId);

		List<VgohtNormConfigurationDTO> data =
				(List<VgohtNormConfigurationDTO>) response.getData();

		try (Workbook workbook = new XSSFWorkbook();
			ByteArrayOutputStream out = new ByteArrayOutputStream()) {

			Sheet sheet = workbook.createSheet("Norms Basis Monthly");

			// Header
			Row header = sheet.createRow(0);

			header.createCell(0).setCellValue("Type");
			header.createCell(1).setCellValue("Parameter");
			header.createCell(2).setCellValue("UOM");

			header.createCell(3).setCellValue("Apr");
			header.createCell(4).setCellValue("May");
			header.createCell(5).setCellValue("Jun");
			header.createCell(6).setCellValue("Jul");
			header.createCell(7).setCellValue("Aug");
			header.createCell(8).setCellValue("Sep");
			header.createCell(9).setCellValue("Oct");
			header.createCell(10).setCellValue("Nov");
			header.createCell(11).setCellValue("Dec");
			header.createCell(12).setCellValue("Jan");
			header.createCell(13).setCellValue("Feb");
			header.createCell(14).setCellValue("Mar");

			header.createCell(15).setCellValue("Remarks");

			// Data
			int rowIdx = 1;

			for (VgohtNormConfigurationDTO dto : data) {

				Row row = sheet.createRow(rowIdx++);

				row.createCell(0).setCellValue(dto.getType());
				row.createCell(1).setCellValue(dto.getProductName());
				row.createCell(2).setCellValue(dto.getUOM());

				row.createCell(3).setCellValue(dto.getApr());
				row.createCell(4).setCellValue(dto.getMay());
				row.createCell(5).setCellValue(dto.getJun());
				row.createCell(6).setCellValue(dto.getJul());
				row.createCell(7).setCellValue(dto.getAug());
				row.createCell(8).setCellValue(dto.getSep());
				row.createCell(9).setCellValue(dto.getOct());
				row.createCell(10).setCellValue(dto.getNov());
				row.createCell(11).setCellValue(dto.getDec());
				row.createCell(12).setCellValue(dto.getJan());
				row.createCell(13).setCellValue(dto.getFeb());
				row.createCell(14).setCellValue(dto.getMar());

				row.createCell(15).setCellValue(dto.getRemarks());
			}

			// Auto-size columns
			for (int i = 0; i <= 15; i++) {
				sheet.autoSizeColumn(i);
			}

			workbook.write(out);
			return out.toByteArray();

		} catch (Exception e) {
			throw new RuntimeException("Failed to export monthly values", e);
		}
	}

	public byte[] exportYearlyValues(String year, UUID plantFKId) {

		AOPMessageVM response = getYearlyValues(year, plantFKId);
		List<VgohtNormConfigurationDTO> data =
				(List<VgohtNormConfigurationDTO>) response.getData();

		try (Workbook workbook = new XSSFWorkbook();
			ByteArrayOutputStream out = new ByteArrayOutputStream()) {

			Sheet sheet = workbook.createSheet("Norms Basis Constant");

			// Header Row
			Row header = sheet.createRow(0);
			header.createCell(0).setCellValue("Type");
			header.createCell(1).setCellValue("Parameter");
			header.createCell(2).setCellValue("UOM");
			header.createCell(3).setCellValue("Value");
			header.createCell(4).setCellValue("Remarks");
			// header.createCell(6).setCellValue("NormParameter_FK_Id");

			// Data Rows
			int rowIdx = 1;
			for (VgohtNormConfigurationDTO dto : data) {
				Row row = sheet.createRow(rowIdx++);
				row.createCell(0).setCellValue(dto.getType());
				row.createCell(1).setCellValue(dto.getProductName());
				row.createCell(2).setCellValue(dto.getUOM());
				row.createCell(3).setCellValue(dto.getValue());
				row.createCell(4).setCellValue(dto.getRemarks());
				// row.createCell(4).setCellValue(dto.getTypeDisplayName());
				// row.createCell(6).setCellValue(dto.getNormParameterFKId());

			}
			

			// Auto-size columns
			for (int i = 0; i < 5; i++) {
				sheet.autoSizeColumn(i);
			}

			// Hide the column
			// sheet.setColumnHidden(6, true);

			workbook.write(out);
			return out.toByteArray();

		} catch (Exception e) {
			throw new RuntimeException("Failed to export yearly values", e);
		}
	}

	public AOPMessageVM getConfigurationConstants(String year, String plantFKId) {
		try {
			AOPMessageVM aopMessageVM = new AOPMessageVM();
			List<Map<String, Object>> configurationConstantsList = new ArrayList<>();
			// String verticalName = plantsRepository.findVerticalNameByPlantId(UUID.fromString(plantFKId));
			String plantVerticalName = plantsRepository.findPlantNameAndVerticalNameByPlantId(UUID.fromString(plantFKId));
			String procedureName = plantVerticalName + "_GetConfiguration_Constant";
			List<Object[]> obj = new ArrayList<>();
			// if (verticalName.equalsIgnoreCase("MEG") || verticalName.equalsIgnoreCase("ELASTOMER")
			// 		|| verticalName.equalsIgnoreCase("CRACKER") || verticalName.equalsIgnoreCase("VCM")
			// 		|| verticalName.equalsIgnoreCase("PTA") || verticalName.equalsIgnoreCase("AROMATICS")) {
			obj = findConstantsByYearAndPlantFkId(year, plantFKId, procedureName);
			// }
			for (Object[] row : obj) {
				Map<String, Object> map = new HashMap<>(); // Create a new map for each row
				map.put("NormTypeName", row[0]);
				map.put("NormParameter_FK_Id", row[1]);
				map.put("Name", row[2]);
				map.put("DisplayName", row[3]);
				map.put("UOM", row[4]);
				map.put("ConstantValue", (row[5] != null) ? Double.parseDouble(row[5].toString()) : 0.0);
				map.put("AuditYear", row[6]);
				map.put("Remarks", row[7]);
				boolean isEditable;
				Object flagObj = row[8];
				if (flagObj instanceof Boolean) {
					isEditable = (Boolean) flagObj;
				} else if (flagObj instanceof Number) {
					isEditable = ((Number) flagObj).intValue() == 1;
				} else {
					isEditable = false; 
				}
				map.put("isEditable", isEditable);
				map.put("Types", row[9]);
				configurationConstantsList.add(map); 
			}
			aopMessageVM.setCode(200);
			aopMessageVM.setMessage("Data fetched successfully");
			aopMessageVM.setData(configurationConstantsList);
			return aopMessageVM;
		} catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format for Plant ID", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}

	public List<Object[]> findConstantsByYearAndPlantFkId(String aopYear, String plantId, String procedureName) {
		try {
			String sql = "EXEC " + procedureName + " @plantId = :plantId, @aopYear = :aopYear";

			Query query = entityManager.createNativeQuery(sql);
			query.setParameter("plantId", plantId);
			query.setParameter("aopYear", aopYear);

			return query.getResultList();
		} catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format for Plant ID", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}

	@Override
    public AOPMessageVM LoadButtonNormCalculation(UUID plantId, String aopYear, UUID siteId, String periodFrom, String periodTo) {
        // Plants plant = plantsRepository.findById(plantId).get();
		// Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
		// Sites site = siteRepository.findById(plant.getSiteFkId()).get();

		// // VGOHT_DTA_VGOHTAOPConsumptionNormDTO1_NormCalculation
		// String procedureName = vertical.getName()+"_"+site.getName()+"_"+  plant.getName() +"_"+"NormCalculation";

		// String errorMessage = executeNormCalculationProcedure(plantId, aopYear, siteId, periodFrom, periodTo, procedureName );

		AOPMessageVM aopMessageVM = new AOPMessageVM();

		// if(errorMessage != null ) { 
		
		// 	aopMessageVM.setCode(422);
		// 	aopMessageVM.setMessage(errorMessage);
		// 	return aopMessageVM;

		// }

		aopMessageVM.setCode(200);
		// aopMessageVM.setMessage("Norm Calculations Executed Successfully");
		return aopMessageVM;

	}


	private Map<String, Integer> getHeaderMap(Row headerRow) {

		Map<String, Integer> headerMap = new HashMap<>();

		for (Cell cell : headerRow) {
			headerMap.put(
					cell.getStringCellValue().trim().toLowerCase(),
					cell.getColumnIndex()
			);
		}

		return headerMap;
	}

	private void validateHeaders(Map<String, Integer> headerMap) {

		List<String> requiredHeaders = List.of("parameter", "value");

		for (String header : requiredHeaders) {
			if (!headerMap.containsKey(header)) {
				throw new RuntimeException("Missing required column: " + header);
			}
		}
	}

	private Cell getCell(Row row, Map<String, Integer> headerMap, String columnName) {
		Integer index = headerMap.get(columnName.toLowerCase());
		return index != null ? row.getCell(index) : null;
	}

	private String getCellString(Cell cell) {
		if (cell == null) return "";

		switch (cell.getCellType()) {
			case STRING:
				return cell.getStringCellValue().trim();
			case NUMERIC:
				return String.valueOf(cell.getNumericCellValue());
			case BOOLEAN:
				return String.valueOf(cell.getBooleanCellValue());
			default:
				return "";
		}
	}

	private Double getCellDouble(Cell cell) {
		if (cell == null) return 0.0;

		try {
			if (cell.getCellType() == CellType.NUMERIC) {
				return cell.getNumericCellValue();
			} else {
				return Double.parseDouble(cell.toString());
			}
		} catch (Exception e) {
			return 0.0;
		}
	}
	private Map<String, String> getNormParameterMap(UUID plantFKId) {

		String sql = """
			SELECT Id, DisplayName 
			FROM NormParameters 
			WHERE Plant_FK_Id = :plantFKId
		""";

		Query query = entityManager.createNativeQuery(sql);
		query.setParameter("plantFKId", plantFKId);

		List<Object[]> results = query.getResultList();

		Map<String, String> map = new HashMap<>();

		for (Object[] row : results) {
			String id = row[0].toString();
			String name = row[1].toString().toLowerCase();

			map.put(name, id);
		}

		return map;
	}

	// ─── Two-Value Configuration – Export ────────────────────────────────────────

	public byte[] exportConfigurationDataWithThreeValues(
			String year,
			UUID plantFKId,
			boolean isAfterSave,
			List<VgohtNormConfigurationDTO> dtoList) {

		try {
			if (!isAfterSave) {
				AOPMessageVM result = getConfigurationDataWithThreeValues(year, plantFKId);
				dtoList = (List<VgohtNormConfigurationDTO>) result.getData();
			}

			Workbook workbook = new XSSFWorkbook();
			Sheet sheet = workbook.createSheet("Norms Basis Constant");
			int currentRow = 0;

			// ── Header cell style: bold font + grey background + all-sides thin border ──
			CellStyle headerStyle = workbook.createCellStyle();
			Font headerFont = workbook.createFont();
			headerFont.setBold(true);
			headerStyle.setFont(headerFont);
			headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
			headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
			headerStyle.setBorderTop(BorderStyle.THIN);
			headerStyle.setBorderBottom(BorderStyle.THIN);
			headerStyle.setBorderLeft(BorderStyle.THIN);
			headerStyle.setBorderRight(BorderStyle.THIN);
			headerStyle.setAlignment(HorizontalAlignment.CENTER);

			// ── Data cell style: all-sides thin border ──
			CellStyle dataStyle = workbook.createCellStyle();
			dataStyle.setBorderTop(BorderStyle.THIN);
			dataStyle.setBorderBottom(BorderStyle.THIN);
			dataStyle.setBorderLeft(BorderStyle.THIN);
			dataStyle.setBorderRight(BorderStyle.THIN);

			// Visible columns: Particulars(0), UOM(1), EOR Value(2), SOR Value(3), Remark(4)
			// Hidden column:   NormParameterFKId(5)
			// After-save only: Status(6), Error Description(7)
			List<String> headerNames = new ArrayList<>(Arrays.asList(
					"Particulars", "UOM", "Normal", "Slow Down", "SOR", "Remark", "NormParameterFKId"));
			if (isAfterSave) {
				headerNames.add("Status");
				headerNames.add("Error Description");
			}

			Row headerRow = sheet.createRow(currentRow++);
			for (int col = 0; col < headerNames.size(); col++) {
				Cell headerCell = headerRow.createCell(col);
				headerCell.setCellValue(headerNames.get(col));
				headerCell.setCellStyle(headerStyle);
			}

			for (VgohtNormConfigurationDTO dto : dtoList) {
				Row row = sheet.createRow(currentRow++);

				Cell c0 = row.createCell(0); c0.setCellValue(dto.getProductName() != null ? dto.getProductName() : "");         c0.setCellStyle(dataStyle);
				Cell c1 = row.createCell(1); c1.setCellValue(dto.getUOM() != null ? dto.getUOM() : "");                         c1.setCellStyle(dataStyle);
				Cell c2 = row.createCell(2); c2.setCellValue(dto.getApr() != null ? dto.getApr() : 0.0);                        c2.setCellStyle(dataStyle);
				Cell c3 = row.createCell(3); c3.setCellValue(dto.getMay() != null ? dto.getMay() : 0.0);                        c3.setCellStyle(dataStyle);
				Cell c4 = row.createCell(4); c4.setCellValue(dto.getJun() != null ? dto.getJun() : 0.0);                        c4.setCellStyle(dataStyle);
				Cell c5 = row.createCell(5); c5.setCellValue(dto.getRemarks() != null ? dto.getRemarks() : "");                 c5.setCellStyle(dataStyle);
				Cell c6 = row.createCell(6); c6.setCellValue(dto.getNormParameterFKId() != null ? dto.getNormParameterFKId() : ""); c6.setCellStyle(dataStyle);

				if (isAfterSave) {
					Cell c7 = row.createCell(7); c7.setCellValue(dto.getSaveStatus() != null ? dto.getSaveStatus() : "");       c7.setCellStyle(dataStyle);
					Cell c8 = row.createCell(8); c8.setCellValue(dto.getErrDescription() != null ? dto.getErrDescription() : ""); c8.setCellStyle(dataStyle);
				}
			}

			int totalCols = isAfterSave ? 9 : 7;
			for (int col = 0; col < totalCols; col++) {
				sheet.autoSizeColumn(col);
			}

			// Hide the NormParameterFKId column from end-users
			sheet.setColumnHidden(6, true);

			ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
			workbook.write(outputStream);
			workbook.close();
			return outputStream.toByteArray();

		} catch (Exception e) {
			throw new RuntimeException("Failed to export configuration data with two values", e);
		}
	}
	
	public byte[] exportConfigurationDataWithTwoValues(
			String year,
			UUID plantFKId,
			boolean isAfterSave,
			List<VgohtNormConfigurationDTO> dtoList) {

		try {
			if (!isAfterSave) {
				AOPMessageVM result = getConfigurationDataWithTwoValues(year, plantFKId);
				dtoList = (List<VgohtNormConfigurationDTO>) result.getData();
			}

			Workbook workbook = new XSSFWorkbook();
			Sheet sheet = workbook.createSheet("Norms Basis Constant");
			int currentRow = 0;

			// Visible columns: Particulars(0), UOM(1), EOR Value(2), SOR Value(3), Remark(4)
			// Hidden column:   NormParameterFKId(5)
			// After-save only: Status(6), Error Description(7)
			List<String> headerNames = new ArrayList<>(Arrays.asList(
					"Particulars", "UOM", "EOR Value", "SOR Value", "Remark", "NormParameterFKId"));
			if (isAfterSave) {
				headerNames.add("Status");
				headerNames.add("Error Description");
			}

			Row headerRow = sheet.createRow(currentRow++);
			for (int col = 0; col < headerNames.size(); col++) {
				headerRow.createCell(col).setCellValue(headerNames.get(col));
			}

			for (VgohtNormConfigurationDTO dto : dtoList) {
				Row row = sheet.createRow(currentRow++);

				row.createCell(0).setCellValue(dto.getProductName() != null ? dto.getProductName() : "");
				row.createCell(1).setCellValue(dto.getUOM() != null ? dto.getUOM() : "");
				row.createCell(2).setCellValue(dto.getApr() != null ? dto.getApr() : 0.0);
				row.createCell(3).setCellValue(dto.getMay() != null ? dto.getMay() : 0.0);
				row.createCell(4).setCellValue(dto.getRemarks() != null ? dto.getRemarks() : "");
				row.createCell(5).setCellValue(dto.getNormParameterFKId() != null ? dto.getNormParameterFKId() : "");

				if (isAfterSave) {
					row.createCell(6).setCellValue(dto.getSaveStatus() != null ? dto.getSaveStatus() : "");
					row.createCell(7).setCellValue(dto.getErrDescription() != null ? dto.getErrDescription() : "");
				}
			}

			int totalCols = isAfterSave ? 8 : 6;
			for (int col = 0; col < totalCols; col++) {
				sheet.autoSizeColumn(col);
			}

			// Hide the NormParameterFKId column from end-users
			sheet.setColumnHidden(5, true);

			ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
			workbook.write(outputStream);
			workbook.close();
			return outputStream.toByteArray();

		} catch (Exception e) {
			throw new RuntimeException("Failed to export configuration data with two values", e);
		}
	}

	@Transactional
	public AOPMessageVM importConfigurationDataWithThreeValues(
			String year,
			UUID plantFKId,
			MultipartFile file) {

		if (file.isEmpty() || (file.getOriginalFilename() != null && !file.getOriginalFilename().endsWith(".xlsx"))) {
			throw new IllegalArgumentException("Invalid or empty Excel file.");
		}

		try (Workbook workbook = new XSSFWorkbook(file.getInputStream())) {

			Sheet sheet = workbook.getSheetAt(0);

			if (sheet == null || sheet.getPhysicalNumberOfRows() == 0) {
				throw new RuntimeException("Excel sheet is empty");
			}

			List<VgohtNormConfigurationDTO> dtoList = new ArrayList<>();

			// Start from row 1 to skip the header
			for (int i = 1; i <= sheet.getLastRowNum(); i++) {
				Row row = sheet.getRow(i);
				if (row == null) continue;

				String particulars    = getCellString(row.getCell(0));
				String uom            = getCellString(row.getCell(1));
				Cell   eorCell        = row.getCell(2);
				Cell   sorCell        = row.getCell(3);
				Cell   sdCell        = row.getCell(4);
				String remark         = getCellString(row.getCell(5));
				String normParamFKId  = getCellString(row.getCell(6));

				// Ignore completely empty rows
				if (particulars.isEmpty() && uom.isEmpty()
						&& getCellString(eorCell).isEmpty() && getCellString(sorCell).isEmpty() && getCellString(sdCell).isEmpty()
						&& remark.isEmpty() && normParamFKId.isEmpty()) {
					continue;
				}

				VgohtNormConfigurationDTO dto = new VgohtNormConfigurationDTO();
				dto.setProductName(particulars);
				dto.setUOM(uom);
				dto.setApr(getCellDouble(eorCell));
				dto.setMay(getCellDouble(sorCell));
				dto.setJun(getCellDouble(sdCell));
				dto.setRemarks(remark);
				dto.setNormParameterFKId(normParamFKId);

				if(dto.getProductName().equalsIgnoreCase("Sulphuric Acid")) { 

				}

				dtoList.add(dto);
			}

			List<VgohtNormConfigurationDTO> failedRecords =
					saveConfigurationDataWithThreeValues(year, plantFKId, dtoList);

			AOPMessageVM aopMessageVM = new AOPMessageVM();
			if (!failedRecords.isEmpty()) {
				byte[] fileByteArray = exportConfigurationDataWithThreeValues(year, plantFKId, true, failedRecords);
				String base64File = Base64.getEncoder().encodeToString(fileByteArray);
				aopMessageVM.setData(base64File);
				aopMessageVM.setCode(400);
				aopMessageVM.setMessage("Partial data has been saved");
			} else {
				aopMessageVM.setCode(200);
				aopMessageVM.setMessage("All data has been saved");
			}
			return aopMessageVM;

		} catch (IllegalArgumentException e) {
			throw e;
		} catch (Exception ex) {
			throw new RuntimeException("Failed to import configuration data with two values", ex);
		}
	}
	
	@Transactional
	public AOPMessageVM importConfigurationDataWithTwoValues(
			String year,
			UUID plantFKId,
			MultipartFile file) {

		if (file.isEmpty() || (file.getOriginalFilename() != null && !file.getOriginalFilename().endsWith(".xlsx"))) {
			throw new IllegalArgumentException("Invalid or empty Excel file.");
		}

		try (Workbook workbook = new XSSFWorkbook(file.getInputStream())) {

			Sheet sheet = workbook.getSheetAt(0);

			if (sheet == null || sheet.getPhysicalNumberOfRows() == 0) {
				throw new RuntimeException("Excel sheet is empty");
			}

			List<VgohtNormConfigurationDTO> dtoList = new ArrayList<>();

			// Start from row 1 to skip the header
			for (int i = 1; i <= sheet.getLastRowNum(); i++) {
				Row row = sheet.getRow(i);
				if (row == null) continue;

				String particulars    = getCellString(row.getCell(0));
				String uom            = getCellString(row.getCell(1));
				Cell   eorCell        = row.getCell(2);
				Cell   sorCell        = row.getCell(3);
				String remark         = getCellString(row.getCell(4));
				String normParamFKId  = getCellString(row.getCell(5));

				// Ignore completely empty rows
				if (particulars.isEmpty() && uom.isEmpty()
						&& getCellString(eorCell).isEmpty() && getCellString(sorCell).isEmpty()
						&& remark.isEmpty() && normParamFKId.isEmpty()) {
					continue;
				}

				VgohtNormConfigurationDTO dto = new VgohtNormConfigurationDTO();
				dto.setProductName(particulars);
				dto.setUOM(uom);
				dto.setApr(getCellDouble(eorCell));
				dto.setMay(getCellDouble(sorCell));
				dto.setRemarks(remark);
				dto.setNormParameterFKId(normParamFKId);

				dtoList.add(dto);
			}

			List<VgohtNormConfigurationDTO> failedRecords =
					saveConfigurationDataWithTwoValues(year, plantFKId, dtoList);

			AOPMessageVM aopMessageVM = new AOPMessageVM();
			if (!failedRecords.isEmpty()) {
				byte[] fileByteArray = exportConfigurationDataWithTwoValues(year, plantFKId, true, failedRecords);
				String base64File = Base64.getEncoder().encodeToString(fileByteArray);
				aopMessageVM.setData(base64File);
				aopMessageVM.setCode(400);
				aopMessageVM.setMessage("Partial data has been saved");
			} else {
				aopMessageVM.setCode(200);
				aopMessageVM.setMessage("All data has been saved");
			}
			return aopMessageVM;

		} catch (IllegalArgumentException e) {
			throw e;
		} catch (Exception ex) {
			throw new RuntimeException("Failed to import configuration data with two values", ex);
		}
	}

	public AOPMessageVM getUtilityConsumption(String year, String plantFKId) {
		try {
			AOPMessageVM aopMessageVM = new AOPMessageVM();
		    Plants plant = plantsRepository.findById(UUID.fromString(plantFKId)).get();
		    Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
		    Sites site = siteRepository.findById(plant.getSiteFkId()).get();

			String procedureName = vertical.getName()+"_"+site.getName() +"_"+"GetUtilityConsumption";
		
			List<Object[]> resultList = new ArrayList<>();
		
			resultList = getUtilityConsumptionFromSP(year, plantFKId, procedureName);
			List<VgohtNormConfigurationDTO> dtoList = new ArrayList<>();

			for (Object[] row : resultList) {

				VgohtNormConfigurationDTO dto = new VgohtNormConfigurationDTO();

				dto.setNormParameterFKId(row[0] != null ? row[0].toString() : null);
				dto.setProductName(row[1] != null ? row[1].toString() : null);
				dto.setProductDisplayName(row[2] != null ? row[2].toString() : null);
				dto.setUOM(row[3] != null ? row[3].toString() : null);
				dto.setTypeDisplayName(row[4] != null ? row[4].toString() : null);
				dto.setApr(parseDouble(row[5]));
				dto.setOct(parseDouble(row[11]));
				dto.setAuditYear(row[17] != null ? row[17].toString() : null);
				dto.setRemarks(row[18] != null ? row[18].toString() : null);
				dto.setProductDisplayOrder(row[19] != null ? row[19].toString() : null);
				//dto.setIsEditable(row[20] != null ? Boolean.parseBoolean(row[20].toString()) : false);
				Boolean isEditable = null;
				if (row[20] != null) {
					if (row[20] instanceof Boolean) {
						isEditable = (Boolean) row[20];
					} else if (row[20] instanceof Number) {
						isEditable = ((Number) row[20]).intValue() == 1;
					}
				}
				dto.setIsEditable(isEditable);
				
				dtoList.add(dto);
			}
			aopMessageVM.setCode(200);
			aopMessageVM.setMessage("Data fetched successfully");
			aopMessageVM.setData(dtoList);
			return aopMessageVM;
		} catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format for Plant ID", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}

	public List<Object[]> getUtilityConsumptionFromSP(String aopYear, String plantId, String procedureName) {
		try {
			String sql = "EXEC " + "[" + procedureName + "]" + " @plantId = :plantId, @aopYear = :aopYear";

			Query query = entityManager.createNativeQuery(sql);
			query.setParameter("plantId", plantId);
			query.setParameter("aopYear", aopYear);

			return query.getResultList();
		} catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format for Plant ID", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}

	@Transactional
	public List<VgohtNormConfigurationDTO> saveUtilityConsumption(String year, UUID plantFKId, List<VgohtNormConfigurationDTO> dtoList) { 

		Plants plant = plantsRepository.findById(plantFKId).get();
		Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();

		Map<String, VgohtNormConfigurationDTO> existingMap = fetchExistingUtilityConsumptionData(year, dtoList);

		List<VgohtNormConfigurationDTO> failedRecords = validateUtilityConsumptionRemarks(dtoList, existingMap);

		Set<String> failedIds = failedRecords.stream().map(VgohtNormConfigurationDTO::getNormParameterFKId).collect(Collectors.toSet());
	
			for (VgohtNormConfigurationDTO dto : dtoList) {
				if (failedIds.contains(dto.getNormParameterFKId())) continue;
				saveConfigurationData(dto.getNormParameterFKId(), year, dto.getApr() != null ? String.valueOf(dto.getApr()) : null, dto.getRemarks(), 4);
				saveConfigurationData(dto.getNormParameterFKId(), year, dto.getOct() != null ? String.valueOf(dto.getOct()) : null, dto.getRemarks(), 10);
				
			}

		String dependentScreen = aopCalculationUtility.resolveDependentScreen("configuration", vertical.getName());
		aopCalculationUtility.enableCalculateButton(plantFKId.toString(), year, dependentScreen);

		return failedRecords;

		
	}

	public AOPMessageVM getCatChemData(String year, String plantFKId) {
		try {
			AOPMessageVM aopMessageVM = new AOPMessageVM();
		    Plants plant = plantsRepository.findById(UUID.fromString(plantFKId)).get();
		    Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
		    Sites site = siteRepository.findById(plant.getSiteFkId()).get();

			String procedureName = vertical.getName()+"_"+site.getName() +"_"+"GetCatChemConsumption";
		
			List<Object[]> resultList = new ArrayList<>();
		
			resultList = geCatChemDataFromSP(year, plantFKId, procedureName);
			List<VgohtNormConfigurationDTO> dtoList = new ArrayList<>();

			for (Object[] row : resultList) {

				VgohtNormConfigurationDTO dto = new VgohtNormConfigurationDTO();

				dto.setNormParameterFKId(row[0] != null ? row[0].toString() : null);
				dto.setProductName(row[1] != null ? row[1].toString() : null);
				dto.setProductDisplayName(row[2] != null ? row[2].toString() : null);
				dto.setUOM(row[3] != null ? row[3].toString() : null);
				dto.setTypeDisplayName(row[4] != null ? row[4].toString() : null);
				dto.setApr(parseDouble(row[5]));
				dto.setOct(parseDouble(row[11]));
				dto.setAuditYear(row[17] != null ? row[17].toString() : null);
				dto.setRemarks(row[18] != null ? row[18].toString() : null);
				dto.setProductDisplayOrder(row[19] != null ? row[19].toString() : null);
			//	dto.setIsEditable(row[20] != null ? Boolean.parseBoolean(row[20].toString()) : false);
				Boolean isEditable = null;
				if (row[20] != null) {
					if (row[20] instanceof Boolean) {
						isEditable = (Boolean) row[20];
					} else if (row[20] instanceof Number) {
						isEditable = ((Number) row[20]).intValue() == 1;
					}
				}
				dto.setIsEditable(isEditable);
				dtoList.add(dto);
			}
			aopMessageVM.setCode(200);
			aopMessageVM.setMessage(" Cat-Chem Data fetched successfully");
			aopMessageVM.setData(dtoList);
			return aopMessageVM;
		} catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format for Plant ID", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}
	
	public byte[] exportCatChemData(String year, String plantId, boolean isAfterSave, List<VgohtNormConfigurationDTO> dtoList, Boolean isSummerWinter) {
	    try {   
	        // Handle null flag safely
	        boolean summerWinterFlag = Boolean.TRUE.equals(isSummerWinter);

	        if (!isAfterSave) {
	            AOPMessageVM aopMessageVM = getCatChemData(year, plantId);

	            if (aopMessageVM != null && aopMessageVM.getData() != null) {
	                @SuppressWarnings("unchecked")
	                List<VgohtNormConfigurationDTO> fetchedData = (List<VgohtNormConfigurationDTO>) aopMessageVM.getData();
	                dtoList = fetchedData;
	            }
	        }

	        if (dtoList == null) {
	            dtoList = new ArrayList<>();
	        }

	        try (Workbook workbook = new XSSFWorkbook();
	             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {

	            Sheet sheet = workbook.createSheet("Sheet1");
	            int currentRow = 0;

	            List<String> innerHeaders = new ArrayList<>();
	            innerHeaders.add("Type");         
	            innerHeaders.add("Particulars");  
	            innerHeaders.add("UOM");         
	            
	            if (summerWinterFlag) {
	                innerHeaders.add("Summer");  
	                innerHeaders.add("Winter");   
	            } else {
	                innerHeaders.add("Value");    
	            }
	            
	            innerHeaders.add("Remark");           
	            innerHeaders.add("NormParameterId");  

	            if (isAfterSave) {
	                innerHeaders.add("Status");
	                innerHeaders.add("Error Description");
	            }

	            Row headerRow = sheet.createRow(currentRow++);
	            for (int col = 0; col < innerHeaders.size(); col++) {
	                Cell cell = headerRow.createCell(col);
	                cell.setCellValue(innerHeaders.get(col));
	                cell.setCellStyle(Utility.createBoldBorderedStyle(workbook));
	            }

	            // Cell Styles matching exportBusinessDemand / exportMonthWiseConstants
	            CellStyle unlockedBorderedStyle = workbook.createCellStyle();
	            unlockedBorderedStyle.setLocked(false);
	            unlockedBorderedStyle.setBorderBottom(BorderStyle.THIN);
	            unlockedBorderedStyle.setBorderTop(BorderStyle.THIN);
	            unlockedBorderedStyle.setBorderLeft(BorderStyle.THIN);
	            unlockedBorderedStyle.setBorderRight(BorderStyle.THIN);

	            CellStyle lockedBorderedStyle = workbook.createCellStyle();
	            lockedBorderedStyle.setLocked(true);
	            lockedBorderedStyle.setBorderBottom(BorderStyle.THIN);
	            lockedBorderedStyle.setBorderTop(BorderStyle.THIN);
	            lockedBorderedStyle.setBorderLeft(BorderStyle.THIN);
	            lockedBorderedStyle.setBorderRight(BorderStyle.THIN);

	            // Determine column indexes dynamically based on flag
	            int normParamIdIndex = summerWinterFlag ? 6 : 5;
	            int lastVisibleColIndex = summerWinterFlag ? 5 : 4;

	            for (VgohtNormConfigurationDTO dto : dtoList) {
	                Row row = sheet.createRow(currentRow++);
	                List<Object> rowData = new ArrayList<>();
	                rowData.add(dto.getTypeDisplayName());
	                rowData.add(dto.getProductDisplayName());
	                rowData.add(dto.getUOM());
	                
	                if (summerWinterFlag) {
	                    rowData.add(dto.getApr()); // Summer
	                    rowData.add(dto.getOct()); // Winter
	                } else {
	                    rowData.add(dto.getApr()); // Value
	                }
	                
	                rowData.add(dto.getRemarks());
	                rowData.add(dto.getNormParameterFKId());

	                if (isAfterSave) {
	                    rowData.add(dto.getSaveStatus());
	                    rowData.add(dto.getErrDescription());
	                }

	                for (int col = 0; col < rowData.size(); col++) {
	                    Cell cell = row.createCell(col);
	                    Object value = rowData.get(col);

	                    if (value instanceof Number) {
	                        cell.setCellValue(((Number) value).doubleValue());
	                    } else if (value instanceof Boolean) {
	                        cell.setCellValue((Boolean) value);
	                    } else if (value != null) {
	                        cell.setCellValue(value.toString());
	                    } else {
	                        cell.setCellValue("");
	                    }   

	                    boolean isEditableCol = summerWinterFlag ? (col >= 3 && col <= 5) : (col == 3 || col == 4);

	                    if (isEditableCol) {
	                        cell.setCellStyle(unlockedBorderedStyle);
	                    } else {
	                        cell.setCellStyle(lockedBorderedStyle);
	                    }
	                }
	            }

	            // Protect sheet to enforce locked/unlocked boundaries
	            sheet.protectSheet("");

	            // Auto-size all visible data columns dynamically
	            for (int col = 0; col <= lastVisibleColIndex; col++) {
	                sheet.autoSizeColumn(col);
	            }

	            // Hide NormParameterId column dynamically
	            sheet.setColumnHidden(normParamIdIndex, true);

	            workbook.write(outputStream);
	            return outputStream.toByteArray();
	        }

	    } catch (Exception e) {
	        e.printStackTrace();
	    }
	    return new byte[0];
	}

	public byte[] exportUtilityConsumptionData(String year, String plantId, boolean isAfterSave, List<VgohtNormConfigurationDTO> dtoList) {
	    try {   
	        // Handle null flag safely
	    	AOPMessageVM response = checkIsSummerWinterPlant(plantId.toString());

	        boolean isSummerWinter = false;
	        if (response != null && response.getData() instanceof Map) {
	            @SuppressWarnings("unchecked")
	            Map<String, Object> data = (Map<String, Object>) response.getData();
	            
	            if (data.containsKey("isSummerWinter") && data.get("isSummerWinter") != null) {
	                isSummerWinter = (Boolean) data.get("isSummerWinter");
	            }
	        }

	        boolean summerWinterFlag = isSummerWinter;

	        if (!isAfterSave) {
	            AOPMessageVM aopMessageVM = getUtilityConsumption(year, plantId);

	            if (aopMessageVM != null && aopMessageVM.getData() != null) {
	                @SuppressWarnings("unchecked")
	                List<VgohtNormConfigurationDTO> fetchedData = (List<VgohtNormConfigurationDTO>) aopMessageVM.getData();
	                dtoList = fetchedData;
	            }
	        }

	        if (dtoList == null) {
	            dtoList = new ArrayList<>();
	        }

	        try (Workbook workbook = new XSSFWorkbook();
	             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {

	            Sheet sheet = workbook.createSheet("Sheet1");
	            int currentRow = 0;

	            List<String> innerHeaders = new ArrayList<>();
	            innerHeaders.add("Type");         
	            innerHeaders.add("Particulars");  
	            innerHeaders.add("UOM");         
	            
	            if (summerWinterFlag) {
	                innerHeaders.add("Summer");  
	                innerHeaders.add("Winter");   
	            } else {
	                innerHeaders.add("Value");    
	            }
	            
	            innerHeaders.add("Remark");           
	            innerHeaders.add("NormParameterId");  

	            if (isAfterSave) {
	                innerHeaders.add("Status");
	                innerHeaders.add("Error Description");
	            }

	            Row headerRow = sheet.createRow(currentRow++);
	            for (int col = 0; col < innerHeaders.size(); col++) {
	                Cell cell = headerRow.createCell(col);
	                cell.setCellValue(innerHeaders.get(col));
	                cell.setCellStyle(Utility.createBoldBorderedStyle(workbook));
	            }

	            // Cell Styles matching exportBusinessDemand / exportMonthWiseConstants
	            CellStyle unlockedBorderedStyle = workbook.createCellStyle();
	            unlockedBorderedStyle.setLocked(false);
	            unlockedBorderedStyle.setBorderBottom(BorderStyle.THIN);
	            unlockedBorderedStyle.setBorderTop(BorderStyle.THIN);
	            unlockedBorderedStyle.setBorderLeft(BorderStyle.THIN);
	            unlockedBorderedStyle.setBorderRight(BorderStyle.THIN);

	            CellStyle lockedBorderedStyle = workbook.createCellStyle();
	            lockedBorderedStyle.setLocked(true);
	            lockedBorderedStyle.setBorderBottom(BorderStyle.THIN);
	            lockedBorderedStyle.setBorderTop(BorderStyle.THIN);
	            lockedBorderedStyle.setBorderLeft(BorderStyle.THIN);
	            lockedBorderedStyle.setBorderRight(BorderStyle.THIN);

	            // Determine column indexes dynamically based on flag
	            int normParamIdIndex = summerWinterFlag ? 6 : 5;
	            int lastVisibleColIndex = summerWinterFlag ? 5 : 4;

	            for (VgohtNormConfigurationDTO dto : dtoList) {
	                Row row = sheet.createRow(currentRow++);
	                List<Object> rowData = new ArrayList<>();
	                rowData.add(dto.getTypeDisplayName());
	                rowData.add(dto.getProductDisplayName());
	                rowData.add(dto.getUOM());
	                
	                if (summerWinterFlag) {
	                    rowData.add(dto.getApr()); // Summer
	                    rowData.add(dto.getOct()); // Winter
	                } else {
	                    rowData.add(dto.getApr()); // Value
	                }
	                
	                rowData.add(dto.getRemarks());
	                rowData.add(dto.getNormParameterFKId());

	                if (isAfterSave) {
	                    rowData.add(dto.getSaveStatus());
	                    rowData.add(dto.getErrDescription());
	                }

	                for (int col = 0; col < rowData.size(); col++) {
	                    Cell cell = row.createCell(col);
	                    Object value = rowData.get(col);

	                    if (value instanceof Number) {
	                        cell.setCellValue(((Number) value).doubleValue());
	                    } else if (value instanceof Boolean) {
	                        cell.setCellValue((Boolean) value);
	                    } else if (value != null) {
	                        cell.setCellValue(value.toString());
	                    } else {
	                        cell.setCellValue("");
	                    }   

	                    boolean isEditableCol = summerWinterFlag ? (col >= 3 && col <= 5) : (col == 3 || col == 4);

	                    if (isEditableCol) {
	                        cell.setCellStyle(unlockedBorderedStyle);
	                    } else {
	                        cell.setCellStyle(lockedBorderedStyle);
	                    }
	                }
	            }

	            sheet.protectSheet("");

	            for (int col = 0; col <= lastVisibleColIndex; col++) {
	                sheet.autoSizeColumn(col);
	            }
	            sheet.setColumnHidden(normParamIdIndex, true);

	            workbook.write(outputStream);
	            return outputStream.toByteArray();
	        }

	    } catch (Exception e) {
	        e.printStackTrace();
	    }
	    return new byte[0];
	}
	@Transactional
	public AOPMessageVM importUtilityConsumptionData(String year, UUID plantId, MultipartFile file) {
	    AOPMessageVM aopMessageVM = new AOPMessageVM();
	    try {
	    	AOPMessageVM response = checkIsSummerWinterPlant(plantId.toString());

	        boolean isSummerWinter = false;
	        if (response != null && response.getData() instanceof Map) {
	            @SuppressWarnings("unchecked")
	            Map<String, Object> data = (Map<String, Object>) response.getData();
	            
	            if (data.containsKey("isSummerWinter") && data.get("isSummerWinter") != null) {
	                isSummerWinter = (Boolean) data.get("isSummerWinter");
	            }
	        }
	        List<VgohtNormConfigurationDTO> data = readUtilityConsumptionData(file.getInputStream(), plantId, year, isSummerWinter);
	        List<VgohtNormConfigurationDTO> failedList = saveUtilityConsumption(year, plantId, data);

	        if (failedList != null && !failedList.isEmpty()) {
	            byte[] fileByteArray = exportUtilityConsumptionData(year, plantId.toString(), true, failedList);
	            String base64File = Base64.getEncoder().encodeToString(fileByteArray);
	            
	            aopMessageVM.setData(base64File);
	            aopMessageVM.setCode(400);
	            aopMessageVM.setMessage("Partial data has been saved");
	        } else {
	            aopMessageVM.setCode(200);
	            aopMessageVM.setMessage("All data has been saved successfully");
	        }

	        return aopMessageVM;

	    } catch (Exception e) {
	        e.printStackTrace();
	        aopMessageVM.setCode(500);
	        aopMessageVM.setMessage("Error importing data: " + e.getMessage());
	        return aopMessageVM;
	    }
	}
	
	public List<VgohtNormConfigurationDTO> readUtilityConsumptionData(InputStream inputStream, UUID plantFKId, String year, Boolean isSummerWinter) {
	    List<VgohtNormConfigurationDTO> vgohtNormConfigurationDTOs = new ArrayList<>();
	    
	    // Handle null flag safely
	    boolean summerWinterFlag = Boolean.TRUE.equals(isSummerWinter);

	    try (Workbook workbook = new XSSFWorkbook(inputStream)) {
	        Sheet sheet = workbook.getSheetAt(0);
	        Iterator<Row> rowIterator = sheet.iterator();

	        if (rowIterator.hasNext()) {
	            rowIterator.next(); // Skip header row
	        }

	        while (rowIterator.hasNext()) {
	            Row row = rowIterator.next();

	            if (row == null || isRowEmpty(row)) {
	                continue;
	            }

	            VgohtNormConfigurationDTO dto = new VgohtNormConfigurationDTO();
	            try {
	                dto.setTypeDisplayName(getStringCellValue(row.getCell(0), dto));
	                dto.setProductDisplayName(getStringCellValue(row.getCell(1), dto));
	                dto.setUOM(getStringCellValue(row.getCell(2), dto));
	                
	                if (summerWinterFlag) {
	                    dto.setApr(getNumericCellValue(row.getCell(3), dto));
	                    dto.setOct(getNumericCellValue(row.getCell(4), dto));
	                    dto.setRemarks(getStringCellValue(row.getCell(5), dto));
	                    dto.setNormParameterFKId(getStringCellValue(row.getCell(6), dto));
	                } else {
	                   
	                    dto.setApr(getNumericCellValue(row.getCell(3), dto));
	                    dto.setRemarks(getStringCellValue(row.getCell(4), dto));
	                    dto.setNormParameterFKId(getStringCellValue(row.getCell(5), dto));
	                }

	            } catch (Exception e) {
	                e.printStackTrace();
	                dto.setErrDescription(e.getMessage());
	                dto.setSaveStatus("Failed");
	            }

	            vgohtNormConfigurationDTOs.add(dto);
	        }

	    } catch (Exception e) {
	        e.printStackTrace();
	    }

	    return vgohtNormConfigurationDTOs;
	}
	
	public AOPMessageVM checkIsSummerWinterPlant(String plantId) {
		AOPMessageVM aopMessageVM = new AOPMessageVM();
		try {
			boolean isSummerWinter = false;
			try {
				String sql = "SELECT IsSummerWinter FROM vwScrnRefineryUtilityIsSummerWinter WHERE PlantId = :plantId";
				Query query = entityManager.createNativeQuery(sql);
				query.setParameter("plantId", plantId);
				List<?> resultList = query.getResultList();

				if (resultList != null && !resultList.isEmpty()) {
					Object val = resultList.get(0);
					if (val instanceof Boolean) {
						isSummerWinter = (Boolean) val;
					} else if (val instanceof Number) {
						isSummerWinter = ((Number) val).intValue() == 1;
					} else if (val != null) {
						isSummerWinter = Boolean.parseBoolean(val.toString()) || "1".equals(val.toString().trim()) || "true".equalsIgnoreCase(val.toString().trim());
					}
				} else {
					String countSql = "SELECT COUNT(*) FROM vwScrnRefineryUtilityIsSummerWinter WHERE PlantId = :plantId";
					Query countQuery = entityManager.createNativeQuery(countSql);
					countQuery.setParameter("plantId", plantId);
					Number count = (Number) countQuery.getSingleResult();
					isSummerWinter = (count != null && count.intValue() > 0);
				}
			} catch (Exception ex) {
				// Try fallback view name or plant name
				try {
					String sqlAlt = "SELECT IsSummerWinter FROM vwScrnRefineryUtilityCheckIsSummerWinterPlant WHERE PlantId = :plantId";
					Query altQuery = entityManager.createNativeQuery(sqlAlt);
					altQuery.setParameter("plantId", plantId);
					List<?> altList = altQuery.getResultList();
					if (altList != null && !altList.isEmpty()) {
						Object val = altList.get(0);
						isSummerWinter = Boolean.parseBoolean(val.toString()) || "1".equals(val.toString().trim()) || "true".equalsIgnoreCase(val.toString().trim());
					}
				} catch (Exception e1) {
					try {
						Plants plant = plantsRepository.findById(UUID.fromString(plantId)).orElse(null);
						if (plant != null && "PCG ASU".equalsIgnoreCase(plant.getName())) {
							isSummerWinter = true;
						}
					} catch (Exception e2) {
						// ignore
					}
				}
			}

			Map<String, Object> responseData = new HashMap<>();
			responseData.put("isSummerWinter", isSummerWinter);
			responseData.put("isTwoColumn", isSummerWinter);
			responseData.put("plantId", plantId);

			aopMessageVM.setCode(200);
			aopMessageVM.setMessage("Fetched plant summer/winter configuration successfully");
			aopMessageVM.setData(responseData);
			return aopMessageVM;
		} catch (Exception e) {
			throw new RuntimeException("Failed to check summer/winter plant configuration", e);
		}
	}

	@Transactional
	public AOPMessageVM importCatChemData(String year, UUID plantId, MultipartFile file,Boolean isSummerWinter) {
	    AOPMessageVM aopMessageVM = new AOPMessageVM();
	    try {
	        List<VgohtNormConfigurationDTO> data = readCatChemData(file.getInputStream(), plantId, year, isSummerWinter);
	        List<VgohtNormConfigurationDTO> failedList = saveCatChemData(year, plantId, data);

	        if (failedList != null && !failedList.isEmpty()) {
	            byte[] fileByteArray = exportCatChemData(year, plantId.toString(), true, failedList,isSummerWinter);
	            String base64File = Base64.getEncoder().encodeToString(fileByteArray);
	            
	            aopMessageVM.setData(base64File);
	            aopMessageVM.setCode(400);
	            aopMessageVM.setMessage("Partial data has been saved");
	        } else {
	            aopMessageVM.setCode(200);
	            aopMessageVM.setMessage("All data has been saved successfully");
	        }

	        return aopMessageVM;

	    } catch (Exception e) {
	        e.printStackTrace();
	        aopMessageVM.setCode(500);
	        aopMessageVM.setMessage("Error importing data: " + e.getMessage());
	        return aopMessageVM;
	    }
	}
	
	public List<VgohtNormConfigurationDTO> readCatChemData(InputStream inputStream, UUID plantFKId, String year, Boolean isSummerWinter) {
	    List<VgohtNormConfigurationDTO> vgohtNormConfigurationDTOs = new ArrayList<>();
	    
	    // Handle null flag safely
	    boolean summerWinterFlag = Boolean.TRUE.equals(isSummerWinter);

	    try (Workbook workbook = new XSSFWorkbook(inputStream)) {
	        Sheet sheet = workbook.getSheetAt(0);
	        Iterator<Row> rowIterator = sheet.iterator();

	        if (rowIterator.hasNext()) {
	            rowIterator.next(); // Skip header row
	        }

	        while (rowIterator.hasNext()) {
	            Row row = rowIterator.next();

	            if (row == null || isRowEmpty(row)) {
	                continue;
	            }

	            VgohtNormConfigurationDTO dto = new VgohtNormConfigurationDTO();
	            try {
	                dto.setTypeDisplayName(getStringCellValue(row.getCell(0), dto));
	                dto.setProductDisplayName(getStringCellValue(row.getCell(1), dto));
	                dto.setUOM(getStringCellValue(row.getCell(2), dto));
	                
	                if (summerWinterFlag) {
	                    dto.setApr(getNumericCellValue(row.getCell(3), dto));
	                    dto.setOct(getNumericCellValue(row.getCell(4), dto));
	                    dto.setRemarks(getStringCellValue(row.getCell(5), dto));
	                    dto.setNormParameterFKId(getStringCellValue(row.getCell(6), dto));
	                } else {
	                   
	                    dto.setApr(getNumericCellValue(row.getCell(3), dto));
	                    dto.setRemarks(getStringCellValue(row.getCell(4), dto));
	                    dto.setNormParameterFKId(getStringCellValue(row.getCell(5), dto));
	                }

	            } catch (Exception e) {
	                e.printStackTrace();
	                dto.setErrDescription(e.getMessage());
	                dto.setSaveStatus("Failed");
	            }

	            vgohtNormConfigurationDTOs.add(dto);
	        }

	    } catch (Exception e) {
	        e.printStackTrace();
	    }

	    return vgohtNormConfigurationDTOs;
	}
	
	// Helper method to skip empty rows
	private boolean isRowEmpty(Row row) {
	    for (int c = row.getFirstCellNum(); c < row.getLastCellNum(); c++) {
	        Cell cell = row.getCell(c);
	        if (cell != null && cell.getCellType() != CellType.BLANK) {
	            return false;
	        }
	    }
	    return true;
	}
	private static String getStringCellValue(Cell cell, VgohtNormConfigurationDTO dto) {
	    try {
	        if (cell == null || cell.getCellType() == CellType.BLANK) {
	            return null;
	        }
	        
	        cell.setCellType(CellType.STRING);
	        String val = cell.getStringCellValue().trim();
	        
	        // Return null if the string is empty after trimming
	        return val.isEmpty() ? null : val;
	        
	    } catch (Exception e) {
	        dto.setSaveStatus("Failed");
	        dto.setErrDescription("Please enter correct values");
	        e.printStackTrace();
	    }
	    return null;
	}
	private static Double getNumericCellValue(Cell cell, VgohtNormConfigurationDTO dto) {
	    if (cell == null || cell.getCellType() == CellType.BLANK) {
	        return null;
	    }

	    if (cell.getCellType() == CellType.NUMERIC) {
	        return cell.getNumericCellValue();
	    } 
	    
	    if (cell.getCellType() == CellType.STRING) {
	        String val = cell.getStringCellValue().trim();
	        if (val.isEmpty()) {
	            return null; // Return null for blank strings
	        }
	        try {
	            return Double.parseDouble(val);
	        } catch (NumberFormatException e) {
	            dto.setSaveStatus("Failed");
	            dto.setErrDescription("Please enter numeric values");
	        }
	    }
	    return null;
	}

	
	public List<Object[]> geCatChemDataFromSP(String aopYear, String plantId, String procedureName) {
		try {
			String sql = "EXEC " + "[" + procedureName + "]" + " @plantId = :plantId, @aopYear = :aopYear";

			Query query = entityManager.createNativeQuery(sql);
			query.setParameter("plantId", plantId);
			query.setParameter("aopYear", aopYear);

			return query.getResultList();
		} catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format for Plant ID", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}

	@Transactional
	public List<VgohtNormConfigurationDTO> saveCatChemData(String year, UUID plantFKId, List<VgohtNormConfigurationDTO> dtoList) { 

		Plants plant = plantsRepository.findById(plantFKId).get();
		Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();

		Map<String, VgohtNormConfigurationDTO> existingMap = fetchExistingUtilityConsumptionData(year, dtoList);

		List<VgohtNormConfigurationDTO> failedRecords = validateUtilityConsumptionRemarks(dtoList, existingMap);

		Set<String> failedIds = failedRecords.stream().map(VgohtNormConfigurationDTO::getNormParameterFKId).collect(Collectors.toSet());
	
			for (VgohtNormConfigurationDTO dto : dtoList) {
				if (failedIds.contains(dto.getNormParameterFKId())) continue;
				saveConfigurationData(dto.getNormParameterFKId(), year, dto.getApr() != null ? String.valueOf(dto.getApr()) : null, dto.getRemarks(), 4);
				// saveConfigurationData(dto.getNormParameterFKId(), year, dto.getOct() != null ? String.valueOf(dto.getOct()) : null, dto.getRemarks(), 10);
				
			}

		String dependentScreen = aopCalculationUtility.resolveDependentScreen("configuration", vertical.getName());
		aopCalculationUtility.enableCalculateButton(plantFKId.toString(), year, dependentScreen);

		return failedRecords;

		
	}


    public AOPMessageVM getManualExclusionDates(String plantFKId, String year) {
		try {
			AOPMessageVM aopMessageVM = new AOPMessageVM();
		    Plants plant = plantsRepository.findById(UUID.fromString(plantFKId)).get();
		    Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
		    Sites site = siteRepository.findById(plant.getSiteFkId()).get();

			String procedureName = "GetManualExclusionDates";
		
			List<Object[]> resultList = new ArrayList<>();
		
			resultList = getManualExclusionDatesFromSP(plantFKId, year,  procedureName);
			List<ManualExclusionDatesDTO> dtoList = new ArrayList<>();

			for (Object[] row : resultList) {

				ManualExclusionDatesDTO dto = new ManualExclusionDatesDTO();

				dto.setId(row[0] != null ? row[0].toString() : null);
				dto.setDate(row[1] != null ? row[1].toString() : null);
				dto.setRemarks(row[2] != null ? row[2].toString() : null);
				dto.setAuditYear(row[3] != null ? row[3].toString() : null);
				dto.setNormParameterFKId(row[4] != null ? row[4].toString() : null);
				
				dtoList.add(dto);
			}
			aopMessageVM.setCode(200);
			aopMessageVM.setMessage("Data fetched successfully");
			aopMessageVM.setData(dtoList);
			return aopMessageVM;
		} catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format for Plant ID", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}

	public List<Object[]> getManualExclusionDatesFromSP(String plantFKId, String year, String procedureName) {
		try {
			String sql = "EXEC " + "[" + procedureName + "]" + " @plantFKId = :plantFKId, @year = :year";

			Query query = entityManager.createNativeQuery(sql);
			query.setParameter("plantFKId", plantFKId);
			query.setParameter("year", year);

			return query.getResultList();
		} catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format for Plant ID", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}

	@Transactional 
	public List<ManualExclusionDatesDTO> saveManualExclusionDates(List<ManualExclusionDatesDTO> manualExclusionDatesDTOList, String year) {

		if(year == null || year.isEmpty()) {
			throw new RestInvalidArgumentException("Year is required", null);
		}

		List<ManualExclusionDatesDTO> failedRecords = new ArrayList<>();

		List<Object[]> updates = new ArrayList<>();
		List<Object[]> inserts = new ArrayList<>();

		for (ManualExclusionDatesDTO manualExclusionDatesDTO : manualExclusionDatesDTOList) {
		UUID normParameterFKId = UUID.fromString(manualExclusionDatesDTO.getNormParameterFKId());
		String id = manualExclusionDatesDTO.getId();
		String attributeValue = manualExclusionDatesDTO.getDate();
		String remark = manualExclusionDatesDTO.getRemarks();

		if(normParameterFKId == null || normParameterFKId.toString().isEmpty()) { 
			throw new RestInvalidArgumentException("Norm parameter FK ID is required", null);
		}
	       NormParameters normParameters = normParametersRepository.findById(normParameterFKId).get();

		   if(normParameters == null) { 
			throw new RestInvalidArgumentException("Norm parameter not found", null);
		   }


		   if(id == null) {
			inserts.add(new Object[] { attributeValue, remark, year, 4, normParameterFKId });
		   }
		   else {
			updates.add(new Object[] { attributeValue, remark, id });
		   }


		}

		if (!updates.isEmpty()) {
            String updateSql = "UPDATE NormAttributeTransactions SET AttributeValue = ?, Remarks = ? WHERE Id = ?";
            jdbcTemplate.batchUpdate(updateSql, updates);
        }

		if (!inserts.isEmpty()) {
            String insertSql = "INSERT INTO NormAttributeTransactions (AttributeValue, Remarks, AuditYear, AOPMonth, NormParameter_FK_Id) VALUES (?, ?, ?, ?, ?)";
            jdbcTemplate.batchUpdate(insertSql, inserts);
        }

		return failedRecords;
	}

	@Transactional 
	public AOPMessageVM deleteManualExclusionDates(List<ManualExclusionDatesDTO> manualExclusionDatesDTOList) { 

		List<Object[]> deletes = new ArrayList<>();

		for (ManualExclusionDatesDTO manualExclusionDatesDTO : manualExclusionDatesDTOList) {

	   if(manualExclusionDatesDTO.getId() == null || manualExclusionDatesDTO.getId().isEmpty()) {
		throw new RestInvalidArgumentException("Id is required", null);
	   }
		deletes.add(new Object[] { manualExclusionDatesDTO.getId() });
		}

		if (!deletes.isEmpty()) {
            String deleteSql = "DELETE FROM NormAttributeTransactions WHERE Id = ?";
            jdbcTemplate.batchUpdate(deleteSql, deletes);
        }

		return new AOPMessageVM(200, deletes.size() + " Records deleted successfully", null);
	}

	public AOPMessageVM getShutDownCatChemData(String year, UUID plantFKId) {
        try {
			String procedureName = "Get_ShutDown_CatChem";
            String sql = "EXEC " + "[" + procedureName + "]" + " @plantId = ?, @AOPYear = ?";

            List<ShutDownCatChemDTO> data = jdbcTemplate.query(sql, (rs, rowNum) -> {
                return ShutDownCatChemDTO.builder()
                    .normParameterFKId(rs.getString("NormParameter_FK_Id"))
                    .displayName(rs.getString("DisplayName"))
                    .uom(rs.getString("UOM"))
                    .sapMaterialCode(rs.getString("SapMaterialCode"))
                    .apr(rs.getDouble("Apr"))
                    .may(rs.getDouble("May"))
                    .jun(rs.getDouble("Jun"))
                    .jul(rs.getDouble("Jul"))
                    .aug(rs.getDouble("Aug"))
                    .sep(rs.getDouble("Sep"))
                    .oct(rs.getDouble("Oct"))
                    .nov(rs.getDouble("Nov"))
                    .dec(rs.getDouble("Dec"))
					.jan(rs.getDouble("Jan"))
					.feb(rs.getDouble("Feb"))
					.mar(rs.getDouble("Mar"))
					.remarks(rs.getString("Remarks"))
					.type(rs.getString("Type"))
					.displayOrder(rs.getInt("DisplayOrder"))
					//.isEditable(rs.getBoolean("IsEditable"))
                    .build();
            }, plantFKId, year);

            Map<String, Object> map = new HashMap<>();
            map.put("Data", data);

            AOPMessageVM response = new AOPMessageVM();
            response.setCode(200);
            response.setData(map);
            response.setMessage("Data fetched successfully");
            return response;

        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

	@Transactional 
	public List<ShutDownCatChemDTO> saveShutDownCatChemData(String year, String plantFKId,
			List<ShutDownCatChemDTO> shutDownCatChemDTOList) {
		try {
			List<ShutDownCatChemDTO> failedList = new ArrayList<>();
	
			for (ShutDownCatChemDTO shutDownCatChemDTO : shutDownCatChemDTOList) {
				
				if (shutDownCatChemDTO.getSaveStatus() != null
						&& shutDownCatChemDTO.getSaveStatus().equalsIgnoreCase("Failed")) {
					failedList.add(shutDownCatChemDTO);
					continue;
				}

			for (int i = 1; i <= 12; i++) {
				
				saveShutDownCatChemData(shutDownCatChemDTO, i, year);
				
			}
			
			if("Failed".equalsIgnoreCase(shutDownCatChemDTO.getSaveStatus())) {
				failedList.add(shutDownCatChemDTO);
			}
		}

			Plants plant = plantsRepository.findById(UUID.fromString(plantFKId)).get();
	    	Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
	    	String dependentScreen = aopCalculationUtility.resolveDependentScreen("configuration", vertical.getName());
	        aopCalculationUtility.enableCalculateButton(plantFKId, year, dependentScreen);
		return failedList;
			
		} catch (Exception ex) {
			throw new RuntimeException("Failed to save shut down cat chem data", ex);
		}
	}


	public void saveShutDownCatChemData(ShutDownCatChemDTO shutDownCatChemDTO, Integer i, String year) {

		UUID normParameterFKId = UUID.fromString(shutDownCatChemDTO.getNormParameterFKId());
		Double attributeValue = getAttributeValueForShutDownCatChem(shutDownCatChemDTO, i);
		String remark = shutDownCatChemDTO.getRemarks();

	Optional<NormAttributeTransactions> existingRecord = normAttributeTransactionsRepository
			.findByNormParameterFKIdAndAOPMonthAndAuditYear(normParameterFKId, i, year);

	NormAttributeTransactions normAttributeTransactions;

	if (existingRecord.isPresent()) {
		normAttributeTransactions = existingRecord.get();
		normAttributeTransactions.setModifiedOn(new Date());
		// Double existingValue = normAttributeTransactions.getAttributeValue() != null ? Double.parseDouble(normAttributeTransactions.getAttributeValue()) : null;
		// boolean isRemarkValidationPassed = isRemarkValidationPassedForShutDownCatChem(attributeValue, existingValue, remark, normAttributeTransactions.getRemarks());
		// if(!isRemarkValidationPassed) { 
		// 	shutDownCatChemDTO.setSaveStatus("Failed");
		// 	shutDownCatChemDTO.setErrDescription("Please update remark");
		// 	return;
		// }
	} else {

		normAttributeTransactions = new NormAttributeTransactions();
		normAttributeTransactions.setCreatedOn(new Date());
		normAttributeTransactions.setNormParameterFKId(normParameterFKId);
		normAttributeTransactions.setAopMonth(i);
		normAttributeTransactions.setAuditYear(year);
	}

	normAttributeTransactions
			.setAttributeValue(attributeValue != null ? attributeValue.toString() : "0.0");
	normAttributeTransactions.setRemarks(remark);
	normAttributeTransactions.setUserName(Utility.getUserName());
	normAttributeTransactionsRepository.save(normAttributeTransactions);
}

private boolean isRemarkValidationPassedForShutDownCatChem(Double newValue, Double existingValue, String newRemark, String existingRemark) {
  
	if(existingValue == null || newValue == null) {
		return true;
	}
	// Check if the value has changed (null-safe)
    boolean valueChanged = !Objects.equals(newValue, existingValue);
    
    if (valueChanged) {
        // If the value changed, the remark must be updated (must not be null/empty and must differ from the existing remark)
        boolean isRemarkUpdated = newRemark != null 
                && !newRemark.trim().isEmpty() 
                && !Objects.equals(newRemark, existingRemark);
        return isRemarkUpdated;
    }
    
   // return true if values not changed
    return true;
}

public Double getAttributeValueForShutDownCatChem(ShutDownCatChemDTO shutDownCatChemDTO, Integer i) {
	switch (i) {
		case 1:
			return shutDownCatChemDTO.getJan();
		case 2:
			return shutDownCatChemDTO.getFeb();
		case 3:
			return shutDownCatChemDTO.getMar();
		case 4:
			return shutDownCatChemDTO.getApr();
		case 5:
			return shutDownCatChemDTO.getMay();
		case 6:
			return shutDownCatChemDTO.getJun();
		case 7:
			return shutDownCatChemDTO.getJul();
		case 8:
			return shutDownCatChemDTO.getAug();
		case 9:
			return shutDownCatChemDTO.getSep();
		case 10:
			return shutDownCatChemDTO.getOct();
		case 11:
			return shutDownCatChemDTO.getNov();
		case 12:
			return shutDownCatChemDTO.getDec();

	}
	return shutDownCatChemDTO.getJan();
}

public boolean isVgohtWithThreeValues(String plantId) {

	Plants plant = plantsRepository.findById(UUID.fromString(plantId)).get();
	Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();

	boolean vgoht = vertical.getName().equalsIgnoreCase("VGOHT");
	boolean dht1 = plant.getName().equalsIgnoreCase("DHT1");
	boolean dht2 = plant.getName().equalsIgnoreCase("DHT2");
	boolean VGOHT1 = plant.getName().equalsIgnoreCase("VGOHT1");
	boolean VGOHT2 = plant.getName().equalsIgnoreCase("VGOHT2");
	boolean VGOHT3 = plant.getName().equalsIgnoreCase("VGOHT3");
	boolean VGOHT4 = plant.getName().equalsIgnoreCase("VGOHT4");
	boolean KHT = plant.getName().equalsIgnoreCase("KHT");
	boolean CNHT = plant.getName().equalsIgnoreCase("CNHT");
	boolean LCOHC = plant.getName().equalsIgnoreCase("LCOHC");
	boolean DHDS1 = plant.getName().equalsIgnoreCase("DHDS1");
	boolean DHDS2 = plant.getName().equalsIgnoreCase("DHDS2");

	boolean isVgohtWithThreeValues = vgoht && (dht1 || dht2 || VGOHT1 || VGOHT2 || VGOHT3 || VGOHT4 || KHT || LCOHC || DHDS1 || DHDS2 || CNHT);

	return isVgohtWithThreeValues;
}

// ─── Shutdown CatChem Excel Export ───────────────────────────────────────────

public byte[] createShutDownCatChemExcel(String year, String plantFKId, boolean isAfterSave,
		List<ShutDownCatChemDTO> dtoList) {
	try {
		if (!isAfterSave) {
			AOPMessageVM result = getShutDownCatChemData(year, UUID.fromString(plantFKId));
			if (result != null && result.getData() != null) {
				@SuppressWarnings("unchecked")
				Map<String, Object> dataMap = (Map<String, Object>) result.getData();
				@SuppressWarnings("unchecked")
				List<ShutDownCatChemDTO> fetched = (List<ShutDownCatChemDTO>) dataMap.get("Data");
				dtoList = fetched;
			}
		}

		if (dtoList == null) {
			dtoList = new ArrayList<>();
		}

		List<String> monthHeaders = buildShutDownMonthHeaders(year);
		// Column index of normParameterFKId: 3 fixed cols + 12 months + 1 Remarks = 16
		int normParamColIdx = 16;

		try (Workbook workbook = new XSSFWorkbook();
			 ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {

			Sheet sheet = workbook.createSheet("ShutDownCatChem");
			int currentRow = 0;

			List<String> headers = new ArrayList<>(Arrays.asList("SAP Mat Code", "Particulars", "UOM"));
			headers.addAll(monthHeaders);
			headers.add("Remarks");
			headers.add("normParameterFKId");
			if (isAfterSave) {
				headers.add("Status");
				headers.add("Error Description");
			}

			Row headerRow = sheet.createRow(currentRow++);
			for (int col = 0; col < headers.size(); col++) {
				Cell cell = headerRow.createCell(col);
				cell.setCellValue(headers.get(col));
				cell.setCellStyle(Utility.createBoldBorderedStyle(workbook));
			}

			CellStyle borderedStyle = Utility.createBorderedStyle(workbook);

			for (ShutDownCatChemDTO dto : dtoList) {
				Row row = sheet.createRow(currentRow++);
				List<Object> rowData = new ArrayList<>();
				rowData.add(dto.getSapMaterialCode());
				rowData.add(dto.getDisplayName());
				rowData.add(dto.getUom());
				// 12 months in fiscal order: Apr → Mar
				rowData.add(dto.getApr());
				rowData.add(dto.getMay());
				rowData.add(dto.getJun());
				rowData.add(dto.getJul());
				rowData.add(dto.getAug());
				rowData.add(dto.getSep());
				rowData.add(dto.getOct());
				rowData.add(dto.getNov());
				rowData.add(dto.getDec());
				rowData.add(dto.getJan());
				rowData.add(dto.getFeb());
				rowData.add(dto.getMar());
				rowData.add(dto.getRemarks());
				rowData.add(dto.getNormParameterFKId());
				if (isAfterSave) {
					rowData.add(dto.getSaveStatus());
					rowData.add(dto.getErrDescription());
				}

				for (int col = 0; col < rowData.size(); col++) {
					Cell cell = row.createCell(col);
					Object value = rowData.get(col);
					if (value instanceof Number) {
						cell.setCellValue(((Number) value).doubleValue());
					} else if (value != null) {
						cell.setCellValue(value.toString());
					} else {
						cell.setCellValue("");
					}
					cell.setCellStyle(borderedStyle);
				}
			}

			// Auto-size all visible columns (up to but not including the hidden one)
			for (int col = 0; col < normParamColIdx; col++) {
				sheet.autoSizeColumn(col);
			}
			// Hide normParameterFKId column
			sheet.setColumnHidden(normParamColIdx, true);

			workbook.write(outputStream);
			return outputStream.toByteArray();
		}
	} catch (Exception e) {
		e.printStackTrace();
		return new byte[0];
	}
}

/**
 * Builds dynamic month header labels for a fiscal year.
 * Input format: "yyyy-yy" (e.g. "2026-27")
 * Output: ["Apr-26","May-26","Jun-26","Jul-26","Aug-26","Sep-26","Oct-26","Nov-26","Dec-26","Jan-27","Feb-27","Mar-27"]
 */
private List<String> buildShutDownMonthHeaders(String year) {
	String[] parts = year.split("-");
	// Last two digits of start year (e.g. "26" from "2026")
	String startSuffix = parts[0].length() >= 2 ? parts[0].substring(parts[0].length() - 2) : parts[0];
	// End year suffix (e.g. "27")
	String endSuffix = parts.length > 1 ? parts[1] : String.valueOf(Integer.parseInt(startSuffix) + 1);

	String[] monthNames = {"Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec", "Jan", "Feb", "Mar"};
	List<String> result = new ArrayList<>();
	for (int i = 0; i < monthNames.length; i++) {
		// Indices 0–8 → Apr–Dec → start year; indices 9–11 → Jan–Mar → end year
		String suffix = (i < 9) ? startSuffix : endSuffix;
		result.add(monthNames[i] + "-" + suffix);
	}
	return result;
}

// ─── Shutdown CatChem Excel Read ─────────────────────────────────────────────

public List<ShutDownCatChemDTO> readShutDownCatChemExcel(InputStream inputStream) {
	List<ShutDownCatChemDTO> resultList = new ArrayList<>();
	try (Workbook workbook = new XSSFWorkbook(inputStream)) {
		Sheet sheet = workbook.getSheetAt(0);
		Iterator<Row> rowIterator = sheet.iterator();
		if (rowIterator.hasNext()) {
			rowIterator.next(); // skip header row
		}
		while (rowIterator.hasNext()) {
			Row row = rowIterator.next();
			if (row == null || isRowEmpty(row)) {
				continue;
			}
			ShutDownCatChemDTO dto = new ShutDownCatChemDTO();
			try {
				// Col 0: SAP Mat Code
				dto.setSapMaterialCode(getStringCellValueForShutDown(row.getCell(0)));
				// Col 1: Particulars (displayName)
				dto.setDisplayName(getStringCellValueForShutDown(row.getCell(1)));
				// Col 2: UOM
				dto.setUom(getStringCellValueForShutDown(row.getCell(2)));
				// Col 3–14: months in fiscal order Apr → Mar
				dto.setApr(getNumericCellValueForShutDown(row.getCell(3)));
				dto.setMay(getNumericCellValueForShutDown(row.getCell(4)));
				dto.setJun(getNumericCellValueForShutDown(row.getCell(5)));
				dto.setJul(getNumericCellValueForShutDown(row.getCell(6)));
				dto.setAug(getNumericCellValueForShutDown(row.getCell(7)));
				dto.setSep(getNumericCellValueForShutDown(row.getCell(8)));
				dto.setOct(getNumericCellValueForShutDown(row.getCell(9)));
				dto.setNov(getNumericCellValueForShutDown(row.getCell(10)));
				dto.setDec(getNumericCellValueForShutDown(row.getCell(11)));
				dto.setJan(getNumericCellValueForShutDown(row.getCell(12)));
				dto.setFeb(getNumericCellValueForShutDown(row.getCell(13)));
				dto.setMar(getNumericCellValueForShutDown(row.getCell(14)));
				// Col 15: Remarks
				dto.setRemarks(getStringCellValueForShutDown(row.getCell(15)));
				// Col 16: normParameterFKId (hidden)
				dto.setNormParameterFKId(getStringCellValueForShutDown(row.getCell(16)));
			} catch (Exception e) {
				e.printStackTrace();
				dto.setSaveStatus("Failed");
				dto.setErrDescription(e.getMessage() != null ? e.getMessage() : "Failed to read row");
			}
			resultList.add(dto);
		}
	} catch (Exception e) {
		throw new RuntimeException("Failed to read ShutDown CatChem Excel", e);
	}
	return resultList;
}

// ─── Shutdown CatChem Import ──────────────────────────────────────────────────

@Transactional
public AOPMessageVM importShutDownCatChemData(String year, String plantFKId, MultipartFile file) {
	AOPMessageVM aopMessageVM = new AOPMessageVM();
	try {
		List<ShutDownCatChemDTO> data = readShutDownCatChemExcel(file.getInputStream());
		List<ShutDownCatChemDTO> failedList = saveShutDownCatChemData(year, plantFKId, data);

		if (failedList != null && !failedList.isEmpty()) {
			byte[] fileByteArray = createShutDownCatChemExcel(year, plantFKId, true, failedList);
			String base64File = Base64.getEncoder().encodeToString(fileByteArray);
			aopMessageVM.setData(base64File);
			aopMessageVM.setCode(400);
			aopMessageVM.setMessage("Partial data has been saved");
		} else {
			aopMessageVM.setCode(200);
			aopMessageVM.setMessage("All data has been saved successfully");
		}
		return aopMessageVM;
	} catch (Exception e) {
		e.printStackTrace();
		aopMessageVM.setCode(500);
		aopMessageVM.setMessage("Error importing data: " + e.getMessage());
		return aopMessageVM;
	}
}

// ─── Shutdown CatChem cell-read helpers ──────────────────────────────────────

private static String getStringCellValueForShutDown(Cell cell) {
	if (cell == null || cell.getCellType() == CellType.BLANK) {
		return null;
	}
	cell.setCellType(CellType.STRING);
	String val = cell.getStringCellValue().trim();
	return val.isEmpty() ? null : val;
}

private static Double getNumericCellValueForShutDown(Cell cell) {
	if (cell == null || cell.getCellType() == CellType.BLANK) {
		return null;
	}
	if (cell.getCellType() == CellType.NUMERIC) {
		return cell.getNumericCellValue();
	}
	if (cell.getCellType() == CellType.STRING) {
		String val = cell.getStringCellValue().trim();
		if (val.isEmpty()) return null;
		try {
			return Double.parseDouble(val);
		} catch (NumberFormatException e) {
			return null;
		}
	}
	return null;
}

}
