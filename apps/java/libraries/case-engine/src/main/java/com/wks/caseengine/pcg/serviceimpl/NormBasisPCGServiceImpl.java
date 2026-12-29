package com.wks.caseengine.pcg.serviceimpl;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.apache.commons.io.output.ByteArrayOutputStream;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import com.wks.caseengine.pcg.service.NormBasisPCGService;
import com.wks.caseengine.entity.NormAttributeTransactions;
import com.wks.caseengine.entity.Plants;
import com.wks.caseengine.entity.Sites;
import com.wks.caseengine.entity.Verticals;
import com.wks.caseengine.exception.RestInvalidArgumentException;
import com.wks.caseengine.message.vm.AOPMessageVM;
import com.wks.caseengine.repository.NormAttributeTransactionsRepository;
import com.wks.caseengine.repository.PlantsRepository;
import com.wks.caseengine.repository.SiteRepository;
import com.wks.caseengine.repository.VerticalsRepository;
import com.wks.caseengine.utility.AOPCalculationUtility;
import com.wks.caseengine.utility.Utility;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Optional;
import jakarta.persistence.EntityManager;
import jakarta.persistence.ParameterMode;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import jakarta.persistence.StoredProcedureQuery;
import com.wks.caseengine.dto.NormBasisPCGDTO;
import com.wks.caseengine.pcg.dto.GasifierDropdownAopBasisDTO;
import com.wks.caseengine.pcg.dto.GasifierO2DafFilterDTO;
import com.wks.caseengine.pcg.dto.OtherMonthlyInputs;
import com.wks.caseengine.pcg.dto.TCGTransactionDTO;
import com.wks.caseengine.pcg.dto.TCGTransactionDropDownDTO;
import com.wks.caseengine.pcg.dto.TargetActualDafThroughtFilterDTO;
import com.wks.caseengine.pcg.dto.TargetGasifierFilterDTO;

@Service
public class NormBasisPCGServiceImpl implements NormBasisPCGService {

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private PlantsRepository plantsRepository;

	@Autowired
	private VerticalsRepository verticalRepository;

	@Autowired
	private SiteRepository siteRepository;

	@PersistenceContext
	private EntityManager entityManager;

	@Autowired
	private NormAttributeTransactionsRepository transactionsRepository;

	@Autowired
	private AOPCalculationUtility aopCalculationUtility;

	@Override
	public List<NormBasisPCGDTO> getAllNormBasis(UUID plantId, String aopYear) {

		Plants plant = plantsRepository.findById(plantId)
				.orElseThrow(() -> new IllegalArgumentException("Invalid plant ID"));
		Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
		Sites site = siteRepository.findById(plant.getSiteFkId()).get();

		String refinedPlantName = plant.getName().replace(" ", "_");

		String procedureName = vertical.getName() + "_" + site.getName() + "_" + refinedPlantName + "_GetConfiguration";
		List<NormBasisPCGDTO> normBasisDTOs = fetchNormBasisFromProcedure(plantId, aopYear, procedureName);
		return normBasisDTOs;
	}

	private List<NormBasisPCGDTO> fetchNormBasisFromProcedure(UUID plantId, String aopYear, String procedureName) {

		String sql = "EXEC " + procedureName + " @plantId = ?, @aopYear = ?";

		List<Object[]> rows = jdbcTemplate.query(sql, (rs, rowNum) -> {
			int columnCount = rs.getMetaData().getColumnCount();
			Object[] row = new Object[columnCount];
			for (int i = 0; i < columnCount; i++) {
				row[i] = rs.getObject(i + 1);
			}
			return row;
		}, plantId.toString(), aopYear);

		List<NormBasisPCGDTO> resultList = new ArrayList<>();

		for (Object[] row : rows) {
			NormBasisPCGDTO dto = new NormBasisPCGDTO();

			String idStr = row[0] != null ? row[0].toString() : null;
			UUID normParameterFkId = (idStr != null && !idStr.isBlank()) ? UUID.fromString(idStr) : null;

			dto.setNormParameterFkId(normParameterFkId);
			dto.setDisplayName(row[1] != null ? row[1].toString() : "");
			dto.setDependantAttributeId(row[2] != null ? row[2].toString() : "");
			dto.setTargetValue(row[3] != null ? row[3].toString() : "");
			dto.setRange(row[4] != null ? row[4].toString() : "");
			dto.setSelection(row[5] != null ? row[5].toString() : "");
			dto.setRemarks(row[6] != null ? row[6].toString() : "");
			dto.setUom(row[7] != null ? row[7].toString() : "");
			dto.setNormParameterTypeDisplayName(row[8] != null ? row[8].toString() : "");
			dto.setDataType(row[9] != null ? row[9].toString() : "");
			dto.setDependentAttributeConfig(row[10] != null ? row[10].toString() : "");
			boolean isEditable = false;
			if (row.length > 11 && row[11] != null) {
				if (row[11] instanceof Boolean) {
					isEditable = (Boolean) row[11];
				} else if (row[11] instanceof Number) {
					isEditable = ((Number) row[11]).intValue() == 1;
				}
			}
			dto.setIsEditable(isEditable);

			resultList.add(dto);
		}

		return resultList;
	}

	@Transactional
	public AOPMessageVM saveNormBasis(List<NormBasisPCGDTO> normBasisDTOList, String aopYear, String plantId) {

		Plants plant = plantsRepository.findById(UUID.fromString(plantId)).get();
		Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();

		if (normBasisDTOList == null || normBasisDTOList.isEmpty()) {
			return null;
		}

		for (NormBasisPCGDTO dto : normBasisDTOList) {
			UUID paramId = dto.getNormParameterFkId();
			if (paramId == null) {
				continue;
			}

			String remarks = dto.getRemarks() != null ? dto.getRemarks() : "";
			saveOrUpdateTransaction(paramId, 4, aopYear, dto.getTargetValue(), remarks);
			saveOrUpdateTransaction(paramId, 5, aopYear, dto.getRange(), remarks);
			saveOrUpdateTransaction(paramId, 6, aopYear, dto.getSelection(), remarks);
		}
		String dependentScreen = aopCalculationUtility.resolveDependentScreen("configuration", vertical.getName());
		aopCalculationUtility.enableCalculateButton(plantId.toString(), aopYear, dependentScreen);

		AOPMessageVM aopMessageVM = new AOPMessageVM();
		aopMessageVM.setCode(200);
		aopMessageVM.setData(aopMessageVM);
		aopMessageVM.setMessage("Data Update successfully");
		return aopMessageVM;
	}

