package com.wks.caseengine.cpp.serviceimpl;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.wks.caseengine.cpp.service.ConsumptionService;
import com.wks.caseengine.cpp.service.CPPCarryForwardService;
import com.wks.caseengine.cpp.dto.CalculatedProcessDemandDTO;
import com.wks.caseengine.dto.PlantConsumpProjection;
import com.wks.caseengine.cpp.dto.PlantRequirementDTO;
import com.wks.caseengine.cpp.dto.ProcessDemandUpdateRequest;
import com.wks.caseengine.cpp.dto.ProcessDemandUpdateResponse;
import com.wks.caseengine.entity.CalculatedProcessDemand;
import com.wks.caseengine.entity.ProcessDemandMaster;
import com.wks.caseengine.entity.Sites;
import com.wks.caseengine.entity.Verticals;
import com.wks.caseengine.exception.RestInvalidArgumentException;
import com.wks.caseengine.message.vm.AOPMessageVM;
import com.wks.caseengine.repository.CalculatedProcessDemandRepository;
import com.wks.caseengine.repository.PlantsRepository;
import com.wks.caseengine.repository.ProcessDemandMasterRepository;
import com.wks.caseengine.repository.SiteRepository;
import com.wks.caseengine.repository.VerticalsRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;

@Service
public class ConsumptionServiceImpl implements ConsumptionService {

	private static final Logger logger = LoggerFactory.getLogger(ConsumptionServiceImpl.class);

	@PersistenceContext(unitName = "db1")
	private EntityManager entityManager;

	@Autowired
	private PlantsRepository plantsRepository;

	@Autowired
	private CalculatedProcessDemandRepository calculatedProcessDemandRepository;

	@Autowired
	private ProcessDemandMasterRepository processDemandMasterRepository;

	@Autowired
	private CPPCarryForwardService cppCarryForwardService;

	@Autowired
	private SiteRepository siteRepository;

	@Autowired
	private VerticalsRepository verticalsRepository;

	@Autowired
	@Qualifier("db1JdbcTemplate")
	private JdbcTemplate db1JdbcTemplate;

	@Override
	public List<PlantRequirementDTO> getCppConsumptions(UUID plantId, String year) {
		
		List<PlantRequirementDTO> cppConsumptionData = new ArrayList<>();
		plantsRepository.findById(plantId)
				.orElseThrow(() -> new IllegalArgumentException("Invalid plant ID"));

		List<PlantConsumpProjection> results = plantsRepository.findPlantConsumptionByMaterial(plantId, year);
System.out.println("total results: " + results.size());
		

		for (PlantConsumpProjection result : results) {
			PlantRequirementDTO materialYearlyConsumptionData = new PlantRequirementDTO();
			materialYearlyConsumptionData.setPlantName(result.getPlantName());
			materialYearlyConsumptionData.setPlantCode(result.getPlantCode());
			materialYearlyConsumptionData.setCppUtilities(result.getCppUtilities());
			materialYearlyConsumptionData.setCppUtiltiyIds(result.getCppUtiltiyIds());
			materialYearlyConsumptionData.setUom(result.getUom());
			materialYearlyConsumptionData.setApril(result.getApril());
			materialYearlyConsumptionData.setMay(result.getMay());
			materialYearlyConsumptionData.setJune(result.getJune());
			materialYearlyConsumptionData.setJuly(result.getJuly());
			materialYearlyConsumptionData.setAug(result.getAug());
			materialYearlyConsumptionData.setSep(result.getSep());
			materialYearlyConsumptionData.setOct(result.getOct());
			materialYearlyConsumptionData.setNov(result.getNov());
			materialYearlyConsumptionData.setDec(result.getDec());
			materialYearlyConsumptionData.setJan(result.getJan());
			materialYearlyConsumptionData.setFeb(result.getFeb());
			materialYearlyConsumptionData.setMarch(result.getMarch());
			materialYearlyConsumptionData.setGrandTotal(result.getGrandTotal());
			materialYearlyConsumptionData.setRemarks(result.getRemarks());
			cppConsumptionData.add(materialYearlyConsumptionData);
		}
		return cppConsumptionData;
		// try {
		// 	List<Object[]> results = getAllCPPPlantConsumptionData(procedureName, plantId,year);

		// 	for (Object[] row : results) {
		// 		PlantRequirementDTO materialYearlyConsumptionData = new PlantRequirementDTO();
		// 		materialYearlyConsumptionData.setPlantName(row[0] != null ? row[0].toString() : null);
		// 		materialYearlyConsumptionData.setPlantCode(row[1] != null ? row[1].toString() : null);
		// 		materialYearlyConsumptionData.setCppUtilities(row[2] != null ? row[2].toString() : null);
		// 		materialYearlyConsumptionData.setCppUtiltiyIds(row[3] != null ? row[3].toString() : null);
		// 		// materialYearlyConsumptionData.setCppPlant(row[4] != null ? row[4].toString() : null);
		// 		// materialYearlyConsumptionData.setCppPlantId(row[5] != null ? row[5].toString() : null);
		// 		materialYearlyConsumptionData.setUom(row[4] != null ? row[4].toString() : null);
		// 		materialYearlyConsumptionData.setApril(row[5] != null ? Double.parseDouble(row[5].toString()) : 0.0);
		// 		materialYearlyConsumptionData.setMay(row[6] != null ? Double.parseDouble(row[6].toString()) : 0.0);
		// 		materialYearlyConsumptionData.setJune(row[7] != null ? Double.parseDouble(row[7].toString()) : 0.0);
		// 		materialYearlyConsumptionData.setJuly(row[8] != null ? Double.parseDouble(row[8].toString()) : 0.0);
		// 		materialYearlyConsumptionData.setAug(row[9] != null ? Double.parseDouble(row[9].toString()) : 0.0);
		// 		materialYearlyConsumptionData.setSep(row[10] != null ? Double.parseDouble(row[10].toString()) : 0.0);
		// 		materialYearlyConsumptionData.setOct(row[11] != null ? Double.parseDouble(row[11].toString()) : 0.0);
		// 		materialYearlyConsumptionData.setNov(row[12] != null ? Double.parseDouble(row[12].toString()) : 0.0);
		// 		materialYearlyConsumptionData.setDec(row[13] != null ? Double.parseDouble(row[13].toString()) : 0.0);
		// 		materialYearlyConsumptionData.setJan(row[14] != null ? Double.parseDouble(row[14].toString()) : 0.0);
		// 		materialYearlyConsumptionData.setFeb(row[15] != null ? Double.parseDouble(row[15].toString()) : 0.0);
		// 		materialYearlyConsumptionData.setMarch(row[16] != null ? Double.parseDouble(row[16].toString()) : 0.0);
		// 		materialYearlyConsumptionData.setGrandTotal(row[17] != null ? Double.parseDouble(row[17].toString()) : 0.0);
		// 		cppConsumptionData.add(materialYearlyConsumptionData);

		// 	}
		// 	return cppConsumptionData;

		// } catch (IllegalArgumentException e) {
		// 	throw new RestInvalidArgumentException("Invalid UUID format for Plant ID", e);
		// } catch (Exception ex) {
		// 	throw new RuntimeException("Failed to fetch data", ex);
		// }

	}