	private void saveOrUpdateTransaction(UUID normParameterFKId, Integer aopMonth, String auditYear,
	        String attributeValue, String remarks) {

	    try {
	        Optional<NormAttributeTransactions> existingOpt = transactionsRepository
	                .findByNormParameterFKIdAndAopMonthAndAuditYear(normParameterFKId, aopMonth, auditYear);

	        NormAttributeTransactions transaction;
	        Date currentDate = new Date();

	        if (existingOpt.isPresent()) {
	            transaction = existingOpt.get();
	            transaction.setAttributeValue(attributeValue != null ? attributeValue : "");
	            transaction.setRemarks(remarks != null ? remarks : "");
	            transaction.setModifiedOn(currentDate);
	            transaction.setUserName(Utility.getUserName());
	        } else {
	            transaction = new NormAttributeTransactions();
	            transaction.setNormParameterFKId(normParameterFKId);
	            transaction.setAopMonth(aopMonth);
	            transaction.setAuditYear(auditYear);
	            transaction.setAttributeValue(attributeValue != null ? attributeValue : "");
	            transaction.setRemarks(remarks != null ? remarks : "");
	            transaction.setCreatedOn(currentDate);
	            transaction.setModifiedOn(currentDate);
	            transaction.setUserName(Utility.getUserName());
	        }

	        transactionsRepository.save(transaction);

	    } catch (IllegalArgumentException e) {
	        throw new RestInvalidArgumentException("Invalid argument provided for transaction saving", e);
	    } catch (DataAccessException dae) {
	        throw new RuntimeException("Database error occurred while saving transaction record", dae);
	    } catch (Exception ex) {
	        throw new RuntimeException("Failed to save or update norm attribute transaction", ex);
	    }
	}
	
	@Override
	public AOPMessageVM LoadButtonNormCalculation(UUID plantId, String aopYear, UUID siteId, String periodFrom,
			String periodTo) {
		Plants plant = plantsRepository.findById(plantId).get();
		Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
		Sites site = siteRepository.findById(plant.getSiteFkId()).get();

		boolean crude = vertical.getName().equalsIgnoreCase("CRUDE");

		String procedureName = null;

		if (crude) {
			procedureName = vertical.getName() + "_" + site.getName() + "_LoadConfiguration";
		} else {
			procedureName = vertical.getName() + "_" + site.getName() + "_" + plant.getName() + "_" + "NormCalculation";
		}

		String errorMessage = executeNormCalculationProcedure(plantId, aopYear, siteId, periodFrom, periodTo,
				procedureName);

		AOPMessageVM aopMessageVM = new AOPMessageVM();

		if (errorMessage != null) {

			aopMessageVM.setCode(422);
			aopMessageVM.setMessage(errorMessage);
			return aopMessageVM;

		}

		aopMessageVM.setCode(200);
		aopMessageVM.setMessage("Norm Calculations Executed Successfully");
		return aopMessageVM;

	}

	@Override
	public List<GasifierDropdownAopBasisDTO> getGasifierDropdownAopBasis(UUID plantId, String aopYear) {

		Plants plant = plantsRepository.findById(plantId).get();
		Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
		Sites site = siteRepository.findById(plant.getSiteFkId()).get();

		String procedureName = vertical.getName() + "_" + site.getName()  + "_GetGasifierDropdownAopBasisFilter";

		String sql = "EXEC " + "[" + procedureName + "]" + " @plantId = ?, @aopYear = ?";

		return jdbcTemplate.query(sql, (rs, rowNum) -> {
			String id = null;
			try {
				id = rs.getString("id");
			} catch (Exception e1) {
				try {
					id = rs.getString("Id");
				} catch (Exception ignored) {}
			}
			return GasifierDropdownAopBasisDTO.builder()
					.id(id)
					.name(rs.getString("name"))
					.displayName(rs.getString("displayName"))
					.configuration(rs.getString("configuration"))
					.build();
		}, plantId.toString(), aopYear);
	}

	@Override
	public List<TargetGasifierFilterDTO> getTargetGasifierFilters(UUID plantId, String aopYear) {

		Plants plant = plantsRepository.findById(plantId).get();
		Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
		Sites site = siteRepository.findById(plant.getSiteFkId()).get();

		String procedureName = vertical.getName() + "_" + site.getName()  + "_GetTargetGasifierFilter";
		String sql = "EXEC " + "[" + procedureName + "]" + " @plantId = ?, @aopYear = ?";

		return jdbcTemplate.query(sql, (rs, rowNum) -> {
			String idStr = null;
			String operationName = null;
			String displayName = null;
			String gConfiguration = null;
			String actualDAFThroughput = null;
			String minDAFThroughput = null;
			String maxDAFThroughput = null;
			String siteIdStr = null;

			try { idStr = rs.getString("Id"); } catch (Exception ignored) {}
			try { operationName = rs.getString("OperationName"); } catch (Exception ignored) {}
			try { displayName = rs.getString("DisplayName"); } catch (Exception ignored) {}
			try { gConfiguration = rs.getString("GConfiguration"); } catch (Exception ignored) {}
			try { actualDAFThroughput = rs.getString("ActualDAFThroughput"); } catch (Exception ignored) {}
			try { minDAFThroughput = rs.getString("MinDAFThroughput"); } catch (Exception ignored) {}
			try { maxDAFThroughput = rs.getString("MaxDAFThroughput"); } catch (Exception ignored) {}
			try { siteIdStr = rs.getString("SiteId"); } catch (Exception ignored) {}

			return TargetGasifierFilterDTO.builder()
					.id(idStr != null && !idStr.isBlank() ? UUID.fromString(idStr) : null)
					.operationName(operationName)
					.displayName(displayName)
					.gConfiguration(gConfiguration)
					.actualDAFThroughput(actualDAFThroughput)
					.minDAFThroughput(minDAFThroughput)
					.maxDAFThroughput(maxDAFThroughput)
					.siteId(siteIdStr != null && !siteIdStr.isBlank() ? UUID.fromString(siteIdStr) : null)
					.build();
		}, plantId.toString(), aopYear);
	}

	private String executeNormCalculationProcedure(UUID plantId, String aopYear, UUID siteId, String periodFrom,
			String periodTo, String procedureName) {

		try {
			String sanitizedProcedureName = procedureName;
			if (!sanitizedProcedureName.startsWith("[") && !sanitizedProcedureName.endsWith("]")) {
				sanitizedProcedureName = "[" + sanitizedProcedureName + "]";
			}

			StoredProcedureQuery query = entityManager.createStoredProcedureQuery(sanitizedProcedureName);

			// Input parameters
			query.registerStoredProcedureParameter("plantId", String.class, ParameterMode.IN);
			query.registerStoredProcedureParameter("AOPYear", String.class, ParameterMode.IN);
			query.registerStoredProcedureParameter("siteid", String.class, ParameterMode.IN);
			query.registerStoredProcedureParameter("PeriodFrom", String.class, ParameterMode.IN);
			query.registerStoredProcedureParameter("PeriodTo", String.class, ParameterMode.IN);

			// OUTPUT parameter
			query.registerStoredProcedureParameter("ErrorMessage", String.class, ParameterMode.OUT);

			query.setParameter("plantId", plantId.toString());
			query.setParameter("AOPYear", aopYear);
			query.setParameter("siteid", siteId.toString());
			query.setParameter("PeriodFrom", periodFrom);
			query.setParameter("PeriodTo", periodTo);

			query.execute();

			try {
				query.getResultList(); // flush any pending result sets
			} catch (Exception ignored) {
			}

			String errorMessage = (String) query.getOutputParameterValue("ErrorMessage");

			System.out.println("errorMessage string: " + errorMessage);

			return errorMessage;

		} catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format for Plant ID", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to execute procedure", ex);
		}
	}

	@Transactional
	@Override
	public AOPMessageVM saveTargetGasifierFilters(TargetGasifierFilterDTO targetGasifierFilterDTO, String year) {

		UUID normParameterFKId = targetGasifierFilterDTO.getNormParameterId();
		String attributeValue = targetGasifierFilterDTO.getGOperation();

	Optional<NormAttributeTransactions> existingRecord = transactionsRepository
			.findByNormParameterFKIdAndAOPMonthAndAuditYear(normParameterFKId, 4, year);

	NormAttributeTransactions normAttributeTransactions;

	if (existingRecord.isPresent()) {
		normAttributeTransactions = existingRecord.get();
		normAttributeTransactions.setModifiedOn(new Date());
		
	} else {

		normAttributeTransactions = new NormAttributeTransactions();
		normAttributeTransactions.setCreatedOn(new Date());
		normAttributeTransactions.setNormParameterFKId(normParameterFKId);
		normAttributeTransactions.setAopMonth(4);
		normAttributeTransactions.setAuditYear(year);
	}

	normAttributeTransactions
			.setAttributeValue(attributeValue != null ? attributeValue.toString() : "");

	normAttributeTransactions.setUserName(Utility.getUserName());
	transactionsRepository.save(normAttributeTransactions);

	UUID plantId = targetGasifierFilterDTO.getPlantId();
	if(plantId != null) { 
		Plants plant = plantsRepository.findById(plantId).get();
		Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
		String dependentScreen = aopCalculationUtility.resolveDependentScreen("configuration", vertical.getName());
		aopCalculationUtility.enableCalculateButton(plantId.toString(), year, dependentScreen);
	}

	AOPMessageVM aopMessageVM = new AOPMessageVM();
	aopMessageVM.setCode(200);
	aopMessageVM.setMessage("Target Gasifier Filters Saved Successfully");
	return aopMessageVM;
}

	@Override
	public List<TargetActualDafThroughtFilterDTO> getTargetActualDafThroughtFilter(UUID plantId, String aopYear) {

		Plants plants = plantsRepository.findById(plantId).orElseThrow(() -> new RuntimeException("Plant not found"));
        String verticalName = verticalRepository.findById(plants.getVerticalFKId()).orElseThrow(() -> new RuntimeException("Vertical not found")).getName();
        String siteName = siteRepository.findById(plants.getSiteFkId()).orElseThrow(() -> new RuntimeException("Site not found")).getName();

        String procedureName = verticalName + "_" + siteName + "_GetTargetActualDafThroughtFilter";

		String sql = "EXEC " + "[" + procedureName + "]" + " @plantId = ?, @aopYear = ?";

		return jdbcTemplate.query(sql, (rs, rowNum) -> {
			String normParamIdStr = rs.getString("NormParameterId");
			String plantIdStr = rs.getString("PlantId");

			return TargetActualDafThroughtFilterDTO.builder()
					.normParameterId(normParamIdStr != null && !normParamIdStr.isBlank()
							? UUID.fromString(normParamIdStr) : null)
					.displayName(rs.getString("DisplayName"))
					.targetValue(rs.getObject("TargetValue") != null
							? rs.getDouble("TargetValue") : null)
					.range(rs.getObject("Range") != null
							? rs.getDouble("Range") : null)
					.remarks(rs.getString("Remarks"))
					.aopYear(rs.getString("aopYear"))
					.plantId(plantIdStr != null && !plantIdStr.isBlank()
							? UUID.fromString(plantIdStr) : null)
					.uom(rs.getString("UOM"))
					.build();
		}, plantId.toString(), aopYear);
	}

	@Transactional
	@Override
	public AOPMessageVM saveTargetActualDafThroughtFilter(List<TargetActualDafThroughtFilterDTO> targetActualDafThroughtFilterDTOList, String year) {

      for (TargetActualDafThroughtFilterDTO targetActualDafThroughtFilterDTO : targetActualDafThroughtFilterDTOList) {
        Double targetValue = targetActualDafThroughtFilterDTO.getTargetValue();
        Double range = targetActualDafThroughtFilterDTO.getRange();
        String remarks = targetActualDafThroughtFilterDTO.getRemarks();

        saveTargetActualDafThroughtFilterData(targetValue, 4, year, targetActualDafThroughtFilterDTO.getNormParameterId(), remarks);
        saveTargetActualDafThroughtFilterData(range, 5, year, targetActualDafThroughtFilterDTO.getNormParameterId(), remarks);
      }

	  UUID plantId = targetActualDafThroughtFilterDTOList.get(0).getPlantId();
		if(plantId != null) { 
			Plants plant = plantsRepository.findById(plantId).get();
			Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
			String dependentScreen = aopCalculationUtility.resolveDependentScreen("configuration", vertical.getName());
			aopCalculationUtility.enableCalculateButton(plantId.toString(), year, dependentScreen);
		}


	AOPMessageVM aopMessageVM = new AOPMessageVM();
	aopMessageVM.setCode(200);
	aopMessageVM.setMessage("Target Actual DAF Throughput Saved Successfully");
	return aopMessageVM;
}