	public List<Object[]> getAllCPPPlantConsumptionData(String procedureName, UUID plantId,String financialYear) {
		try {

		String sql = "EXEC " + procedureName +
				" @CPPPlantId = :CPPPlantId, @AOPYear = :AOPYear";
		Query query = entityManager.createNativeQuery(sql);

		query.setParameter("CPPPlantId", plantId);
		query.setParameter("AOPYear", financialYear);
		@SuppressWarnings("unchecked")
		List<Object[]> resultList = query.getResultList();
		return resultList;
	} catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format ", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}

	@Override
	public List<CalculatedProcessDemandDTO> getProcessDemand(String financialYear) {
		logger.info("Fetching process demand for financial year: {}", financialYear);

		List<Object[]> results = calculatedProcessDemandRepository.getProcessDemandByYear(financialYear);
		logger.info("Found {} records for financial year: {}", results.size(), financialYear);

		// No data for the requested year — try carry-forward from the
		// previous financial year once, then retry the fetch once.
		if (results.isEmpty()) {
			logger.info("No process demand found for {}; attempting carry-forward", financialYear);
			carryForwardProcessDemand(null, financialYear);
			results = calculatedProcessDemandRepository.getProcessDemandByYear(financialYear);
		}

		return toProcessDemandDTOList(results);
	}
	@Override
	public List<CalculatedProcessDemandDTO> getProcessDemandByPlant(UUID plantId, String financialYear) {
		logger.info("Fetching process demand for financial year: {} and plant: {}", financialYear, plantId);

		List<Object[]> results = calculatedProcessDemandRepository.getProcessDemandByYearAndPlant(financialYear, plantId);
		logger.info("Found {} records for financial year: {} and plant: {}", results.size(), financialYear, plantId);

		// No data for the requested year — try carry-forward from the
		// previous financial year once, then retry the fetch once.
		if (results.isEmpty()) {
			logger.info("No process demand found for {} and plant {}; attempting carry-forward",
					financialYear, plantId);
			carryForwardProcessDemand(plantId, financialYear);
			results = calculatedProcessDemandRepository.getProcessDemandByYearAndPlant(financialYear, plantId);
		}

		return toProcessDemandDTOList(results);
	}

	/**
	 * Runs the site/vertical-wise carry-forward SP for the plant's site —
	 * one call covers all CPP plants under that site/vertical. On success,
	 * runs the site-wise recalculation SP once so carried-forward values
	 * are computed before the caller refetches. Skipped for the all-plants
	 * variant (plantId == null).
	 */
	private void carryForwardProcessDemand(UUID plantId, String financialYear) {
		if (plantId == null) {
			return;
		}
		plantsRepository.findById(plantId).ifPresent(plant -> {
			if (plant.getSiteFkId() == null || plant.getVerticalFKId() == null) {
				return;
			}
			boolean carriedForward = cppCarryForwardService.ensureProcessDemandYearData(
					plant.getSiteFkId(), plant.getVerticalFKId(), financialYear);
			if (!carriedForward) {
				return;
			}
			// Recalculate once for the site/vertical so the refetch returns
			// computed values. Never break the GET if the SP is missing.
			try {
				refreshCalculatedPlantRequirement(
						plant.getSiteFkId(), plant.getVerticalFKId(), financialYear);
			} catch (Exception e) {
				logger.warn("Plant requirement refresh after carry-forward failed for site={}, vertical={}, year={}: {}",
						plant.getSiteFkId(), plant.getVerticalFKId(), financialYear, e.getMessage());
			}
		});
	}

	private List<CalculatedProcessDemandDTO> toProcessDemandDTOList(List<Object[]> results) {
		List<CalculatedProcessDemandDTO> dtoList = new ArrayList<>();
		for (Object[] row : results) {
			dtoList.add(mapRowToDTO(row));
		}
		return dtoList;
	}

	@Override
	public AOPMessageVM refreshCalculatedPlantRequirement(UUID siteId, UUID verticalId, String aopYear) {
		logger.info("Refreshing calculated plant requirement for site: {}, vertical: {}, year: {}",
				siteId, verticalId, aopYear);

		Sites site = siteRepository.findById(siteId)
				.orElseThrow(() -> new IllegalArgumentException("Invalid site ID: " + siteId));
		Verticals vertical = verticalsRepository.findById(verticalId)
				.orElseThrow(() -> new IllegalArgumentException("Invalid vertical ID: " + verticalId));

		// Site-wise SP naming convention: {Vertical.Name}_{Site.Name}_GetCalculatedPlantRequirement
		// e.g. CPP_NMD_GetCalculatedPlantRequirement
		String procedureName = "[" + vertical.getName() + "_" + site.getName()
				+ "_GetCalculatedPlantRequirement]";

		List<Map<String, Object>> summary = db1JdbcTemplate.queryForList(
				"EXEC " + procedureName + " @VerticalId = ?, @SiteId = ?, @AOPYear = ?",
				verticalId, siteId, aopYear);

		logger.info("Calculated plant requirement refresh completed for {}: {}", procedureName, summary);

		return AOPMessageVM.builder()
				.code(200)
				.message("Plant requirement refreshed successfully for " + site.getName() + " / " + aopYear)
				.data(summary)
				.build();
	}

	/**
	 * Maps SP result row to DTO.
	 * SP columns: id, financial_year, process_plant, process_plant_id, cpp_utility, cpp_utility_id,
	 *             cpp_plant, cpp_plant_id, uom, processPlantUtility, processPlantUom, processPlantUtilityId,
	 *             processPlantCostCenter, processPlantCostCenterCode, CPPPlantCostCenter,
	 *             CPPPlantCostCenterCode, apr, may, jun, jul, aug, sep, oct, nov, dec, jan, feb, mar,
	 *             is_calculated, remarks, parentPlantId, parentPlantName
	 */
	private CalculatedProcessDemandDTO mapRowToDTO(Object[] row) {
		return CalculatedProcessDemandDTO.builder()
				.id(row[0] != null ? UUID.fromString(row[0].toString()) : null)
				.financialYear(row[1] != null ? row[1].toString() : null)
				.processPlant(row[2] != null ? row[2].toString() : null)
				.processPlantId(row[3] != null ? row[3].toString() : null)
				.cppUtility(row[4] != null ? row[4].toString() : null)
				.cppUtilityId(row[5] != null ? row[5].toString() : null)
				.cppPlant(row[6] != null ? row[6].toString() : null)
				.cppPlantId(row[7] != null ? row[7].toString() : null)
				.uom(row[8] != null ? row[8].toString() : null)
				.processPlantUtility(row[9] != null ? row[9].toString() : null)
				.processPlantUom(row[10] != null ? row[10].toString() : null)
				.processPlantUtilityId(row[11] != null ? row[11].toString() : null)
				.processPlantCostCenter(row[12] != null ? row[12].toString() : null)
				.processPlantCostCenterCode(row[13] != null ? row[13].toString() : null)
				.cppPlantCostCenter(row[14] != null ? row[14].toString() : null)
				.cppPlantCostCenterCode(row[15] != null ? row[15].toString() : null)
				.apr(row[16] != null ? Double.parseDouble(row[16].toString()) : 0.0)
				.may(row[17] != null ? Double.parseDouble(row[17].toString()) : 0.0)
				.jun(row[18] != null ? Double.parseDouble(row[18].toString()) : 0.0)
				.jul(row[19] != null ? Double.parseDouble(row[19].toString()) : 0.0)
				.aug(row[20] != null ? Double.parseDouble(row[20].toString()) : 0.0)
				.sep(row[21] != null ? Double.parseDouble(row[21].toString()) : 0.0)
				.oct(row[22] != null ? Double.parseDouble(row[22].toString()) : 0.0)
				.nov(row[23] != null ? Double.parseDouble(row[23].toString()) : 0.0)
				.dec(row[24] != null ? Double.parseDouble(row[24].toString()) : 0.0)
				.jan(row[25] != null ? Double.parseDouble(row[25].toString()) : 0.0)
				.feb(row[26] != null ? Double.parseDouble(row[26].toString()) : 0.0)
				.mar(row[27] != null ? Double.parseDouble(row[27].toString()) : 0.0)
				.isCalculated(row[28] != null && Integer.parseInt(row[28].toString()) == 1)
				.remarks(row[29] != null ? row[29].toString() : null)
				.parentPlantId(row[30] != null ? row[30].toString() : null)
				.parentPlantName(row[31] != null ? row[31].toString() : null)
				.build();
	}

	@Override
	@Transactional
	public ProcessDemandUpdateResponse updateProcessDemand(String financialYear, List<ProcessDemandUpdateRequest> requests) {
		// Delegates to the id/key-narrowed upsert — a (processPlantId,
		// cppUtilityId) key can have multiple rows, one per sender CPP plant,
		// so lookups must disambiguate via the row UUID or cppPlant fields.
		return updateProcessDemandV2(financialYear, requests);
	}

	@Override
	@Transactional
	public ProcessDemandUpdateResponse updateProcessDemandV2(String financialYear, List<ProcessDemandUpdateRequest> requests) {
		logger.info("Updating process demand (v2) for financial year: {}, items: {}", financialYear, requests.size());

		int successCount = 0;
		List<String> errors = new ArrayList<>();

		for (ProcessDemandUpdateRequest request : requests) {
			try {
				// Validate required fields
				if (request.getProcessPlantId() == null || request.getProcessPlantId().isBlank()) {
					errors.add("Missing processPlantId for request");
					continue;
				}
				if (request.getCppUtilityId() == null || request.getCppUtilityId().isBlank()) {
					errors.add("Missing cppUtilityId for processPlantId: " + request.getProcessPlantId());
					continue;
				}

				// Prefer the row UUID when the client sends it — unambiguous
				// even when multiple sender-plant rows share the same key.
				List<CalculatedProcessDemand> entities = new ArrayList<>();
				CalculatedProcessDemand directMatch = findCalculatedByRequestId(request, financialYear);
				if (directMatch != null) {
					entities.add(directMatch);
				} else {
					// Validate against master table — a (processPlant, cppUtility)
					// pair can have one row per sender CPP plant, so narrow by
					// cppPlantId/cppPlant when the request carries them.
					List<ProcessDemandMaster> masterMatches = processDemandMasterRepository
							.findAllByProcessPlantIdAndCppUtilityIdAndIsActiveTrue(
									request.getProcessPlantId(), request.getCppUtilityId())
							.stream()
							.filter(m -> keyMatches(m.getCppPlantId(), request.getCppPlantId())
									&& keyMatches(m.getCppPlant(), request.getCppPlant()))
							.toList();

					if (masterMatches.isEmpty()) {
						logger.warn("Invalid plant-utility combination: processPlantId={}, cppUtilityId={}, cppPlantId={}",
								request.getProcessPlantId(), request.getCppUtilityId(), request.getCppPlantId());
						errors.add("Invalid plant-utility combination: processPlantId=" + request.getProcessPlantId()
								+ ", cppUtilityId=" + request.getCppUtilityId());
						continue;
					}

					ProcessDemandMaster master = masterMatches.get(0);
					if (masterMatches.size() > 1) {
						logger.warn("Multiple master rows matched processPlantId={}, cppUtilityId={}, cppPlantId={} — using first",
								request.getProcessPlantId(), request.getCppUtilityId(), request.getCppPlantId());
					}

					// Find existing records — same narrowing; when duplicate rows
					// exist for the key, all of them are updated.
					entities.addAll(new ArrayList<>(
							calculatedProcessDemandRepository
									.findAllByFinancialYearAndProcessPlantIdAndCppUtilityId(
											financialYear, request.getProcessPlantId(), request.getCppUtilityId())
									.stream()
									.filter(e -> keyMatches(e.getCppPlantId(), request.getCppPlantId())
											&& keyMatches(e.getCppPlant(), request.getCppPlant()))
									.toList()));

					if (entities.isEmpty()) {
						// Create new record from master data
						CalculatedProcessDemand entity = new CalculatedProcessDemand();
						entity.setFinancialYear(financialYear);
						entity.setProcessPlant(master.getProcessPlant());
						entity.setProcessPlantId(master.getProcessPlantId());
						entity.setCppUtility(master.getCppUtility());
						entity.setCppUtilityId(master.getCppUtilityId());
						entity.setCppPlant(master.getCppPlant());
						entity.setCppPlantId(master.getCppPlantId());
						entity.setUom(master.getUom());
						entity.setCreatedAt(LocalDateTime.now());
						// Initialize all months to 0
						entity.setApr(0.0);
						entity.setMay(0.0);
						entity.setJun(0.0);
						entity.setJul(0.0);
						entity.setAug(0.0);
						entity.setSep(0.0);
						entity.setOct(0.0);
						entity.setNov(0.0);
						entity.setDec(0.0);
						entity.setJan(0.0);
						entity.setFeb(0.0);
						entity.setMar(0.0);
						entities.add(entity);
						logger.debug("Creating new record for: {} - {}", request.getProcessPlantId(), request.getCppUtilityId());
					}
				}

				for (CalculatedProcessDemand entity : entities) {
					// Update only non-null month values (partial update)
					if (request.getApr() != null) entity.setApr(request.getApr());
					if (request.getMay() != null) entity.setMay(request.getMay());
					if (request.getJun() != null) entity.setJun(request.getJun());
					if (request.getJul() != null) entity.setJul(request.getJul());
					if (request.getAug() != null) entity.setAug(request.getAug());
					if (request.getSep() != null) entity.setSep(request.getSep());
					if (request.getOct() != null) entity.setOct(request.getOct());
					if (request.getNov() != null) entity.setNov(request.getNov());
					if (request.getDec() != null) entity.setDec(request.getDec());
					if (request.getJan() != null) entity.setJan(request.getJan());
					if (request.getFeb() != null) entity.setFeb(request.getFeb());
					if (request.getMar() != null) entity.setMar(request.getMar());

					// Update audit fields
					entity.setRemarks(request.getRemarks());
					entity.setUpdatedAt(LocalDateTime.now());

					calculatedProcessDemandRepository.save(entity);
				}
				successCount++;

			} catch (Exception e) {
				logger.error("Error processing request for processPlantId={}, cppUtilityId={}: {}",
						request.getProcessPlantId(), request.getCppUtilityId(), e.getMessage());
				errors.add("Error processing processPlantId=" + request.getProcessPlantId()
						+ ", cppUtilityId=" + request.getCppUtilityId() + ": " + e.getMessage());
			}
		}

		logger.info("Update (v2) complete. Success: {}, Failures: {}", successCount, errors.size());

		return ProcessDemandUpdateResponse.builder()
				.totalReceived(requests.size())
				.successCount(successCount)
				.failureCount(errors.size())
				.errors(errors)
				.build();
	}

	@Override
	public byte[] exportConsumption(UUID plantId, String financialYear, boolean isAfterSave, List<CalculatedProcessDemandDTO> dtoList) {
		try {
			if (!isAfterSave) {
				dtoList = getProcessDemandByPlant(plantId,financialYear);
			}

			System.out.println("exportConsumption dtoList: " + dtoList);
			System.out.println("exportConsumption dtoList size: " + dtoList.size());

			Workbook workbook = new XSSFWorkbook();
			Sheet sheet = workbook.createSheet("Consumption");
			int currentRow = 0;

			CellStyle headerStyle = createHeaderStyle(workbook);
			CellStyle dataStyle = createDataStyle(workbook);
			CellStyle remarksStyle = createRemarksStyle(workbook);
			String startYearSuffix = financialYear.substring(2, 4);
			String endYearSuffix = financialYear.substring(5, 7);

		// Header row
		List<String> headers = new ArrayList<>();
		headers.add("Parent Plant");
		headers.add("Process Plant");
		headers.add("CPP Utilities");
		headers.add("CPP Utility Ids");
		headers.add("CPP Plant");
		headers.add("UOM");
		headers.add("Apr-" + startYearSuffix);
		headers.add("May-" + startYearSuffix);
		headers.add("Jun-" + startYearSuffix);
		headers.add("Jul-" + startYearSuffix);
		headers.add("Aug-" + startYearSuffix);
		headers.add("Sep-" + startYearSuffix);
		headers.add("Oct-" + startYearSuffix);
		headers.add("Nov-" + startYearSuffix);
		headers.add("Dec-" + startYearSuffix);
		headers.add("Jan-" + endYearSuffix);
		headers.add("Feb-" + endYearSuffix);
		headers.add("Mar-" + endYearSuffix);
		headers.add("Remarks");
		headers.add("Plant Code");
		headers.add("Id");

		if (isAfterSave) {
			headers.add("Status");
			headers.add("Error Description");
		}

		Row headerRow = sheet.createRow(currentRow++);
		for (int col = 0; col < headers.size(); col++) {
			Cell cell = headerRow.createCell(col);
			cell.setCellValue(headers.get(col));
			cell.setCellStyle(headerStyle);
		}
		
		// Hide Plant Code (19) and Id (20) columns
		sheet.setColumnHidden(19, true);
		sheet.setColumnHidden(20, true);

		// Data rows
		for (CalculatedProcessDemandDTO dto : dtoList) {
			Row row = sheet.createRow(currentRow++);
			int col = 0;

			Cell cell = row.createCell(col++);
			cell.setCellValue(dto.getParentPlantName() != null ? dto.getParentPlantName() : "");
			cell.setCellStyle(dataStyle);
			cell = row.createCell(col++);
			cell.setCellValue(dto.getProcessPlant() != null ? dto.getProcessPlant() : "");
			cell.setCellStyle(dataStyle);
			cell = row.createCell(col++);
			cell.setCellValue(dto.getCppUtility() != null ? dto.getCppUtility() : "");
			cell.setCellStyle(dataStyle);
			cell = row.createCell(col++);
			cell.setCellValue(dto.getCppUtilityId() != null ? dto.getCppUtilityId() : "");
			cell.setCellStyle(dataStyle);
			cell = row.createCell(col++);
			cell.setCellValue(dto.getCppPlant() != null ? dto.getCppPlant() : "");
			cell.setCellStyle(dataStyle);
			cell = row.createCell(col++);
			cell.setCellValue(dto.getUom() != null ? dto.getUom() : "");
			cell.setCellStyle(dataStyle);
			
			setDoubleCellValue(row.createCell(col++), dto.getApr(), dataStyle);
			setDoubleCellValue(row.createCell(col++), dto.getMay(), dataStyle);
			setDoubleCellValue(row.createCell(col++), dto.getJun(), dataStyle);
			setDoubleCellValue(row.createCell(col++), dto.getJul(), dataStyle);
			setDoubleCellValue(row.createCell(col++), dto.getAug(), dataStyle);
			setDoubleCellValue(row.createCell(col++), dto.getSep(), dataStyle);
			setDoubleCellValue(row.createCell(col++), dto.getOct(), dataStyle);
			setDoubleCellValue(row.createCell(col++), dto.getNov(), dataStyle);
			setDoubleCellValue(row.createCell(col++), dto.getDec(), dataStyle);
			setDoubleCellValue(row.createCell(col++), dto.getJan(), dataStyle);
			setDoubleCellValue(row.createCell(col++), dto.getFeb(), dataStyle);
			setDoubleCellValue(row.createCell(col++), dto.getMar(), dataStyle);
			
			cell = row.createCell(col++);
			cell.setCellValue(dto.getRemarks() != null ? dto.getRemarks() : "");
			cell.setCellStyle(remarksStyle);
			cell = row.createCell(col++);
			cell.setCellValue(dto.getProcessPlantId() != null ? dto.getProcessPlantId() : "");
			cell.setCellStyle(dataStyle); // Hidden column
			cell = row.createCell(col++);
			cell.setCellValue(dto.getId() != null ? dto.getId().toString() : "");
			cell.setCellStyle(dataStyle); // Hidden column

			if (isAfterSave) {
				cell = row.createCell(col++);
				cell.setCellValue(dto.getSaveStatus() != null ? dto.getSaveStatus() : "");
				cell.setCellStyle(dataStyle);
				cell = row.createCell(col++);
				cell.setCellValue(dto.getErrDescription() != null ? dto.getErrDescription() : "");
				cell.setCellStyle(dataStyle);
			}

			
		}

		int totalColumns = headers.size();
		for (int col = 0; col < totalColumns; col++) {
			if (col == 18) {
				sheet.setColumnWidth(col, 8000);
				continue;
			}
			sheet.autoSizeColumn(col);
			String headerText = headers.get(col);
			int headerWidth = Math.min(255 * 256, (headerText.length() + 2) * 256);
			if (sheet.getColumnWidth(col) < headerWidth) {
				sheet.setColumnWidth(col, headerWidth);
			}
		}

			ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
			workbook.write(outputStream);
			workbook.close();
			return outputStream.toByteArray();

		} catch (Exception e) {
			System.out.println("exportConsumption error: " + e.getMessage());
			e.printStackTrace();
		}
		return null;
	}

	@Override
	public AOPMessageVM importExcel(UUID plantId, String financialYear, MultipartFile file) {
		try {
			// Load existing records for comparison to skip unchanged rows
			List<CalculatedProcessDemandDTO> existingDtos = getProcessDemandByPlant(plantId, financialYear);
			Map<String, CalculatedProcessDemandDTO> existingByKey = new HashMap<>();
			for (CalculatedProcessDemandDTO rec : existingDtos) {
				String key = rec.getProcessPlantId() + ":" + rec.getCppUtilityId();
				existingByKey.put(key, rec);
			}
			logger.info("[Import] Loaded {} existing records for plant {} year {} for comparison", existingByKey.size(), plantId, financialYear);

			List<CalculatedProcessDemandDTO> data = readConsumption(file.getInputStream(), plantId, financialYear);

			// Separate failed records from successful ones; skip unchanged records
			List<CalculatedProcessDemandDTO> validRecords = new ArrayList<>();
			List<CalculatedProcessDemandDTO> failedRecords = new ArrayList<>();
			int skippedCount = 0;

			for (CalculatedProcessDemandDTO dto : data) {
				if (dto.getSaveStatus() != null && dto.getSaveStatus().equalsIgnoreCase("Failed")) {
					failedRecords.add(dto);
					continue;
				}

				// Skip unchanged records (compare with existing DB data)
				String key = dto.getProcessPlantId() + ":" + dto.getCppUtilityId();
				CalculatedProcessDemandDTO existing = existingByKey.get(key);
				if (existing != null && !isConsumptionModified(dto, existing)) {
					skippedCount++;
					logger.debug("[Import] Skipping unchanged record: {}", key);
					continue;
				}

				validRecords.add(dto);
			}

			logger.info("[Import] Total: {}, Skipped (unchanged): {}, To save: {}, Pre-failed: {}",
					data.size(), skippedCount, validRecords.size(), failedRecords.size());

			// Try to save valid records
			if (!validRecords.isEmpty()) {
				try {
					// Convert to update request DTOs and save
					List<ProcessDemandUpdateRequest> updateRequests = convertToUpdateRequests(validRecords);
					ProcessDemandUpdateResponse response = updateProcessDemand(financialYear, updateRequests);

					// Check if there were any errors during save
					if (response.getFailureCount() > 0) {
						// Mark failed records
						for (int i = 0; i < updateRequests.size(); i++) {
							if (i < response.getErrors().size()) {
								validRecords.get(i).setSaveStatus("Failed");
								validRecords.get(i).setErrDescription(response.getErrors().get(i));
								failedRecords.add(validRecords.get(i));
							}
						}
					}
				} catch (Exception e) {
					// Mark all valid records as failed if save fails
					for (CalculatedProcessDemandDTO dto : validRecords) {
						dto.setSaveStatus("Failed");
						dto.setErrDescription("Save failed: " + e.getMessage());
						failedRecords.add(dto);
					}
				}
			}

			AOPMessageVM aopMessageVM = new AOPMessageVM();
			if (!failedRecords.isEmpty()) {
				byte[] fileByteArray = exportConsumption(plantId, financialYear, true, failedRecords);
				String base64File = Base64.getEncoder().encodeToString(fileByteArray);
				aopMessageVM.setData(base64File);
				aopMessageVM.setCode(400);
				aopMessageVM.setMessage("Partial data has been saved");
			} else {
				aopMessageVM.setCode(200);
				aopMessageVM.setMessage("All data has been saved. Skipped " + skippedCount + " unchanged records, saved " + validRecords.size() + " records.");
			}

			return aopMessageVM;
		} catch (Exception e) {
			logger.error("[Import] Error importing file: {}", e.getMessage(), e);
			AOPMessageVM errorVM = new AOPMessageVM();
			errorVM.setCode(500);
			errorVM.setMessage("Error importing file: " + e.getMessage());
			return errorVM;
		}
	}

	private List<CalculatedProcessDemandDTO> readConsumption(InputStream inputStream, UUID plantId, String financialYear) {
		List<CalculatedProcessDemandDTO> dataList = new ArrayList<>();

		try (Workbook workbook = new XSSFWorkbook(inputStream)) {
			Sheet sheet = workbook.getSheetAt(0);
			Iterator<Row> rowIterator = sheet.iterator();

			// Skip header row
			if (rowIterator.hasNext()) {
				rowIterator.next();
			}

			while (rowIterator.hasNext()) {
				Row row = rowIterator.next();
				CalculatedProcessDemandDTO dto = new CalculatedProcessDemandDTO();
				
			try {
				int col = 0;
				col++; // Skip Parent Plant column (display only, not needed for import)
				dto.setProcessPlant(getStringCellValue(row.getCell(col++)));
				dto.setCppUtility(getStringCellValue(row.getCell(col++)));
				dto.setCppUtilityId(getStringCellValue(row.getCell(col++)));
				dto.setCppPlant(getStringCellValue(row.getCell(col++)));
				dto.setUom(getStringCellValue(row.getCell(col++)));
				
				dto.setApr(getDoubleCellValue(row.getCell(col++)));
				dto.setMay(getDoubleCellValue(row.getCell(col++)));
				dto.setJun(getDoubleCellValue(row.getCell(col++)));
				dto.setJul(getDoubleCellValue(row.getCell(col++)));
				dto.setAug(getDoubleCellValue(row.getCell(col++)));
				dto.setSep(getDoubleCellValue(row.getCell(col++)));
				dto.setOct(getDoubleCellValue(row.getCell(col++)));
				dto.setNov(getDoubleCellValue(row.getCell(col++)));
				dto.setDec(getDoubleCellValue(row.getCell(col++)));
				dto.setJan(getDoubleCellValue(row.getCell(col++)));
				dto.setFeb(getDoubleCellValue(row.getCell(col++)));
				dto.setMar(getDoubleCellValue(row.getCell(col++)));
				
				dto.setRemarks(getStringCellValue(row.getCell(col++)));
				dto.setProcessPlantId(getStringCellValue(row.getCell(col++))); // Read from hidden column
				// Hidden Id column (may be absent in older exports)
				String idValue = getStringCellValue(row.getCell(col++));
				if (idValue != null) {
					try {
						dto.setId(UUID.fromString(idValue.trim()));
					} catch (IllegalArgumentException ignored) {
						// Not a UUID — leave id null, key matching is used
					}
				}

				// Validate required fields
				if (dto.getProcessPlantId() == null || dto.getProcessPlantId().isEmpty()) {
					dto.setSaveStatus("Failed");
					dto.setErrDescription("Plant Code is missing");
				}
				if (dto.getCppUtilityId() == null || dto.getCppUtilityId().isEmpty()) {
					dto.setSaveStatus("Failed");
					dto.setErrDescription("CPP Utility Ids is missing");
				}

				} catch (Exception e) {
					e.printStackTrace();
					dto.setSaveStatus("Failed");
					dto.setErrDescription(e.getMessage());
				}

				System.out.println("outer missing plantCode: " + dto.getProcessPlantId());
				System.out.println("outer missing cppUtiltiyIds: " + dto.getCppUtilityId());
				if(dto.getProcessPlantId() == "40N6" && dto.getCppUtilityId() == "310027940") {
					System.out.println(" missing dto: " + dto);
					System.out.println("missing cppPlantId: " + dto.getCppPlantId());
				}

				if(dto.getProcessPlantId() == "40N6" && dto.getCppUtilityId() == "310027924") {
					System.out.println(" missing dto: " + dto);
					System.out.println("missing cppPlantId: " + dto.getCppPlantId());
				}
				dataList.add(dto);
			}

		} catch (Exception e) {
			e.printStackTrace();
		}

		return dataList;
	}

	/**
	 * Resolves the CalculatedProcessDemand row by its UUID when the client
	 * sends a valid id belonging to the requested financial year.
	 * Returns null for missing/invalid ids (e.g. Excel import or row-index
	 * fallback ids) so callers fall back to key matching.
	 */
	private CalculatedProcessDemand findCalculatedByRequestId(ProcessDemandUpdateRequest request, String financialYear) {
		if (request.getId() == null || request.getId().isBlank()) {
			return null;
		}
		try {
			return calculatedProcessDemandRepository.findById(UUID.fromString(request.getId().trim()))
					.filter(e -> financialYear.equals(e.getFinancialYear()))
					.orElse(null);
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	/**
	 * Null-safe key matcher: a blank request value matches anything;
	 * otherwise values must be equal ignoring case.
	 */
	private boolean keyMatches(String entityValue, String requestValue) {
		return requestValue == null || requestValue.isBlank()
				|| requestValue.equalsIgnoreCase(entityValue == null ? "" : entityValue);
	}

	private List<ProcessDemandUpdateRequest> convertToUpdateRequests(List<CalculatedProcessDemandDTO> dtoList) {
		List<ProcessDemandUpdateRequest> requests = new ArrayList<>();

		for (CalculatedProcessDemandDTO dto : dtoList) {
			ProcessDemandUpdateRequest request = ProcessDemandUpdateRequest.builder()
					.id(dto.getId() != null ? dto.getId().toString() : null)
					.processPlantId(dto.getProcessPlantId())
					.cppUtilityId(dto.getCppUtilityId())
					.cppPlantId(dto.getCppPlantId())
					.cppPlant(dto.getCppPlant())
					.apr(dto.getApr())
					.may(dto.getMay())
					.jun(dto.getJun())
					.jul(dto.getJul())
					.aug(dto.getAug())
					.sep(dto.getSep())
					.oct(dto.getOct())
					.nov(dto.getNov())
					.dec(dto.getDec())
					.jan(dto.getJan())
					.feb(dto.getFeb())
					.mar(dto.getMar())
					.remarks(dto.getRemarks())
					.build();
			
			requests.add(request);
		}
		
		return requests;
	}

	/**
	 * Check if imported consumption record is modified compared to existing DB record.
	 * Treats null and 0.0 as equal for numeric fields.
	 */
	private boolean isConsumptionModified(CalculatedProcessDemandDTO imported, CalculatedProcessDemandDTO existing) {
		if (existing == null) {
			return true;
		}
		return !valuesEqual(imported.getApr(), existing.getApr())
			|| !valuesEqual(imported.getMay(), existing.getMay())
			|| !valuesEqual(imported.getJun(), existing.getJun())
			|| !valuesEqual(imported.getJul(), existing.getJul())
			|| !valuesEqual(imported.getAug(), existing.getAug())
			|| !valuesEqual(imported.getSep(), existing.getSep())
			|| !valuesEqual(imported.getOct(), existing.getOct())
			|| !valuesEqual(imported.getNov(), existing.getNov())
			|| !valuesEqual(imported.getDec(), existing.getDec())
			|| !valuesEqual(imported.getJan(), existing.getJan())
			|| !valuesEqual(imported.getFeb(), existing.getFeb())
			|| !valuesEqual(imported.getMar(), existing.getMar())
			|| !Objects.equals(imported.getRemarks(), existing.getRemarks());
	}

	/**
	 * Compare two Double values treating null and 0.0 as equal.
	 */
	private boolean valuesEqual(Double a, Double b) {
		double valA = a != null ? a : 0.0;
		double valB = b != null ? b : 0.0;
		return Double.compare(valA, valB) == 0;
	}

	private void setDoubleCellValue(Cell cell, Double value, CellStyle style) {
		if (value != null) {
			cell.setCellValue(value);
		} else {
			cell.setCellValue("");
		}
		cell.setCellStyle(style);
	}

	private CellStyle createHeaderStyle(Workbook workbook) {
		CellStyle style = workbook.createCellStyle();
		style.setBorderTop(BorderStyle.THIN);
		style.setBorderBottom(BorderStyle.THIN);
		style.setBorderLeft(BorderStyle.THIN);
		style.setBorderRight(BorderStyle.THIN);
		style.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
		style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
		Font font = workbook.createFont();
		font.setBold(true);
		style.setFont(font);
		return style;
	}

	private CellStyle createDataStyle(Workbook workbook) {
		CellStyle style = workbook.createCellStyle();
		style.setBorderTop(BorderStyle.THIN);
		style.setBorderBottom(BorderStyle.THIN);
		style.setBorderLeft(BorderStyle.THIN);
		style.setBorderRight(BorderStyle.THIN);
		return style;
	}

	private CellStyle createRemarksStyle(Workbook workbook) {
		CellStyle style = createDataStyle(workbook);
		style.setWrapText(true);
		return style;
	}

	private String getStringCellValue(Cell cell) {
		if (cell == null) {
			return null;
		}

		try {
			String value;
			if (cell.getCellType() == CellType.NUMERIC) {
				value = String.valueOf((long) cell.getNumericCellValue());
			} else if (cell.getCellType() == CellType.STRING) {
				value = cell.getStringCellValue();
			} else if (cell.getCellType() == CellType.FORMULA) {
				value = cell.getStringCellValue();
			} else {
				return null;
			}
			
			if (value == null || value.trim().isEmpty()) {
				return null;
			}
			return value.trim();
		} catch (Exception e) {
			return null;
		}
	}

	private Double getDoubleCellValue(Cell cell) {
		if (cell == null) {
			return null;
		}

		try {
			if (cell.getCellType() == CellType.NUMERIC) {
				return cell.getNumericCellValue();
			} else if (cell.getCellType() == CellType.STRING) {
				String value = cell.getStringCellValue().trim();
				if (value.isEmpty()) {
					return null;
				}
				return Double.parseDouble(value);
			}
		} catch (NumberFormatException e) {
			// Return null for invalid numbers
		}
		return null;
	}
}