public AOPMessageVM saveTargetActualDafThroughtFilterData(Double attributeValue, Integer month, String year, UUID normParameterFKId, String remarks) {

	Optional<NormAttributeTransactions> existingRecord = transactionsRepository
			.findByNormParameterFKIdAndAOPMonthAndAuditYear(normParameterFKId, month, year);

	NormAttributeTransactions normAttributeTransactions;

	if (existingRecord.isPresent()) {
		normAttributeTransactions = existingRecord.get();
		normAttributeTransactions.setModifiedOn(new Date());
		
	} else {

		normAttributeTransactions = new NormAttributeTransactions();
		normAttributeTransactions.setCreatedOn(new Date());
		normAttributeTransactions.setNormParameterFKId(normParameterFKId);
		normAttributeTransactions.setAopMonth(month);
		normAttributeTransactions.setAuditYear(year);
	}

	normAttributeTransactions
			.setAttributeValue(attributeValue != null ? attributeValue.toString() : "0.0");
	normAttributeTransactions.setRemarks(remarks != null ? remarks : "");
	normAttributeTransactions.setUserName(Utility.getUserName());
	transactionsRepository.save(normAttributeTransactions);

	AOPMessageVM aopMessageVM = new AOPMessageVM();
	aopMessageVM.setCode(200);
	aopMessageVM.setMessage("Target Actual DAF Throught Filter Data Saved Successfully");
	return aopMessageVM;
	}

	@Override
	public Map<String, Object> getGasifierO2DafFilter(UUID plantId, String aopYear) {
		Plants plants = plantsRepository.findById(plantId)
				.orElseThrow(() -> new RuntimeException("Plant not found"));
		String verticalName = verticalRepository.findById(plants.getVerticalFKId())
				.orElseThrow(() -> new RuntimeException("Vertical not found")).getName();
		String siteName = siteRepository.findById(plants.getSiteFkId())
				.orElseThrow(() -> new RuntimeException("Site not found")).getName();

		String procedureName = verticalName + "_" + siteName + "_GetGasifierO2DAFFilters";
		String sql = "EXEC " + "[" + procedureName + "]" + " @plantId = ?, @aopYear = ?, @type = ?";

		List<Map<String, Object>> columns = new ArrayList<>();
		final String[] gridTitleHolder = { "O2/DAF Filter" };
		java.util.Set<String> numberFields = new java.util.HashSet<>();
		java.util.Set<String> idFields = new java.util.HashSet<>();
		java.util.Set<String> remarkFields = new java.util.HashSet<>();

		jdbcTemplate.query(sql, rs -> {
			String gridTitle = null;
			try { gridTitle = rs.getString("gridTitle"); } catch (Exception ignored) {}
			if (gridTitle != null && !gridTitle.isBlank()) {
				gridTitleHolder[0] = gridTitle;
			}

			String field = rs.getString("field");
			String title = rs.getString("title");
			String type = rs.getString("type");
			Boolean editable = rs.getObject("editable") != null && rs.getBoolean("editable");
			Boolean hidden = rs.getObject("hidden") != null && rs.getBoolean("hidden");
			Integer widthT = rs.getObject("widthT") != null ? rs.getInt("widthT") : null;
			Integer minWidth = rs.getObject("minWidth") != null ? rs.getInt("minWidth") : null;
			String format = rs.getString("format");
			String role = rs.getString("role");
			Integer aopMonth = rs.getObject("aopMonth") != null ? rs.getInt("aopMonth") : null;

			Map<String, Object> colMeta = new LinkedHashMap<>();
			colMeta.put("field", field);
			colMeta.put("title", title != null ? title : field);
			colMeta.put("type", type != null ? type : "text");
			colMeta.put("editable", editable);
			colMeta.put("hidden", hidden);
			if (widthT != null) colMeta.put("widthT", widthT);
			if (minWidth != null) colMeta.put("minWidth", minWidth);
			if (format != null) colMeta.put("format", format);
			if (role != null) colMeta.put("role", role);
			if (aopMonth != null) colMeta.put("aopMonth", aopMonth);

			if ("number".equalsIgnoreCase(type)) numberFields.add(field);
			if ("id".equalsIgnoreCase(role)) idFields.add(field);
			if ("remark".equalsIgnoreCase(role)) remarkFields.add(field);

			columns.add(colMeta);
		}, plantId.toString(), aopYear, "metadata");

		List<Map<String, Object>> rows = new ArrayList<>();
		jdbcTemplate.query(sql, rs -> {
			java.sql.ResultSetMetaData metaData = rs.getMetaData();
			int colCount = metaData.getColumnCount();
			Map<String, Object> rowMap = new LinkedHashMap<>();

			for (int i = 1; i <= colCount; i++) {
				String colLabel = metaData.getColumnLabel(i);
				Object val = rs.getObject(i);

				if (remarkFields.contains(colLabel) || "remarks".equalsIgnoreCase(colLabel)) {
					rowMap.put(colLabel, val != null ? val.toString() : "");
				} else if (idFields.contains(colLabel) || "GasifierOperationId".equalsIgnoreCase(colLabel)) {
					rowMap.put(colLabel, val != null ? val.toString() : null);
				} else if (numberFields.contains(colLabel)) {
					if (val != null) {
						try {
							val = Double.valueOf(val.toString());
						} catch (NumberFormatException ignored) {
							// keep original value if not numeric
						}
					}
					rowMap.put(colLabel, val);
				} else if ("isActive".equalsIgnoreCase(colLabel) || "isEditable".equalsIgnoreCase(colLabel)) {
					boolean flag = val instanceof Boolean ? (Boolean) val
							: (val instanceof Number ? ((Number) val).intValue() != 0 : Boolean.parseBoolean(String.valueOf(val)));
					rowMap.put("isActive".equalsIgnoreCase(colLabel) ? "isActive" : "isEditable", val != null ? flag : true);
				} else {
					rowMap.put(colLabel, val);
				}
			}

			rowMap.put("aopYear", aopYear);
			rowMap.put("plantId", plantId.toString());
			rows.add(rowMap);
		}, plantId.toString(), aopYear, "data");

		Map<String, Object> result = new LinkedHashMap<>();
		result.put("gridTitle", gridTitleHolder[0]);
		result.put("columns", columns);
		result.put("rows", rows);
		return result;
	}

	@Transactional
	@Override
	public AOPMessageVM saveGasifierO2DafFilter(List<GasifierO2DafFilterDTO> gasifierO2DafFilterDTOList, String year) {
		if (gasifierO2DafFilterDTOList == null || gasifierO2DafFilterDTOList.isEmpty()) {
			AOPMessageVM aopMessageVM = new AOPMessageVM();
			aopMessageVM.setCode(400);
			aopMessageVM.setMessage("No data provided to save");
			return aopMessageVM;
		}

		for (GasifierO2DafFilterDTO dto : gasifierO2DafFilterDTOList) {
			UUID normParameterFKId = dto.getGasifierOperationId();
			if (normParameterFKId == null) {
				throw new IllegalArgumentException("Missing GasifierOperationId for row: " + dto.getGOperation());
			}

			saveGasifierO2DafFilterData(dto.getO2Daf(), 4, year, normParameterFKId, dto.getRemarks());
			saveGasifierO2DafFilterData(dto.getRange(), 5, year, normParameterFKId, dto.getRemarks());
		}

		UUID plantId = gasifierO2DafFilterDTOList.get(0).getPlantId();
		if (plantId != null) {
			Plants plant = plantsRepository.findById(plantId).orElse(null);
			if (plant != null) {
				Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).orElse(null);
				if (vertical != null) {
					String dependentScreen = aopCalculationUtility.resolveDependentScreen("configuration", vertical.getName());
					aopCalculationUtility.enableCalculateButton(plantId.toString(), year, dependentScreen);
				}
			}
		}

		AOPMessageVM aopMessageVM = new AOPMessageVM();
		aopMessageVM.setCode(200);
		aopMessageVM.setMessage("Gasifier O2/DAF Filter Saved Successfully");
		return aopMessageVM;
	}

	private void saveGasifierO2DafFilterData(Double attributeValue, Integer month, String year, UUID normParameterFKId, String remarks) {
		Optional<NormAttributeTransactions> existingRecord = transactionsRepository
				.findByNormParameterFKIdAndAopMonthAndAuditYear(normParameterFKId, month, year);

		NormAttributeTransactions normAttributeTransactions;
		if (existingRecord.isPresent()) {
			normAttributeTransactions = existingRecord.get();
			normAttributeTransactions.setModifiedOn(new Date());
		} else {
			normAttributeTransactions = new NormAttributeTransactions();
			normAttributeTransactions.setCreatedOn(new Date());
			normAttributeTransactions.setNormParameterFKId(normParameterFKId);
			normAttributeTransactions.setAopMonth(month);
			normAttributeTransactions.setAuditYear(year);
		}

		normAttributeTransactions.setAttributeValue(attributeValue != null ? attributeValue.toString() : "0.0");
		normAttributeTransactions.setRemarks(remarks != null ? remarks : "");
		normAttributeTransactions.setUserName(Utility.getUserName());
		transactionsRepository.save(normAttributeTransactions);
	}

	@Override
    public AOPMessageVM getTCGTransactionData(String plantId, String aopYear) {
		try {
			AOPMessageVM aopMessageVM = new AOPMessageVM();
		    Plants plant = plantsRepository.findById(UUID.fromString(plantId)).get();
		    Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
		    Sites site = siteRepository.findById(plant.getSiteFkId()).get();

			String procedureName = vertical.getName()+"_"+site.getName() +"_"+"GetTCGTransaction";
			String refinerySPName =  "[RIL.AOP.Refinery].[dbo].[" + procedureName + "]";
		
			List<Object[]> resultList = new ArrayList<>();
		
			resultList = getTCGTransactionDataFromSP(aopYear, plantId, refinerySPName);
			List<TCGTransactionDTO> dtoList = new ArrayList<>();

			for (Object[] row : resultList) {

				TCGTransactionDTO dto = new TCGTransactionDTO();

				dto.setNormparameterFkId(row[0] != null ? row[0].toString() : null);
				dto.setName(row[1] != null ? row[1].toString() : null);
				dto.setDisplayName(row[2] != null ? row[2].toString() : null);
				dto.setUom(row[3] != null ? row[3].toString() : null);
				dto.setNormParameterType(row[4] != null ? row[4].toString() : null);
				dto.setDisplayOrder(row[5] != null ? Integer.parseInt(row[5].toString()) : null);
				dto.setIsEditable(row[6] != null ? Boolean.parseBoolean(row[6].toString()) : null);
				dto.setConfig(row[7] != null ? row[7].toString() : null);
                dto.setRemarks(row[8] != null ? row[8].toString() : null);
				dto.setType(row[9] != null ? row[9].toString() : null);
				dto.setApr(row[10] != null ? row[10].toString() : null);
				dto.setMay(row[11] != null ? row[11].toString() : null);
				dto.setJun(row[12] != null ? row[12].toString() : null);
				dto.setJul(row[13] != null ? row[13].toString() : null);
				dto.setAug(row[14] != null ? row[14].toString() : null);
				dto.setSep(row[15] != null ? row[15].toString() : null);
				dto.setOct(row[16] != null ? row[16].toString() : null);
				dto.setNov(row[17] != null ? row[17].toString() : null);
				dto.setDec(row[18] != null ? row[18].toString() : null);
				dto.setJan(row[19] != null ? row[19].toString() : null);
				dto.setFeb(row[20] != null ? row[20].toString() : null);
				dto.setMar(row[21] != null ? row[21].toString() : null);
			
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

	public List<Object[]> getTCGTransactionDataFromSP(String aopYear, String plantId, String procedureName) {
		try {
			String sql = "EXEC "  + procedureName + " @plantId = :plantId, @aopYear = :aopYear";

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
	public AOPMessageVM getTCGTransactionDropDownData(String plantId, String aopYear) {

		Plants plant = plantsRepository.findById(UUID.fromString(plantId)).get();
		Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
		Sites site = siteRepository.findById(plant.getSiteFkId()).get();

		String procedureName = vertical.getName() + "_" + site.getName() + "_GetTCGDropDown";
		String refinerySPName =  "[RIL.AOP.Refinery].[dbo].[" + procedureName + "]";
		String sql = "EXEC " + refinerySPName + " @plantId = ?, @aopYear = ?";

		List<TCGTransactionDropDownDTO> dtoList = jdbcTemplate.query(sql, (rs, rowNum) -> {
			return TCGTransactionDropDownDTO.builder()
					.name(rs.getString("name"))
					.displayName(rs.getString("displayName"))
					.build();
		}, plantId, aopYear);

		AOPMessageVM aopMessageVM = new AOPMessageVM();
		aopMessageVM.setCode(200);
		aopMessageVM.setMessage("TCG Transaction Dropdown Data Fetched Successfully");
		aopMessageVM.setData(dtoList);
		return aopMessageVM;
	}

	@Override
	public AOPMessageVM getTCGTransactionDropDownParameterWiseData(String plantId, String aopYear) {

		Plants plant = plantsRepository.findById(UUID.fromString(plantId)).get();
		Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
		Sites site = siteRepository.findById(plant.getSiteFkId()).get();

		String procedureName = vertical.getName() + "_" + site.getName() + "_GetTCGDropdownParameterWise";
		String refinerySPName = "[RIL.AOP.Refinery].[dbo].[" + procedureName + "]";
		String sql = "EXEC " + refinerySPName + " @plantId = ?, @aopYear = ?";

		List<TCGTransactionDropDownDTO> dtoList = jdbcTemplate.query(sql, (rs, rowNum) -> {
			return TCGTransactionDropDownDTO.builder()
					.parameter(rs.getString("Parameter"))
					.name(rs.getString("Name"))
					.displayName(rs.getString("DisplayName"))
					.build();
		}, plantId, aopYear);

		AOPMessageVM aopMessageVM = new AOPMessageVM();
		aopMessageVM.setCode(200);
		aopMessageVM.setMessage("TCG Transaction Parameter-Wise Dropdown Data Fetched Successfully");
		aopMessageVM.setData(dtoList);
		return aopMessageVM;
	}

	@Override
	public  AOPMessageVM saveTCGTransactionData(List<TCGTransactionDTO> tcgTransactionDTOList, String plantId, String aopYear) { 

		if (plantId == null || plantId.isEmpty() || aopYear == null || aopYear.isEmpty()) {
			throw new IllegalArgumentException("Plant ID and AOP Year are required");
		}

		Plants plant = plantsRepository.findById(UUID.fromString(plantId)).get();
		Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();

		for (TCGTransactionDTO tcgTransactionDTO : tcgTransactionDTOList) {
			
			if(tcgTransactionDTO.getNormparameterFkId() == null || tcgTransactionDTO.getNormparameterFkId().isEmpty()) { 
				throw new IllegalArgumentException("Norm Parameter FK ID is required");
			}

			for (int month = 1; month <= 12; month++) { 
				saveTCGTransactionDataInDB(tcgTransactionDTO, month, aopYear);
			}
		}


		String dependentScreen = aopCalculationUtility.resolveDependentScreen("configuration", vertical.getName());
		aopCalculationUtility.enableCalculateButton(plantId.toString(), aopYear, dependentScreen);

		AOPMessageVM aopMessageVM = new AOPMessageVM();
		aopMessageVM.setCode(200);
		aopMessageVM.setMessage("TCG Transaction Data Saved Successfully");
		return aopMessageVM;

}

   @Transactional 
	public void saveTCGTransactionDataInDB(TCGTransactionDTO tcgTransactionDTO, int month, String aopYear) {

		UUID normParameterFKId = UUID.fromString(tcgTransactionDTO.getNormparameterFkId());
		String attributeValue = getTCGAttributeValue(tcgTransactionDTO, month);
		String remarks = tcgTransactionDTO.getRemarks();
		if(attributeValue == null) { 
			return;
		}
		Optional<NormAttributeTransactions> existingRecord = transactionsRepository
				.findByNormParameterFKIdAndAOPMonthAndAuditYear(normParameterFKId, month, aopYear);
	
		NormAttributeTransactions normAttributeTransactions;
	
		if (existingRecord.isPresent()) {
			normAttributeTransactions = existingRecord.get();
			normAttributeTransactions.setModifiedOn(new Date());
			
		} else {
	
			normAttributeTransactions = new NormAttributeTransactions();
			normAttributeTransactions.setCreatedOn(new Date());
			normAttributeTransactions.setNormParameterFKId(normParameterFKId);
			normAttributeTransactions.setAopMonth(month);
			normAttributeTransactions.setAuditYear(aopYear);
		}
	
		normAttributeTransactions
				.setAttributeValue(attributeValue);
		normAttributeTransactions.setRemarks(remarks);
		normAttributeTransactions.setUserName(Utility.getUserName());
		transactionsRepository.save(normAttributeTransactions);
	
		}

	private String getTCGAttributeValue(TCGTransactionDTO tcgTransactionDTO, int month) {
		switch (month) {
			case 1:
				return tcgTransactionDTO.getJan();
			case 2:
				return tcgTransactionDTO.getFeb();
			case 3:
				return tcgTransactionDTO.getMar();
			case 4:
				return tcgTransactionDTO.getApr();
			case 5:
				return tcgTransactionDTO.getMay();
			case 6:
				return tcgTransactionDTO.getJun();
			case 7:
				return tcgTransactionDTO.getJul();
			case 8:
				return tcgTransactionDTO.getAug();
			case 9:
				return tcgTransactionDTO.getSep();
			case 10:
				return tcgTransactionDTO.getOct();
			case 11:
				return tcgTransactionDTO.getNov();
			case 12:
				return tcgTransactionDTO.getDec();

			default:
				throw new RuntimeException("Invalid month: " + month);
		}
	
	}

	@Override
public List<OtherMonthlyInputs> getOtherMonthlyInputs(UUID plantId, String aopYear) {

    Plants plant = plantsRepository.findById(plantId)
            .orElseThrow(() -> new IllegalArgumentException("Invalid plant ID"));
    Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();

    String procedureName = vertical.getName() + "_GetOther_MonthlyInput";



    String sql = "EXEC " + "[" + procedureName + "]" +  " @plantId = ?, @aopYear = ?";
    return jdbcTemplate.query(sql, (rs, rowNum) ->
        OtherMonthlyInputs.builder()
            .id(rs.getString("Id") != null ? UUID.fromString(rs.getString("Id")) : null)
            .normParameterId(rs.getString("NormParameter_Id") != null ? UUID.fromString(rs.getString("NormParameter_Id")) : null)
            .name(rs.getString("Name"))
            .displayName(rs.getString("DisplayName"))
            .uom(rs.getString("UOM"))
            .normParameterType(rs.getString("NormParameterType"))
            .displayOrder(rs.getString("DisplayOrder"))
            .isEditable(rs.getObject("IsEditable") != null ? rs.getBoolean("IsEditable") : null)
            .config(rs.getString("Config"))
            .remarks(rs.getString("Remarks"))
            .type(rs.getString("Type"))
            .apr(rs.getString("Apr"))
            .may(rs.getString("May"))
            .jun(rs.getString("Jun"))
            .jul(rs.getString("Jul"))
            .aug(rs.getString("Aug"))
            .sep(rs.getString("Sep"))
            .oct(rs.getString("Oct"))
            .nov(rs.getString("Nov"))
            .dec(rs.getString("Dec"))
            .jan(rs.getString("Jan"))
            .feb(rs.getString("Feb"))
            .mar(rs.getString("Mar"))
            .build(),
        plantId.toString(), aopYear
    );
}

@Transactional
@Override
public void updateOtherMonthlyInputs(List<OtherMonthlyInputs> dtos, UUID plantId, String aopYear) {
    if (dtos == null || dtos.isEmpty()) {
        return;
    }

    String sql = """
        MERGE INTO NormAttributeTransactions AS target
        USING (SELECT ? AS NormParameter_FK_Id, ? AS AuditYear, ? AS AOPMonth) AS source
        ON target.NormParameter_FK_Id = source.NormParameter_FK_Id
           AND target.AuditYear = source.AuditYear
           AND target.AOPMonth = source.AOPMonth
        WHEN MATCHED THEN
            UPDATE SET AttributeValue = ?, Remarks = ?, ModifiedOn = GETDATE()
        WHEN NOT MATCHED THEN
            INSERT (Id, NormParameter_FK_Id, AuditYear, AOPMonth, AttributeValue, Remarks, CreatedOn, ModifiedOn)
            VALUES (NEWID(), ?, ?, ?, ?, ?, GETDATE(), GETDATE());
    """;

    List<Object[]> batchArgs = new ArrayList<>();

    for (OtherMonthlyInputs dto : dtos) {
        UUID normParamId = dto.getNormParameterId() != null ? dto.getNormParameterId() : dto.getId();
        if (normParamId == null) {
            continue;
        }

        String remarks = dto.getRemarks();

        int[] months = new int[] { 4, 5, 6, 7, 8, 9, 10, 11, 12, 1, 2, 3 };
        String[] values = new String[] {
            dto.getApr(), dto.getMay(), dto.getJun(), dto.getJul(),
            dto.getAug(), dto.getSep(), dto.getOct(), dto.getNov(),
            dto.getDec(), dto.getJan(), dto.getFeb(), dto.getMar()
        };

        for (int i = 0; i < 12; i++) {
            int month = months[i];
            String value = values[i];

            // Skip months with null or empty values to avoid SQL NOT NULL constraint error
            if (value == null || value.trim().isEmpty()) {
                continue;
            }

            batchArgs.add(new Object[] {
                normParamId.toString(), aopYear, month,
                value, remarks,
                normParamId.toString(), aopYear, month, value, remarks
            });
        }
    }

    if (!batchArgs.isEmpty()) {
        jdbcTemplate.batchUpdate(sql, batchArgs);

        Plants plant = plantsRepository.findById(plantId).get();
        Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
        String dependentScreen = aopCalculationUtility.resolveDependentScreen("configuration", vertical.getName());
        aopCalculationUtility.enableCalculateButton(plantId.toString(), aopYear, dependentScreen);
    }
}

@Override
public byte[] exportOtherMonthlyInputs(UUID plantId, String aopYear, boolean isAfterSave, List<OtherMonthlyInputs> dtoList) {
    try {
        if (!isAfterSave) {
            dtoList = getOtherMonthlyInputs(plantId, aopYear);
        }

        Workbook workbook = new XSSFWorkbook();
        Sheet sheet = workbook.createSheet("PIMS Monthly Throughput");

        // Header style
        CellStyle headerStyle = workbook.createCellStyle();
        Font headerFont = workbook.createFont();
        headerFont.setBold(true);
        headerStyle.setFont(headerFont);
        headerStyle.setFillForegroundColor(IndexedColors.GREY_40_PERCENT.getIndex());
        headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        headerStyle.setBorderTop(BorderStyle.THIN);
        headerStyle.setBorderBottom(BorderStyle.THIN);
        headerStyle.setBorderLeft(BorderStyle.THIN);
        headerStyle.setBorderRight(BorderStyle.THIN);
        headerStyle.setAlignment(HorizontalAlignment.CENTER);

        // Locked style (greyed out, non-editable)
        CellStyle lockedStyle = workbook.createCellStyle();
        lockedStyle.setLocked(true);
        lockedStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        lockedStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        lockedStyle.setBorderTop(BorderStyle.THIN);
        lockedStyle.setBorderBottom(BorderStyle.THIN);
        lockedStyle.setBorderLeft(BorderStyle.THIN);
        lockedStyle.setBorderRight(BorderStyle.THIN);

        // Unlocked style (editable)
        CellStyle unlockedStyle = workbook.createCellStyle();
        unlockedStyle.setLocked(false);
        unlockedStyle.setBorderTop(BorderStyle.THIN);
        unlockedStyle.setBorderBottom(BorderStyle.THIN);
        unlockedStyle.setBorderLeft(BorderStyle.THIN);
        unlockedStyle.setBorderRight(BorderStyle.THIN);

        int currentRow = 0;

        List<String> headerNames = new ArrayList<>(Arrays.asList(
            "Type", "Particulars", "UOM",
            "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec", "Jan", "Feb", "Mar",
            "Remarks", "NormParameter_Id", "AOPYear", "PlantId"
        ));

        if (isAfterSave) {
            headerNames.add("Status");
            headerNames.add("Error Description");
        }

        Row headerRow = sheet.createRow(currentRow++);
        for (int col = 0; col < headerNames.size(); col++) {
            Cell cell = headerRow.createCell(col);
            cell.setCellValue(headerNames.get(col));
            cell.setCellStyle(headerStyle);
        }

        for (OtherMonthlyInputs dto : dtoList) {
            Row row = sheet.createRow(currentRow++);

            // Col 0: Type (Locked, greyed out)
            Cell c0 = row.createCell(0);
            c0.setCellValue(dto.getNormParameterType() != null ? dto.getNormParameterType() : "");
            c0.setCellStyle(lockedStyle);

            // Col 1: Particulars (Locked, greyed out)
            Cell c1 = row.createCell(1);
            c1.setCellValue(dto.getDisplayName() != null ? dto.getDisplayName() : (dto.getName() != null ? dto.getName() : ""));
            c1.setCellStyle(lockedStyle);

            // Col 2: UOM (Locked, greyed out)
            Cell c2 = row.createCell(2);
            c2.setCellValue(dto.getUom() != null ? dto.getUom() : "");
            c2.setCellStyle(lockedStyle);

            // Cols 3 to 14: 12 months (Unlocked, editable)
            String[] months = new String[] {
                dto.getApr(), dto.getMay(), dto.getJun(), dto.getJul(), dto.getAug(), dto.getSep(),
                dto.getOct(), dto.getNov(), dto.getDec(), dto.getJan(), dto.getFeb(), dto.getMar()
            };

            for (int m = 0; m < 12; m++) {
                Cell c = row.createCell(3 + m);
                String val = months[m];
                if (val != null && !val.trim().isEmpty()) {
                    try {
                        double d = Double.parseDouble(val.trim());
                        c.setCellValue(d);
                    } catch (Exception ex) {
                        c.setCellValue(val);
                    }
                } else {
                    c.setCellValue("");
                }
                c.setCellStyle(unlockedStyle);
            }

            // Col 15: Remarks (Unlocked, editable)
            Cell c15 = row.createCell(15);
            c15.setCellValue(dto.getRemarks() != null ? dto.getRemarks() : "");
            c15.setCellStyle(unlockedStyle);

            // Hidden Col 16: NormParameter_Id
            Cell c16 = row.createCell(16);
            UUID npId = dto.getNormParameterId() != null ? dto.getNormParameterId() : dto.getId();
            c16.setCellValue(npId != null ? npId.toString() : "");

            // Hidden Col 17: AOPYear
            Cell c17 = row.createCell(17);
            c17.setCellValue(aopYear != null ? aopYear : "");

            // Hidden Col 18: PlantId
            Cell c18 = row.createCell(18);
            c18.setCellValue(plantId != null ? plantId.toString() : "");

            if (isAfterSave) {
                // Col 19: Status
                Cell c19 = row.createCell(19);
                c19.setCellValue(dto.getSaveStatus() != null ? dto.getSaveStatus() : "");

                // Col 20: Error Description
                Cell c20 = row.createCell(20);
                c20.setCellValue(dto.getErrDescription() != null ? dto.getErrDescription() : "");
            }
        }

        // Hide columns 16, 17, 18
        sheet.setColumnHidden(16, true);
        sheet.setColumnHidden(17, true);
        sheet.setColumnHidden(18, true);

        // Protect sheet so locked cells cannot be edited in Excel
        sheet.protectSheet("");

        // Auto-size columns
        for (int i = 0; i < headerNames.size(); i++) {
            if (i < 16 || i > 18) {
                sheet.autoSizeColumn(i);
            }
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        workbook.write(out);
        workbook.close();
        return out.toByteArray();
    } catch (Exception e) {
        throw new RuntimeException("Failed to export Other monthly inputs data", e);
    }
}

@Transactional
@Override
public AOPMessageVM importOtherMonthlyInputs(UUID plantId, String aopYear, MultipartFile file) {
    if (file.isEmpty() || (file.getOriginalFilename() != null && !file.getOriginalFilename().endsWith(".xlsx"))) {
        throw new IllegalArgumentException("Invalid or empty Excel file.");
    }

    try (Workbook workbook = new XSSFWorkbook(file.getInputStream())) {
        Sheet sheet = workbook.getSheetAt(0);
        if (sheet == null || sheet.getPhysicalNumberOfRows() == 0) {
            throw new RuntimeException("Excel sheet is empty");
        }

        // Fetch existing data to compare values and remarks
        List<OtherMonthlyInputs> existingList = getOtherMonthlyInputs(plantId, aopYear);
        Map<String, OtherMonthlyInputs> existingMap = new HashMap<>();
        for (OtherMonthlyInputs item : existingList) {
            UUID id = item.getNormParameterId() != null ? item.getNormParameterId() : item.getId();
            if (id != null) {
                existingMap.put(id.toString().toLowerCase(), item);
            }
            if (item.getDisplayName() != null) {
                existingMap.put(item.getDisplayName().trim().toLowerCase(), item);
            }
        }

        List<OtherMonthlyInputs> importedList = new ArrayList<>();
        List<OtherMonthlyInputs> failedList = new ArrayList<>();
        List<OtherMonthlyInputs> toSaveList = new ArrayList<>();

        for (int i = 1; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row == null) continue;

            String type = getCellString(row.getCell(0));
            String particulars = getCellString(row.getCell(1));
            String uom = getCellString(row.getCell(2));

            String apr = getCellString(row.getCell(3));
            String may = getCellString(row.getCell(4));
            String jun = getCellString(row.getCell(5));
            String jul = getCellString(row.getCell(6));
            String aug = getCellString(row.getCell(7));
            String sep = getCellString(row.getCell(8));
            String oct = getCellString(row.getCell(9));
            String nov = getCellString(row.getCell(10));
            String dec = getCellString(row.getCell(11));
            String jan = getCellString(row.getCell(12));
            String feb = getCellString(row.getCell(13));
            String mar = getCellString(row.getCell(14));
            String remarks = getCellString(row.getCell(15));

            String normParamId = getCellString(row.getCell(16));

            if (particulars.isEmpty() && normParamId.isEmpty() && remarks.isEmpty() && apr.isEmpty()) {
                continue;
            }

            OtherMonthlyInputs dto = OtherMonthlyInputs.builder()
                .normParameterType(type)
                .displayName(particulars)
                .name(particulars)
                .uom(uom)
                .apr(apr).may(may).jun(jun).jul(jul)
                .aug(aug).sep(sep).oct(oct).nov(nov)
                .dec(dec).jan(jan).feb(feb).mar(mar)
                .remarks(remarks)
                .build();

            if (!normParamId.isEmpty()) {
                try {
                    dto.setNormParameterId(UUID.fromString(normParamId));
                    dto.setId(UUID.fromString(normParamId));
                } catch (Exception ignored) {}
            }

            // Find existing record
            OtherMonthlyInputs existing = null;
            if (dto.getNormParameterId() != null) {
                existing = existingMap.get(dto.getNormParameterId().toString().toLowerCase());
            }
            if (existing == null && !particulars.isEmpty()) {
                existing = existingMap.get(particulars.trim().toLowerCase());
                if (existing != null && dto.getNormParameterId() == null) {
                    dto.setNormParameterId(existing.getNormParameterId() != null ? existing.getNormParameterId() : existing.getId());
                    dto.setId(dto.getNormParameterId());
                }
            }

            // Validation rules:
            // 1. Check if values changed
            boolean valuesChanged = false;
            if (existing != null) {
                valuesChanged = isValueChanged(existing.getApr(), apr)
                    || isValueChanged(existing.getMay(), may)
                    || isValueChanged(existing.getJun(), jun)
                    || isValueChanged(existing.getJul(), jul)
                    || isValueChanged(existing.getAug(), aug)
                    || isValueChanged(existing.getSep(), sep)
                    || isValueChanged(existing.getOct(), oct)
                    || isValueChanged(existing.getNov(), nov)
                    || isValueChanged(existing.getDec(), dec)
                    || isValueChanged(existing.getJan(), jan)
                    || isValueChanged(existing.getFeb(), feb)
                    || isValueChanged(existing.getMar(), mar);
            } else {
                valuesChanged = true;
            }

            String errorMsg = null;
            if (valuesChanged) {
                if (remarks == null || remarks.trim().isEmpty()) {
                    errorMsg = "Remarks are mandatory when values are updated.";
                } else if (existing != null && existing.getRemarks() != null && remarks.trim().equalsIgnoreCase(existing.getRemarks().trim())) {
                    errorMsg = "Remarks must be different from previous remarks when values change.";
                }
            }

            if (errorMsg != null) {
                dto.setSaveStatus("Failed");
                dto.setErrDescription(errorMsg);
                failedList.add(dto);
            } else {
                dto.setSaveStatus("Success");
                toSaveList.add(dto);
            }
            importedList.add(dto);
        }

        AOPMessageVM aopMessageVM = new AOPMessageVM();
        if (!failedList.isEmpty()) {
            if (!toSaveList.isEmpty()) {
                updateOtherMonthlyInputs(toSaveList, plantId, aopYear);
            }
            byte[] errorFile = exportOtherMonthlyInputs(plantId, aopYear, true, importedList);
            String base64 = Base64.getEncoder().encodeToString(errorFile);
            aopMessageVM.setCode(400);
            aopMessageVM.setData(base64);
            aopMessageVM.setMessage("Import failed with " + failedList.size() + " validation errors. Please check the downloaded error file.");
        } else {
            updateOtherMonthlyInputs(toSaveList, plantId, aopYear);
            aopMessageVM.setCode(200);
            aopMessageVM.setMessage("Excel file imported successfully!");
        }

        return aopMessageVM;
    } catch (IllegalArgumentException e) {
        throw e;
    } catch (Exception ex) {
        throw new RuntimeException("Failed to import Other monthly inputs data: " + ex.getMessage(), ex);
    }
}

private String getCellString(Cell cell) {
    if (cell == null) return "";
    switch (cell.getCellType()) {
        case STRING:
            return cell.getStringCellValue().trim();
        case NUMERIC:
            double d = cell.getNumericCellValue();
            if (d == (long) d) {
                return String.format("%d", (long) d);
            } else {
                return String.valueOf(d);
            }
        case BOOLEAN:
            return String.valueOf(cell.getBooleanCellValue());
        case FORMULA:
            try {
                return String.valueOf(cell.getNumericCellValue());
            } catch (Exception e) {
                return cell.getStringCellValue().trim();
            }
        default:
            return "";
    }
}

private boolean isValueChanged(String oldVal, String newVal) {
    if ((oldVal == null || oldVal.trim().isEmpty()) && (newVal == null || newVal.trim().isEmpty())) {
        return false;
    }
    if (oldVal == null || newVal == null) {
        return true;
    }
    try {
        double d1 = Double.parseDouble(oldVal.trim());
        double d2 = Double.parseDouble(newVal.trim());
        return Math.abs(d1 - d2) > 0.000001;
    } catch (Exception e) {
        return !oldVal.trim().equalsIgnoreCase(newVal.trim());
    }
}

}



