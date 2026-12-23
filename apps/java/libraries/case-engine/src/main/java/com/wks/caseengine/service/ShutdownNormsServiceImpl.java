package com.wks.caseengine.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import javax.sql.DataSource;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.sql.CallableStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.sql.Connection;
import jakarta.persistence.Query;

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
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import com.wks.caseengine.dto.ShutdownConsumptionDTO;
import com.wks.caseengine.dto.ShutdownNormsValueDTO;
import com.wks.caseengine.entity.AopCalculation;
import com.wks.caseengine.entity.GradeShutdownNormsValue;
import com.wks.caseengine.entity.Plants;
import com.wks.caseengine.entity.ScreenMapping;
import com.wks.caseengine.entity.ShutdownNormsValue;
import com.wks.caseengine.entity.Sites;
import com.wks.caseengine.entity.Verticals;
import com.wks.caseengine.exception.RestInvalidArgumentException;
import com.wks.caseengine.message.vm.AOPMessageVM;
import com.wks.caseengine.repository.AopCalculationRepository;
import com.wks.caseengine.repository.GradeShutdownNormsValueRepository;
import com.wks.caseengine.repository.NormParametersRepository;
import com.wks.caseengine.repository.PlantsRepository;
import com.wks.caseengine.repository.ScreenMappingRepository;
import com.wks.caseengine.repository.ShutdownNormsRepository;
import com.wks.caseengine.repository.SiteRepository;
import com.wks.caseengine.repository.VerticalsRepository;
import com.wks.caseengine.utility.AOPCalculationUtility;
import com.wks.caseengine.utility.Utility;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;

@Service
public class ShutdownNormsServiceImpl implements ShutdownNormsService {
	private static final int FILTER_ARROW_PADDING = 4 * 256;

	@Autowired
	private ShutdownNormsRepository shutdownNormsRepository;

	@PersistenceContext
	private EntityManager entityManager;
	@Autowired
	PlantsRepository plantsRepository;
	@Autowired
	SiteRepository siteRepository;
	@Autowired
	VerticalsRepository verticalRepository;
	
	@Autowired
	private ScreenMappingRepository screenMappingRepository;
	
	@Autowired
	private AopCalculationRepository aopCalculationRepository;
	
	@Autowired
	private NormParametersRepository normParametersRepository;
	
	@Autowired
	private GradeShutdownNormsValueRepository gradeShutdownNormsValueRepository;
	
	private DataSource dataSource;
	
	@Autowired
	private  PlantService plantService;
	
	@Autowired
	private SlowdownNormsService slowdownNormsService;
	
	@Autowired
	private ShutDownPlanService shutDownPlanService;

	@Autowired
	private AOPConsumptionNormService aopConsumptionNormService;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private AOPCalculationUtility aopCalculationUtility;

	// Inject or set your DataSource (e.g., via constructor or setter)
	public ShutdownNormsServiceImpl(DataSource dataSource) {
		this.dataSource = dataSource;
	}

	@Override
	public AOPMessageVM getShutdownNormsData(String year, String plantId,String gradeId) {
		try {
			List<Object[]> objList = null;
			Plants plant = plantsRepository.findById(UUID.fromString(plantId)).get();
			Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
			String verticalName = plantsRepository.findVerticalNameByPlantId(UUID.fromString(plantId));
			Sites site = siteRepository.findById(plant.getSiteFkId()).get();
			Boolean withGrade=false;
			boolean elastomerHmdSbr = vertical.getName().equalsIgnoreCase("ELASTOMER") && site.getName().equalsIgnoreCase("HMD") && plant.getName().equalsIgnoreCase("SBR");
			boolean pvc = vertical.getName().equalsIgnoreCase("PVC");
			Boolean elastomer = vertical.getName().equalsIgnoreCase("Elastomer") && site.getName().equalsIgnoreCase("JMD") && plant.getName().equalsIgnoreCase("HIIR");
			boolean staple = vertical.getName().equalsIgnoreCase("STAPLE");
			boolean filament = vertical.getName().equalsIgnoreCase("Filament");
			boolean pyPet = vertical.getName().equalsIgnoreCase("PY-PET");
			boolean ptapmdpia = vertical.getName().equalsIgnoreCase("PTA") && site.getName().equalsIgnoreCase("PMD") && plant.getName().equalsIgnoreCase("PIA");
			if(elastomerHmdSbr || pvc) {
				withGrade=true;
			}if(elastomer) {
				String storedProcedure = verticalName + "_" + site.getName() + "_GetShutdownnormsGrade";
				objList = getShutdownConsumptionData( plantId,year, storedProcedure);
				return getShutdownGradeData(objList, plantId, year,gradeId);
			}
			else if (( vertical.getName().equalsIgnoreCase("PCG") || vertical.getName().equalsIgnoreCase("VCM") || vertical.getName().equalsIgnoreCase("Chemical") || vertical.getName().equalsIgnoreCase("AROMATICS") || vertical.getName().equalsIgnoreCase("ELASTOMER") || vertical.getName().equalsIgnoreCase("MEG") || vertical.getName().equalsIgnoreCase("PTA") || vertical.getName().equalsIgnoreCase("Staple") || vertical.getName().equalsIgnoreCase("Filament")|| pyPet || vertical.getName().equalsIgnoreCase("RefineryUtility")) && (!withGrade)) {
				//objList = getShutdownNormsMEG(year, plant.getId(), "vwScrnShutdownNorms");
				// view converted to sp
				String storedProcedure = verticalName + "_" + site.getName() + "_GetShutdownnorms";
				if(vertical.getName().equalsIgnoreCase("PCG")) {  
					storedProcedure = "RIL.AOP.Refinery].[dbo].[" + storedProcedure;
				}
				objList = getShutdownConsumptionData( plantId,year, storedProcedure);
			}
			// else if (  vertical.getName().equalsIgnoreCase("PVC") ) {
			// 	String viewName="vwScrn"+vertical.getName()+"ShutdownNorms";
			// 	objList = getShutdownNormsMEG(year, plant.getId(), viewName, gradeId);
			// }
			else if(vertical.getName().equalsIgnoreCase("CRACKER")) {
				List<Object[]> obj=getShutdownConsumptionData(plantId,year);
				boolean isCrackerC2 = vertical.getName().equalsIgnoreCase("CRACKER") && site.getName().equalsIgnoreCase("C2");
				return getData(obj, plantId, year, isCrackerC2);
			}else if(withGrade) {
				String storedProcedure = verticalName + "_" + site.getName() + "_GetShutdownnormsGrade";
				objList = getShutdownConsumptionData( plantId,year, storedProcedure);
				return getShutdownGradeData(objList, plantId, year,gradeId);
			}
			else {
				String storedProcedure = verticalName + "_" + site.getName() + "_GetShutdownnorms";
				objList = getShutdownConsumptionData( plantId,year, storedProcedure);
				return getShutdownGradeData(objList, plantId, year,gradeId);
			} 
			// List<Object[]> objList = shutdownNormsRepository.findByYearAndPlantFkId(year,
			// UUID.fromString(plantId));
			System.out.println("obj.size(): " + objList.size());
			List<ShutdownNormsValueDTO> shutdownNormsValueDTOList = new ArrayList<>();
			for (Object[] row : objList) {
				ShutdownNormsValueDTO shutdownNormsValueDTO = new ShutdownNormsValueDTO();
				shutdownNormsValueDTO.setId(row[0] != null ? row[0].toString() : null);
				shutdownNormsValueDTO.setSiteFkId(row[1] != null ? row[1].toString() : null);
				shutdownNormsValueDTO.setPlantFkId(row[2] != null ? row[2].toString() : null);
				shutdownNormsValueDTO.setVerticalFkId(row[3] != null ? row[3].toString() : null);
				shutdownNormsValueDTO.setMaterialFkId(row[4] != null ? row[4].toString() : null);
				shutdownNormsValueDTO.setApril(row[5] != null ? Double.parseDouble(row[5].toString()) : 0.0);
				shutdownNormsValueDTO.setMay(row[6] != null ? Double.parseDouble(row[6].toString()) : 0.0);
				shutdownNormsValueDTO.setJune(row[7] != null ? Double.parseDouble(row[7].toString()) : 0.0);
				shutdownNormsValueDTO.setJuly(row[8] != null ? Double.parseDouble(row[8].toString()) : 0.0);
				shutdownNormsValueDTO.setAugust(row[9] != null ? Double.parseDouble(row[9].toString()) : 0.0);
				shutdownNormsValueDTO.setSeptember(row[10] != null ? Double.parseDouble(row[10].toString()) : 0.0);
				shutdownNormsValueDTO.setOctober(row[11] != null ? Double.parseDouble(row[11].toString()) : 0.0);
				shutdownNormsValueDTO.setNovember(row[12] != null ? Double.parseDouble(row[12].toString()) : 0.0);
				shutdownNormsValueDTO.setDecember(row[13] != null ? Double.parseDouble(row[13].toString()) : 0.0);
				shutdownNormsValueDTO.setJanuary(row[14] != null ? Double.parseDouble(row[14].toString()) : 0.0);
				shutdownNormsValueDTO.setFebruary(row[15] != null ? Double.parseDouble(row[15].toString()) : 0.0);
				shutdownNormsValueDTO.setMarch(row[16] != null ? Double.parseDouble(row[16].toString()) : 0.0);

				shutdownNormsValueDTO.setFinancialYear(row[17] != null ? row[17].toString() : null);
				shutdownNormsValueDTO.setRemarks(row[18] != null ? row[18].toString() : " ");
				shutdownNormsValueDTO.setCreatedOn(row[19] != null ? (Date) row[19] : null);
				shutdownNormsValueDTO.setModifiedOn(row[20] != null ? (Date) row[20] : null);
				shutdownNormsValueDTO.setMcuVersion(row[21] != null ? row[21].toString() : null);
				shutdownNormsValueDTO.setUpdatedBy(row[22] != null ? row[22].toString() : null);
				shutdownNormsValueDTO.setNormParameterTypeId(row[23] != null ? row[23].toString() : null);
				shutdownNormsValueDTO.setNormParameterTypeName(row[24] != null ? row[24].toString() : null);
				shutdownNormsValueDTO.setNormParameterTypeDisplayName(row[25] != null ? row[25].toString() : null);
				shutdownNormsValueDTO.setUOM(row[28] != null ? row[28].toString() : null);
				shutdownNormsValueDTO.setIsEditable(row[29] != null ? Boolean.valueOf(row[29].toString()) : false);
				shutdownNormsValueDTO.setProductName(row[30] != null ? row[30].toString() : null);
				if(staple || filament || pyPet || ptapmdpia){
					shutdownNormsValueDTO.setSapCode(row[31] != null ? row[31].toString() : "");
					}
				shutdownNormsValueDTOList.add(shutdownNormsValueDTO);
			}
			Map<String, Object> map = new HashMap<>();

			List<AopCalculation> aopCalculation = aopCalculationRepository
					.findByPlantIdAndAopYearAndCalculationScreen(UUID.fromString(plantId), year, "shutdown-norms");
			map.put("mcuNormsValueDTOList", shutdownNormsValueDTOList);
			map.put("aopCalculation", aopCalculation);
			
			AOPMessageVM aopMessageVM = new AOPMessageVM();
			aopMessageVM.setCode(200);
			aopMessageVM.setData(map);
			aopMessageVM.setMessage("Data fetched successfully");

			return aopMessageVM;
		} catch (IllegalArgumentException e) {
			e.printStackTrace();
			throw new RestInvalidArgumentException("Invalid UUID format for Plant ID", e);
		} catch (Exception ex) {
			ex.printStackTrace();
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}

	@Override
	public AOPMessageVM getShutdownNormsGradeWiseData(String year, String plantId,String gradeId) {
		try {
			Plants plant = plantsRepository.findById(UUID.fromString(plantId)).get();
			Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
			Sites site = siteRepository.findById(plant.getSiteFkId()).get();
			String verticalName = vertical.getName();
			List<Object[]> objList = null;
			
			
		    String storedProcedure = verticalName + "_" + site.getName() + "_GetShutdownnorms";
			objList = getShutdownNormsGradeWiseDataFromSP( plantId,year, gradeId, storedProcedure);

			List<ShutdownNormsValueDTO> shutdownNormsValueDTOList = new ArrayList<>();
			for (Object[] row : objList) {
				ShutdownNormsValueDTO shutdownNormsValueDTO = new ShutdownNormsValueDTO();
			
					shutdownNormsValueDTO.setId(row[0] != null ? row[0].toString() : null);
					shutdownNormsValueDTO.setSiteFkId(row[1] != null ? row[1].toString() : null);
					shutdownNormsValueDTO.setPlantFkId(row[2] != null ? row[2].toString() : null);
					shutdownNormsValueDTO.setVerticalFkId(row[3] != null ? row[3].toString() : null);
					shutdownNormsValueDTO.setMaterialFkId(row[4] != null ? row[4].toString() : null);
					shutdownNormsValueDTO.setGradeFkId(row[5] != null ? row[5].toString() : null);
					shutdownNormsValueDTO.setApril(row[6] != null ? Double.parseDouble(row[6].toString()) : 0.0);
					shutdownNormsValueDTO.setMay(row[7] != null ? Double.parseDouble(row[7].toString()) : 0.0);
					shutdownNormsValueDTO.setJune(row[8] != null ? Double.parseDouble(row[8].toString()) : 0.0);
					shutdownNormsValueDTO.setJuly(row[9] != null ? Double.parseDouble(row[9].toString()) : 0.0);
					shutdownNormsValueDTO.setAugust(row[10] != null ? Double.parseDouble(row[10].toString()) : 0.0);
					shutdownNormsValueDTO.setSeptember(row[11] != null ? Double.parseDouble(row[11].toString()) : 0.0);
					shutdownNormsValueDTO.setOctober(row[12] != null ? Double.parseDouble(row[12].toString()) : 0.0);
					shutdownNormsValueDTO.setNovember(row[13] != null ? Double.parseDouble(row[13].toString()) : 0.0);
					shutdownNormsValueDTO.setDecember(row[14] != null ? Double.parseDouble(row[14].toString()) : 0.0);
					shutdownNormsValueDTO.setJanuary(row[15] != null ? Double.parseDouble(row[15].toString()) : 0.0);
					shutdownNormsValueDTO.setFebruary(row[16] != null ? Double.parseDouble(row[16].toString()) : 0.0);
					shutdownNormsValueDTO.setMarch(row[17] != null ? Double.parseDouble(row[17].toString()) : 0.0);
	
					shutdownNormsValueDTO.setFinancialYear(row[18] != null ? row[18].toString() : null);
					shutdownNormsValueDTO.setRemarks(row[19] != null ? row[19].toString() : " ");
					shutdownNormsValueDTO.setCreatedOn(row[20] != null ? (Date) row[20] : null);
					shutdownNormsValueDTO.setModifiedOn(row[21] != null ? (Date) row[21] : null);
					shutdownNormsValueDTO.setMcuVersion(row[22] != null ? row[22].toString() : null);
					shutdownNormsValueDTO.setUpdatedBy(row[23] != null ? row[23].toString() : null);
					shutdownNormsValueDTO.setNormParameterTypeId(row[24] != null ? row[24].toString() : null);
					shutdownNormsValueDTO.setNormParameterTypeName(row[25] != null ? row[25].toString() : null);
					shutdownNormsValueDTO.setNormParameterTypeDisplayName(row[26] != null ? row[26].toString() : null);
					shutdownNormsValueDTO.setMaterialDisplayOrder(row[28] != null ? Integer.parseInt(row[28].toString()) : null);
					shutdownNormsValueDTO.setUOM(row[29] != null ? row[29].toString() : null);
					shutdownNormsValueDTO.setIsEditable(row[30] != null ? Boolean.valueOf(row[30].toString()) : null);
					shutdownNormsValueDTO.setProductName(row[31] != null ? row[31].toString() : null);
					shutdownNormsValueDTOList.add(shutdownNormsValueDTO);
	
				
			}
			Map<String, Object> map = new HashMap<>();
	
			List<AopCalculation> aopCalculation = aopCalculationRepository
					.findByPlantIdAndAopYearAndCalculationScreen(UUID.fromString(plantId), year, "shutdown-norms");
			map.put("mcuNormsValueDTOList", shutdownNormsValueDTOList);
			map.put("aopCalculation", aopCalculation);
			
			AOPMessageVM aopMessageVM = new AOPMessageVM();
			aopMessageVM.setCode(200);
			aopMessageVM.setData(map);
			aopMessageVM.setMessage("Data fetched successfully");
	
			return aopMessageVM;
			
		} catch (IllegalArgumentException e) {
			e.printStackTrace();
			throw new RestInvalidArgumentException("Invalid UUID format for Plant ID", e);
		} catch (Exception ex) {
			ex.printStackTrace();
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}
	
	public byte[] exportShutdownNormsAllGrades(
	        String year,
	        UUID plantFKId,
	        boolean isAfterSave,
	        List<ShutdownNormsValueDTO> dtoList) { 
	    try {
	        AOPMessageVM gradesVM = getUniqueGrades(year, plantFKId.toString());
	        List<Map<String, String>> gradeInfoList = extractGradeInfo(gradesVM);
	        
	        if (gradeInfoList == null || gradeInfoList.isEmpty()) {
	            return null;
	        }

	        Workbook workbook = new XSSFWorkbook();
	        
	        // Styles
	        CellStyle lockedStyle = Utility.createLockedStyle(workbook); // Assuming this has setLocked(true)
	        CellStyle unlockedStyle = Utility.createUnlockedStyle(workbook);
	        unlockedStyle.setLocked(false); // CRITICAL: Ensure active cells are explicitly unlocked

	        CellStyle lockedGrayStyle = workbook.createCellStyle();
	        lockedGrayStyle.setLocked(true); // CRITICAL: This disables input
	        lockedGrayStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
	        lockedGrayStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
	        lockedGrayStyle.setBorderBottom(BorderStyle.THIN);
	        lockedGrayStyle.setBorderTop(BorderStyle.THIN);
	        lockedGrayStyle.setBorderLeft(BorderStyle.THIN);
	        lockedGrayStyle.setBorderRight(BorderStyle.THIN);

	        for (Map<String, String> gradeInfo : gradeInfoList) {
	            String currentGradeId = gradeInfo.get("gradeId");
	            String displayName = gradeInfo.get("displayName");
	            
	            String sheetName = Utility.sanitizeSheetName(displayName != null ? displayName : "Grade_" + currentGradeId);
	            Sheet sheet = workbook.createSheet(sheetName);

	            // ENABLE PROTECTION: This is required for 'Locked' cells to actually be uneditable
	            sheet.protectSheet("secret_password"); 

	            List<ShutdownNormsValueDTO> currentDtoList = new ArrayList<>();

	            if (!isAfterSave) {
	                AOPMessageVM aopMessageVM = getShutdownNormsData(year, plantFKId.toString(), currentGradeId);
	                if (aopMessageVM != null && aopMessageVM.getData() != null) {
	                    Map<String, Object> responseMap = (Map<String, Object>) aopMessageVM.getData();
	                    List<ShutdownNormsValueDTO> fetched = (List<ShutdownNormsValueDTO>) responseMap.get("mcuNormsValueDTOList");
	                    if (fetched != null) currentDtoList.addAll(fetched);
	                }
	            } else if (dtoList != null) {
	                currentDtoList = dtoList.stream()
	                        .filter(dto -> currentGradeId.equals(dto.getGradeFkId()))
	                        .collect(Collectors.toList());
	            }

	            if (currentDtoList.isEmpty()) {
	                continue; 
	            }

	            Set<Integer> activeMonths = getActiveMonthsForExport(plantFKId, year, currentGradeId,null);
	            int currentRowIndex = 0;

	            // Headers
	            List<String> headers = new ArrayList<>(Arrays.asList("Type", "Particulars", "UOM"));
	            headers.addAll(Utility.getAcademicYearMonths(year));
	            headers.add("Remarks");
	            headers.add("Id");
	            headers.add("Material Id");
	            if (isAfterSave) {
	                headers.add("Status");
	                headers.add("Error Description");
	            }

	            Row headerRow = sheet.createRow(currentRowIndex++);
	            CellStyle headerStyle = Utility.createBoldBorderedStyle(workbook);
	            headerStyle.setLocked(true); // Lock headers

	            for (int col = 0; col < headers.size(); col++) {
	                Cell cell = headerRow.createCell(col);
	                cell.setCellValue(headers.get(col));
	                cell.setCellStyle(headerStyle);
	            }

	            // Data Rows
	            for (ShutdownNormsValueDTO dto : currentDtoList) {
	                Row row = sheet.createRow(currentRowIndex++);
	                List<Object> rowValues = new ArrayList<>();
	                rowValues.add(dto.getNormParameterTypeDisplayName());
	                rowValues.add(dto.getProductName());
	                rowValues.add(dto.getUOM());
	                rowValues.add(dto.getApril());
	                rowValues.add(dto.getMay());
	                rowValues.add(dto.getJune());
	                rowValues.add(dto.getJuly());
	                rowValues.add(dto.getAugust());
	                rowValues.add(dto.getSeptember());
	                rowValues.add(dto.getOctober());
	                rowValues.add(dto.getNovember());
	                rowValues.add(dto.getDecember());
	                rowValues.add(dto.getJanuary());
	                rowValues.add(dto.getFebruary());
	                rowValues.add(dto.getMarch());
	                rowValues.add(dto.getRemarks());
	                rowValues.add(dto.getId());
	                rowValues.add(dto.getMaterialFkId());
	                
	                if (isAfterSave) {
	                    rowValues.add(dto.getSaveStatus());
	                    rowValues.add(dto.getErrDescription());
	                }

	                boolean isRowEditable = (dto.getIsEditable() != null) ? dto.getIsEditable() : true;

	                for (int col = 0; col < rowValues.size(); col++) {
	                    Cell cell = row.createCell(col);
	                    Object val = rowValues.get(col);

	                    if (val instanceof Number) {
	                        cell.setCellValue(((Number) val).doubleValue());
	                    } else if (val instanceof Boolean) {
	                        cell.setCellValue((Boolean) val);
	                    } else {
	                        cell.setCellValue(val != null ? val.toString() : "");
	                    }

	                    // Resolve style based on column and activeMonths
	                    // resolveCellStyleForExport must return 'lockedGrayStyle' for non-active months
	                    // and 'unlockedStyle' for active months
	                    cell.setCellStyle(resolveCellStyleForExport(col, isRowEditable, activeMonths,
	                            lockedStyle, unlockedStyle, lockedGrayStyle));
	                }
	            }

	            sheet.setColumnHidden(16, true); 
	            sheet.setColumnHidden(17, true); 
	            for (int i = 0; i < 3; i++) { sheet.autoSizeColumn(i); } 
	        }

	        try (ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
	            workbook.write(outputStream);
	            workbook.close();
	            return outputStream.toByteArray();
	        }

	    } catch (Exception e) {
	        e.printStackTrace();
	    }
	    return null;
	}
	
	public byte[] exportShutdownNorms(
			String year,
			UUID plantFKId,
			boolean isAfterSave,
			List<ShutdownNormsValueDTO> dtoList,
			boolean allGrade) {
		try {
			Plants plant = plantsRepository.findById(plantFKId).get();
			Sites site = siteRepository.findById(plant.getSiteFkId()).get();
			Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();

			boolean elastomerHmd = vertical.getName().equalsIgnoreCase("ELASTOMER") && site.getName().equalsIgnoreCase("HMD");
			boolean elastomerVmd = vertical.getName().equalsIgnoreCase("ELASTOMER") && site.getName().equalsIgnoreCase("VMD");

			AOPMessageVM gradesVM = getUniqueGrades(year, plantFKId.toString());
			List<Map<String, String>> gradeInfoList = extractGradeInfo(gradesVM);
			Workbook workbook = new XSSFWorkbook();
		CellStyle lockedStyle = Utility.createLockedStyle(workbook);
		CellStyle unlockedStyle = Utility.createUnlockedStyle(workbook);
		unlockedStyle.setLocked(false); // CRITICAL: Ensure active cells are explicitly unlocked

		// Gray out non-active month columns based on activeMonths
		CellStyle lockedGrayStyle = workbook.createCellStyle();
			lockedGrayStyle.setLocked(true);
			lockedGrayStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
			lockedGrayStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
			lockedGrayStyle.setBorderBottom(BorderStyle.THIN);
			lockedGrayStyle.setBorderTop(BorderStyle.THIN);
			lockedGrayStyle.setBorderLeft(BorderStyle.THIN);
			lockedGrayStyle.setBorderRight(BorderStyle.THIN);

			if (allGrade) {
				Map<String, String> allGradeInfo = gradeInfoList.stream()
						.filter(g -> {
							String dn = g.get("name");
							return dn != null && "All Grade".equalsIgnoreCase(dn.trim());
						})
						.findFirst()
						.orElse(null);

				if (allGradeInfo != null) {
					String currentGradeId = allGradeInfo.get("gradeId");
					List<ShutdownNormsValueDTO> currentDtoList = new ArrayList<>();
					List<Boolean> isEditable = new ArrayList<>();
					AOPMessageVM aopMessageVM = null;

					if (!isAfterSave) {
						aopMessageVM = getShutdownNormsData(year, plantFKId.toString(), currentGradeId);
					}

					if (aopMessageVM != null && aopMessageVM.getData() != null) {
						Map<String, Object> responseMap = (Map<String, Object>) aopMessageVM.getData();
						List<ShutdownNormsValueDTO> fetched = (List<ShutdownNormsValueDTO>) responseMap
								.get("mcuNormsValueDTOList");
						if (fetched != null) {
							currentDtoList.addAll(fetched);
						}
					} else if (isAfterSave) {
						currentDtoList = dtoList.stream()
								.filter(dto -> currentGradeId.equals(dto.getGradeFkId()))
								.collect(Collectors.toList());
					}

					// If nothing to write, skip creation
					if (!currentDtoList.isEmpty()) {
						Set<Integer> activeMonths = getActiveMonthsForExport(plantFKId, year, currentGradeId, plant.getName());

					String sheetName = Utility.sanitizeSheetName("All Grade");
					Sheet sheet = workbook.createSheet(sheetName);
					// ENABLE PROTECTION: Required for 'Locked' cells to actually be uneditable
					sheet.protectSheet("secret_password");
					int currentRow = 0;

						List<List<Object>> rows = new ArrayList<>();
						for (ShutdownNormsValueDTO dto : currentDtoList) {
							List<Object> list = new ArrayList<>();
							list.add(dto.getNormParameterTypeDisplayName());
							list.add(dto.getProductName());
							list.add(dto.getUOM());
							list.add(dto.getApril());
							list.add(dto.getMay());
							list.add(dto.getJune());
							list.add(dto.getJuly());
							list.add(dto.getAugust());
							list.add(dto.getSeptember());
							list.add(dto.getOctober());
							list.add(dto.getNovember());
							list.add(dto.getDecember());
							list.add(dto.getJanuary());
							list.add(dto.getFebruary());
							list.add(dto.getMarch());
							list.add(dto.getRemarks());
							list.add(dto.getId());
							list.add(dto.getMaterialFkId());
							isEditable.add(dto.getIsEditable());
							if (isAfterSave) {
								list.add(dto.getSaveStatus());
								list.add(dto.getErrDescription());
							}
							rows.add(list);
						}

						List<String> innerHeaders = new ArrayList<>();
						innerHeaders.add("Type");
						innerHeaders.add("Particulars");
						innerHeaders.add("UOM");
						List<String> monthsList = Utility.getAcademicYearMonths(year);
						innerHeaders.addAll(monthsList);
						innerHeaders.add("Remarks");
						innerHeaders.add("Id");
						innerHeaders.add("Material Id");
						if (isAfterSave) {
							innerHeaders.add("Status");
							innerHeaders.add("Error Description");
						}
						List<List<String>> headers = new ArrayList<>();
						headers.add(innerHeaders);

						for (List<String> headerRowData : headers) {
							Row headerRow = sheet.createRow(currentRow++);
							for (int col = 0; col < headerRowData.size(); col++) {
								Cell cell = headerRow.createCell(col);
								cell.setCellValue(headerRowData.get(col));
								cell.setCellStyle(Utility.createBoldBorderedStyle(workbook));
							}
						}

						for (int rowIndex = 0; rowIndex < rows.size(); rowIndex++) {
							List<Object> rowData = rows.get(rowIndex);
							boolean isRowEditable = true;

							if (rowIndex < isEditable.size() && isEditable.get(rowIndex) != null) {
								isRowEditable = isEditable.get(rowIndex);
							}

							Row row = sheet.createRow(currentRow++);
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

								cell.setCellStyle(resolveCellStyleForExport(col, isRowEditable, activeMonths,
										lockedStyle, unlockedStyle, lockedGrayStyle));
							}
						}

						// hide internal id/material columns
						sheet.setColumnHidden(16, true);
						sheet.setColumnHidden(17, true);
					}
				} else {
					// no grade named "All Grade" found � do not aggregate everything accidentally.
					// Optionally: you could fall back to aggregated behavior here if desired.
				}

			} else {
				// allGrade == false -> create a sheet per grade, but skip the grade named "All
				// Grade"
				for (Map<String, String> gradeInfo : gradeInfoList) {

					String currentGradeId = gradeInfo.get("gradeId");
					String displayName = gradeInfo.get("displayName");
					if (displayName != null && "All Grade".equalsIgnoreCase(displayName.trim())) {
						// skip the "All Grade" sheet when not requesting allGrade
						continue;
					}

				String sheetName = Utility.sanitizeSheetName(displayName);

				AOPMessageVM aopMessageVM = null;
				List<ShutdownNormsValueDTO> currentDtoList = new ArrayList<>();
				List<Boolean> isEditable = new ArrayList<>();
				if (!isAfterSave) {
					aopMessageVM = getShutdownNormsData(year, plantFKId.toString(), currentGradeId);
				}
				if (aopMessageVM != null && aopMessageVM.getData() != null) {
					Map<String, Object> responseMap = (Map<String, Object>) aopMessageVM.getData();
					currentDtoList = (List<ShutdownNormsValueDTO>) responseMap.get("mcuNormsValueDTOList");
				} else if (isAfterSave) {
					currentDtoList = dtoList.stream()
							.filter(dto -> currentGradeId.equals(dto.getGradeFkId()))
							.collect(Collectors.toList());
				} else {
					continue;
				}

				// Error file (after save): only create tabs for grades that have failed records
				if (isAfterSave && (currentDtoList == null || currentDtoList.isEmpty())) {
					continue;
				}

				Set<Integer> activeMonths = getActiveMonthsForExport(plantFKId, year, currentGradeId, plant.getName());

				if(elastomerHmd || elastomerVmd) {
					// fetch shutdown months only
					activeMonths = getActiveShutdownMonthsForExport(plantFKId, year, currentGradeId, plant.getName());
				}

				Sheet sheet = workbook.createSheet(sheetName);
				// ENABLE PROTECTION: Required for 'Locked' cells to actually be uneditable
				sheet.protectSheet("secret_password");
				int currentRow = 0;

					List<List<Object>> rows = new ArrayList<>();
					for (ShutdownNormsValueDTO dto : currentDtoList) {
						List<Object> list = new ArrayList<>();
						list.add(dto.getNormParameterTypeDisplayName());
						list.add(dto.getProductName());
						list.add(dto.getUOM());
						list.add(dto.getApril());
						list.add(dto.getMay());
						list.add(dto.getJune());
						list.add(dto.getJuly());
						list.add(dto.getAugust());
						list.add(dto.getSeptember());
						list.add(dto.getOctober());
						list.add(dto.getNovember());
						list.add(dto.getDecember());
						list.add(dto.getJanuary());
						list.add(dto.getFebruary());
						list.add(dto.getMarch());
						list.add(dto.getRemarks());
						list.add(dto.getId());
						list.add(dto.getMaterialFkId());
						isEditable.add(dto.getIsEditable());

						if (isAfterSave) {
							list.add(dto.getSaveStatus());
							list.add(dto.getErrDescription());
						}
						rows.add(list);
					}

					List<String> innerHeaders = new ArrayList<>();
					innerHeaders.add("Type");
					innerHeaders.add("Particulars");
					innerHeaders.add("UOM");
					List<String> monthsList = Utility.getAcademicYearMonths(year);
					innerHeaders.addAll(monthsList);
					innerHeaders.add("Remarks");
					innerHeaders.add("Id");
					innerHeaders.add("Material Id");
					if (isAfterSave) {
						innerHeaders.add("Status");
						innerHeaders.add("Error Description");
					}
					List<List<String>> headers = new ArrayList<>();
					headers.add(innerHeaders);

					for (List<String> headerRowData : headers) {
						Row headerRow = sheet.createRow(currentRow++);
						for (int col = 0; col < headerRowData.size(); col++) {
							Cell cell = headerRow.createCell(col);
							cell.setCellValue(headerRowData.get(col));
							cell.setCellStyle(Utility.createBoldBorderedStyle(workbook));
						}
					}

					for (int rowIndex = 0; rowIndex < rows.size(); rowIndex++) {
						List<Object> rowData = rows.get(rowIndex);
						boolean isRowEditable = true;

						if (rowIndex < isEditable.size() && isEditable.get(rowIndex) != null) {
							isRowEditable = isEditable.get(rowIndex);
						}

						Row row = sheet.createRow(currentRow++);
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

							cell.setCellStyle(resolveCellStyleForExport(col, isRowEditable, activeMonths,
									lockedStyle, unlockedStyle, lockedGrayStyle));
						}
					}
					sheet.setColumnHidden(16, true);
					sheet.setColumnHidden(17, true);

				} // end for gradeInfoList
			} // end else(allGrade)

			try {
				ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
				workbook.write(outputStream);
				workbook.close();
				return outputStream.toByteArray();
			} catch (Exception e) {
				e.printStackTrace();
			}

		} catch (Exception e) {
			e.printStackTrace();
		}
		return null;
	}
	
	@Override
	public AOPMessageVM importExcel(String year, UUID plantFKId, String gradeId, MultipartFile file,boolean allGrade) {
		// TODO Auto-generated method stub
		try {
			Plants plant = plantsRepository.findById(plantFKId).get();
			List<ShutdownNormsValueDTO> data=null;
			Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
			Sites site = siteRepository.findById(plant.getSiteFkId()).get();
			boolean pvc = vertical.getName().equalsIgnoreCase("PVC") && (site.getName().equalsIgnoreCase("VMD") || site.getName().equalsIgnoreCase("DMD"));
			if(vertical.getName().equalsIgnoreCase("PE") || vertical.getName().equalsIgnoreCase("PP") || vertical.getName().equalsIgnoreCase("PET") || pvc) {
				 data= readShutdownConsumption(file.getInputStream(), plantFKId, year);
			}
			else {
				data = readShutdownConsumption(file.getInputStream(), plantFKId, year);
			}
			Map<String,Object> records = savePPShutdownNormsData(data);
			@SuppressWarnings("unchecked")
			List<ShutdownNormsValueDTO> failedRecords = (List<ShutdownNormsValueDTO>) records.get("data");
			
			AOPMessageVM aopMessageVM = new AOPMessageVM();
			if (failedRecords != null && failedRecords.size() > 0) {
				byte[] fileByteArray = null;
				if (vertical.getName().equalsIgnoreCase("PE") || vertical.getName().equalsIgnoreCase("PP")
						|| vertical.getName().equalsIgnoreCase("PET") ||
					 vertical.getName().equalsIgnoreCase("ELASTOMER") || pvc) {
					fileByteArray = exportShutdownNorms(
							year,
							plantFKId,
							true,
							failedRecords,
							allGrade);

				}
				String base64File = Base64.getEncoder().encodeToString(fileByteArray);
				aopMessageVM.setData(base64File);
				aopMessageVM.setCode(400);
				aopMessageVM.setMessage("Partial data has been saved");
			} else {
				// aopMessageVM.setData();
				aopMessageVM.setCode(200);
				aopMessageVM.setMessage("All data has been saved");
			}
			return aopMessageVM;
			// return ResponseEntity.ok(data);
		} catch (Exception e) {
			e.printStackTrace();
			// return ResponseEntity.internalServerError().build();
		}
		return null;
	}
	
	public List<ShutdownNormsValueDTO> readShutdownConsumption(InputStream inputStream, UUID plantFKId, String year) {
	    List<ShutdownNormsValueDTO> configList = new ArrayList<>();
	    Plants plant = plantsRepository.findById(plantFKId).get();
		Sites site = siteRepository.findById(plant.getSiteFkId()).get();
		Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
		
	    Map<String, String> gradeMap = getGradeNameIdMap(year, plantFKId);
		Map<String, String> gradeDisplayNameMap = getGradeDisplayNameIdMap(year, plantFKId);
	    Set<Integer> activeMonths = new HashSet<>();
	    try (Workbook workbook = new XSSFWorkbook(inputStream)) {
	    	for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
	            Sheet sheet = workbook.getSheetAt(i);
	            if (sheet == null) {
	                continue;
	            }
	            String sheetName = sheet.getSheetName();
	            String gradeId = gradeMap.get(Utility.sanitizeSheetName(sheetName));
				// if gradeId is not found by name, then try to get it by displayName
				if(gradeId == null) {
					gradeId = gradeDisplayNameMap.get(Utility.sanitizeSheetName(sheetName));
				}
	            List<Integer> shutdown = plantService.getShutdownMonths(plantFKId, "Shutdown",year,gradeId);
                List<Integer> slowdown = slowdownNormsService.getSlowdownMonthsImport(plantFKId, "Slowdown",year);
                if (shutdown != null) activeMonths.addAll(shutdown);
                if (slowdown != null) activeMonths.addAll(slowdown);
	    	}

			if(vertical.getName().equalsIgnoreCase("Elastomer") && site.getName().equalsIgnoreCase("JMD")) { 
         
				 activeMonths.addAll(Arrays.asList(1,2,3,4,5,6,7,8,9,10,11,12));

			}
	        
	        for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
	            Sheet sheet = workbook.getSheetAt(i);
	            if (sheet == null) {
	                continue;
	            }
	            String sheetName = sheet.getSheetName();
	            String gradeId = gradeMap.get(Utility.sanitizeSheetName(sheetName));
				if(gradeId == null) {
					gradeId = gradeDisplayNameMap.get(Utility.sanitizeSheetName(sheetName));
				}
	            Iterator<Row> rowIterator = sheet.iterator();
	            if (rowIterator.hasNext()) {
	                rowIterator.next(); 
	            }
	            while (rowIterator.hasNext()) {
	                Row row = rowIterator.next();
	                if (row.getPhysicalNumberOfCells() == 0) {
	                    continue; 
	                }
	                ShutdownNormsValueDTO dto = new ShutdownNormsValueDTO();
	                try {
	                    dto.setNormParameterTypeDisplayName(getStringCellValue(row.getCell(0), dto));
	                    dto.setProductName(getStringCellValue(row.getCell(1), dto));
	                    dto.setUOM(getStringCellValue(row.getCell(2), dto));
	                    dto.setFinancialYear(year);
	                    dto.setPlantFkId(plantFKId.toString());
	                    if (activeMonths.contains(4)) dto.setApril(getNumericCellValue(row.getCell(3), dto));
	                    if (activeMonths.contains(5)) dto.setMay(getNumericCellValue(row.getCell(4), dto));
	                    if (activeMonths.contains(6)) dto.setJune(getNumericCellValue(row.getCell(5), dto));
	                    if (activeMonths.contains(7)) dto.setJuly(getNumericCellValue(row.getCell(6), dto));
	                    if (activeMonths.contains(8)) dto.setAugust(getNumericCellValue(row.getCell(7), dto));
	                    if (activeMonths.contains(9)) dto.setSeptember(getNumericCellValue(row.getCell(8), dto));
	                    if (activeMonths.contains(10)) dto.setOctober(getNumericCellValue(row.getCell(9), dto));
	                    if (activeMonths.contains(11)) dto.setNovember(getNumericCellValue(row.getCell(10), dto));
	                    if (activeMonths.contains(12)) dto.setDecember(getNumericCellValue(row.getCell(11), dto));
	                    if (activeMonths.contains(1)) dto.setJanuary(getNumericCellValue(row.getCell(12), dto));
	                    if (activeMonths.contains(2)) dto.setFebruary(getNumericCellValue(row.getCell(13), dto));
	                    if (activeMonths.contains(3)) dto.setMarch(getNumericCellValue(row.getCell(14), dto));
	                    dto.setRemarks(getStringCellValue(row.getCell(15), dto));
	                    dto.setId(getStringCellValue(row.getCell(16), dto)); 
	                    dto.setMaterialFkId(getStringCellValue(row.getCell(17), dto));
	                    dto.setSiteFkId(site.getId().toString());
	                    dto.setVerticalFkId(vertical.getId().toString());
	                    dto.setGradeFkId(gradeId);

	                } catch (Exception e) {
	                    e.printStackTrace();
	                    dto.setErrDescription(e.getMessage());
	                    dto.setSaveStatus("Failed");
	                }
	                configList.add(dto);
	            }
	        } 

	    } catch (Exception e) {
	        e.printStackTrace();
	    }

	    return configList;
	}
	
	private Map<String, String> getGradeNameIdMap(String year, UUID plantFKId) {
	    AOPMessageVM gradesVM = getUniqueGrades(year, plantFKId.toString());
	    List<Map<String, String>> gradeInfoList = extractGradeInfo(gradesVM); // The method you modified earlier

	    Map<String, String> nameIdMap = new HashMap<>();
	    for (Map<String, String> info : gradeInfoList) {
			String sanitizedName = Utility.sanitizeSheetName(info.get("name"));
	        nameIdMap.put(sanitizedName, info.get("gradeId"));
	    }
	    return nameIdMap;
	}

	private Map<String, String> getGradeDisplayNameIdMap(String year, UUID plantFKId) {
	    AOPMessageVM gradesVM = getUniqueGrades(year, plantFKId.toString());
	    List<Map<String, String>> gradeInfoList = extractGradeInfo(gradesVM); // The method you modified earlier

	    Map<String, String> nameIdMap = new HashMap<>();
	    for (Map<String, String> info : gradeInfoList) {
			String sanitizedName = Utility.sanitizeSheetName(info.get("displayName"));
	        nameIdMap.put(sanitizedName, info.get("gradeId"));
	    }
	    return nameIdMap;
	}
	
	public List<Map<String, String>> extractGradeInfo(AOPMessageVM grades) {
	    List<Map<String, String>> gradeInfoList = new ArrayList<>();

	    Object data = grades.getData();

	    if (data instanceof List) {
	        try {
	            @SuppressWarnings("unchecked")
	            List<Map<String, Object>> gradeList = (List<Map<String, Object>>) data;
	            
	            for (Map<String, Object> gradeMap : gradeList) {
	                Object gradeIdObj = gradeMap.get("gradeId");
					Object displayNameObj = gradeMap.get("displayName");
					Object nameObj = gradeMap.get("name");

					if (gradeIdObj != null && displayNameObj != null && nameObj != null) {
						Map<String, String> infoMap = new HashMap<>();
						infoMap.put("gradeId", gradeIdObj.toString());
						infoMap.put("displayName", displayNameObj.toString());
						infoMap.put("name", nameObj.toString());
						gradeInfoList.add(infoMap);
					}
				}
	        } catch (ClassCastException e) {
	            System.err.println("Error casting data to List<Map<String, Object>>: " + e.getMessage());
	        }
	    }

	    return gradeInfoList;
	}
	
	private static String getStringCellValue(Cell cell, ShutdownNormsValueDTO dto) {
	    try {
	        if (cell == null) return null;
	        
	        cell.setCellType(CellType.STRING);
	        String value = cell.getStringCellValue().trim();
	        return value.isEmpty() ? null : value;
	        
	    } catch (Exception e) {
	        dto.setSaveStatus("Failed");
	        dto.setErrDescription("Please enter correct values");
	        e.printStackTrace();
	    }
	    return null;
	}
	private static Double getNumericCellValue(Cell cell, ShutdownNormsValueDTO dto) {
	    if (cell == null || cell.getCellType() == CellType.BLANK) {
	        return null;
	    }

	    if (cell.getCellType() == CellType.NUMERIC) {
	        return cell.getNumericCellValue();
	    } 
	    
	    if (cell.getCellType() == CellType.STRING) {
	        String cellValue = cell.getStringCellValue().trim();
	        if (cellValue.isEmpty()) {
	            return null; 
	        }

	        try {
	            return Double.parseDouble(cellValue);
	        } catch (NumberFormatException e) {
	            dto.setSaveStatus("Failed");
	            dto.setErrDescription("Please enter numeric values");
	        }
	    }
	    
	    if (cell.getCellType() == CellType.FORMULA) {
	        try {
	            return cell.getNumericCellValue();
	        } catch (Exception e) {
	            return null;
	        }
	    }

	    return null;
	}

	
	@Override
	public AOPMessageVM saveShutDownNorms(String plantId,List<ShutdownNormsValueDTO> shutdownNormsValueDTOList) {
		Plants plant = plantsRepository.findById(UUID.fromString(plantId)).get();
		
		Map<String,Object> map=null;
		Sites site = siteRepository.findById(plant.getSiteFkId()).get();
		Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
		boolean pvc = vertical.getName().equalsIgnoreCase("PVC") && (site.getName().equalsIgnoreCase("VMD") || site.getName().equalsIgnoreCase("DMD") || site.getName().equalsIgnoreCase("HMD"));
		boolean sbr=vertical.getName().equalsIgnoreCase("Elastomer") && site.getName().equalsIgnoreCase("HMD") && plant.getName().equalsIgnoreCase("SBR"); 
		boolean hiir=vertical.getName().equalsIgnoreCase("Elastomer") && site.getName().equalsIgnoreCase("JMD") && plant.getName().equalsIgnoreCase("HIIR"); 
		if(vertical.getName().equalsIgnoreCase("PP") || vertical.getName().equalsIgnoreCase("PE") || vertical.getName().equalsIgnoreCase("PET") || pvc || hiir || sbr) {
			 map=	savePPShutdownNormsData(shutdownNormsValueDTOList);
		}else {
			 map= saveShutdownNormsData(shutdownNormsValueDTOList);
		}
		AOPMessageVM aopMessageVM = new AOPMessageVM();
		aopMessageVM.setCode(200);
		aopMessageVM.setData(map);
		aopMessageVM.setMessage("data updated successfully");
		return aopMessageVM;
	}

	// ref: saveShutDownNorms  | removed if else condition.
	@Override
	public AOPMessageVM saveShutDownNormsGradeWiseData(String plantId, List<ShutdownNormsValueDTO> shutdownNormsValueDTOList) {
		Plants plant = plantsRepository.findById(UUID.fromString(plantId)).get();
		
		Map<String,Object> map=null;
		Sites site = siteRepository.findById(plant.getSiteFkId()).get();

		map = savePPShutdownNormsData(shutdownNormsValueDTOList);
	
		AOPMessageVM aopMessageVM = new AOPMessageVM();
		aopMessageVM.setCode(200);
		aopMessageVM.setData(map);
		aopMessageVM.setMessage("data updated successfully");
		return aopMessageVM;
	}

	
	public Map<String, Object> saveShutdownNormsData(List<ShutdownNormsValueDTO> shutdownNormsValueDTOList) {
	    String year = null;
	    UUID plantId = null;
	    List<ShutdownNormsValue> shutdownNormsValueList = new ArrayList<>();
	    List<ShutdownNormsValueDTO> failedList = new ArrayList<>();

		// intialise plant Id 
		plantId = UUID.fromString(shutdownNormsValueDTOList.get(0).getPlantFkId());
		
		Plants plant = plantsRepository.findById(plantId).get();
		Sites site = siteRepository.findById(plant.getSiteFkId()).get();
		Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();

		boolean filament = vertical.getName().equalsIgnoreCase("Filament");
		boolean staple = vertical.getName().equalsIgnoreCase("Staple");
		boolean pyPet = vertical.getName().equalsIgnoreCase("PY-PET");
		boolean refineryUtility = vertical.getName().equalsIgnoreCase("RefineryUtility");
		
	
	    
	    try {
	        for (ShutdownNormsValueDTO dto : shutdownNormsValueDTOList) {

				UUID siteId = dto.getSiteFkId() != null ? UUID.fromString(dto.getSiteFkId()) : null;
				UUID verticalId = dto.getVerticalFkId() != null ? UUID.fromString(dto.getVerticalFkId()) : null;

	            if (dto.getSaveStatus() != null && dto.getSaveStatus().equalsIgnoreCase("Failed")) {
	                failedList.add(dto);
	                continue;
	            }

	            year = dto.getFinancialYear();
	            plantId = UUID.fromString(dto.getPlantFkId());
				UUID materialId = UUID.fromString(dto.getMaterialFkId());
				Optional<ShutdownNormsValue> existingEntity = shutdownNormsRepository.findByPlantFkIdAndMaterialFkIdAndFinancialYear(plantId, materialId, year);
	            ShutdownNormsValue shutdownNormsValue = null;

	            if (existingEntity.isPresent()) {
	                shutdownNormsValue = existingEntity.get();
					shutdownNormsValue.setModifiedOn(new Date());

					// remark validation
					boolean isRemarkValid = isRemarkValidForShutdownNorms(shutdownNormsValue, dto);
					if (!isRemarkValid) {
						dto.setSaveStatus("Failed");
						dto.setErrDescription("Please update remark");
						failedList.add(dto);
						continue;
					}
	            } else {
	              
	                  shutdownNormsValue = new ShutdownNormsValue();
					  shutdownNormsValue.setCreatedOn(new Date());
					  shutdownNormsValue.setFinancialYear(year);
					  if (dto.getSiteFkId() != null) shutdownNormsValue.setSiteFkId(UUID.fromString(dto.getSiteFkId()));
					  if (dto.getPlantFkId() != null) shutdownNormsValue.setPlantFkId(UUID.fromString(dto.getPlantFkId()));
					  if (dto.getVerticalFkId() != null) shutdownNormsValue.setVerticalFkId(UUID.fromString(dto.getVerticalFkId()));
					  if (dto.getMaterialFkId() != null) shutdownNormsValue.setMaterialFkId(UUID.fromString(dto.getMaterialFkId()));
					  if (dto.getNormParameterTypeId() != null) {
						  shutdownNormsValue.setNormParameterTypeFkId(UUID.fromString(dto.getNormParameterTypeId()));
	            }
			}
	            
	            try {
	                shutdownNormsValue.setApril(Optional.ofNullable(dto.getApril()).orElse(0.0));
	                shutdownNormsValue.setMay(Optional.ofNullable(dto.getMay()).orElse(0.0));
	                shutdownNormsValue.setJune(Optional.ofNullable(dto.getJune()).orElse(0.0));
	                shutdownNormsValue.setJuly(Optional.ofNullable(dto.getJuly()).orElse(0.0));
	                shutdownNormsValue.setAugust(Optional.ofNullable(dto.getAugust()).orElse(0.0));
	                shutdownNormsValue.setSeptember(Optional.ofNullable(dto.getSeptember()).orElse(0.0));
	                shutdownNormsValue.setOctober(Optional.ofNullable(dto.getOctober()).orElse(0.0));
	                shutdownNormsValue.setNovember(Optional.ofNullable(dto.getNovember()).orElse(0.0));
	                shutdownNormsValue.setDecember(Optional.ofNullable(dto.getDecember()).orElse(0.0));
	                shutdownNormsValue.setJanuary(Optional.ofNullable(dto.getJanuary()).orElse(0.0));
	                shutdownNormsValue.setFebruary(Optional.ofNullable(dto.getFebruary()).orElse(0.0));
	                shutdownNormsValue.setMarch(Optional.ofNullable(dto.getMarch()).orElse(0.0));
	            } catch (Exception e) {
	                dto.setSaveStatus("Failed");
	                dto.setErrDescription("Please enter numeric values");
	                failedList.add(dto);
	                continue;
	            }

				shutdownNormsValue.setRemarks(dto.getRemarks());
	            shutdownNormsValue.setMcuVersion("V1");
	            shutdownNormsValue.setUpdatedBy(Utility.getUserName());

				shutdownNormsRepository.save(shutdownNormsValue);
	        }

			if(refineryUtility) { 
				String dependentScreen = aopCalculationUtility.resolveDependentScreen("shutdown-norms", vertical.getName());
				aopCalculationUtility.enableCalculateButton(plantId.toString(), year, dependentScreen);
			}
			else {
	        List<ScreenMapping> screenMappingList = screenMappingRepository.findByDependentScreen("shutdown-norms");
	        for (ScreenMapping screenMapping : screenMappingList) {
	            AopCalculation aopCalculation = new AopCalculation();
	            aopCalculation.setAopYear(year);
	            aopCalculation.setIsChanged(true);
	            aopCalculation.setCalculationScreen(screenMapping.getCalculationScreen());
	            aopCalculation.setPlantId(plantId);
	            aopCalculation.setUpdatedScreen(screenMapping.getDependentScreen());
	            aopCalculationRepository.save(aopCalculation);
	        }
		}

			// sp call for filament and staple
			if(filament || staple || pyPet) { 
				String storedProcedure = vertical.getName() + "_" + site.getName() + "_CalculateTotalShutdownNorms";

				String callSql = "{call " + "[" + storedProcedure + "]" + "(?, ?)}";


				jdbcTemplate.update(callSql, plantId, year);
			}

	        Map<String, Object> map = new HashMap<>();
	        map.put("data", failedList);
	        return map;

	    } catch (Exception ex) {
	        ex.printStackTrace();
	        throw new RuntimeException("Failed to save data", ex);
	    }
	}

	private boolean isRemarkValidForShutdownNorms(ShutdownNormsValue existingEntity, ShutdownNormsValueDTO dto) {  

		boolean monthChanged = false;
		if (!Objects.equals(existingEntity.getApril(), Optional.ofNullable(dto.getApril()).orElse(0.0))) monthChanged = true;
		if (!Objects.equals(existingEntity.getMay(), Optional.ofNullable(dto.getMay()).orElse(0.0))) monthChanged = true;
		if (!Objects.equals(existingEntity.getJune(), Optional.ofNullable(dto.getJune()).orElse(0.0))) monthChanged = true;
		if (!Objects.equals(existingEntity.getJuly(), Optional.ofNullable(dto.getJuly()).orElse(0.0))) monthChanged = true;
		if (!Objects.equals(existingEntity.getAugust(), Optional.ofNullable(dto.getAugust()).orElse(0.0))) monthChanged = true;
		if (!Objects.equals(existingEntity.getSeptember(), Optional.ofNullable(dto.getSeptember()).orElse(0.0))) monthChanged = true;
		if (!Objects.equals(existingEntity.getOctober(), Optional.ofNullable(dto.getOctober()).orElse(0.0))) monthChanged = true;
		if (!Objects.equals(existingEntity.getNovember(), Optional.ofNullable(dto.getNovember()).orElse(0.0))) monthChanged = true;
		if (!Objects.equals(existingEntity.getDecember(), Optional.ofNullable(dto.getDecember()).orElse(0.0))) monthChanged = true;
		if (!Objects.equals(existingEntity.getJanuary(), Optional.ofNullable(dto.getJanuary()).orElse(0.0))) monthChanged = true;
		if (!Objects.equals(existingEntity.getFebruary(), Optional.ofNullable(dto.getFebruary()).orElse(0.0))) monthChanged = true;
		if (!Objects.equals(existingEntity.getMarch(), Optional.ofNullable(dto.getMarch()).orElse(0.0))) monthChanged = true;

		boolean remarkChanged = !Objects.equals(existingEntity.getRemarks(), dto.getRemarks());

		if (monthChanged && !remarkChanged) {
			return false; 
		}

		return true;
	}



	public Map<String, Object> saveShutdownNormsDataByMaterialId(List<ShutdownNormsValueDTO> shutdownNormsValueDTOList) {
	    String year = null;
	    UUID plantId = null;
	    List<ShutdownNormsValue> shutdownNormsValueList = new ArrayList<>();
	    List<ShutdownNormsValueDTO> failedList = new ArrayList<>();
	    
	    try {
	        for (ShutdownNormsValueDTO dto : shutdownNormsValueDTOList) {
	            if (dto.getSaveStatus() != null && dto.getSaveStatus().equalsIgnoreCase("Failed")) {
	                failedList.add(dto);
	                continue;
	            }

	            year = dto.getFinancialYear();
	            plantId = UUID.fromString(dto.getPlantFkId());
	            ShutdownNormsValue existingEntity = null;

	                UUID siteId = dto.getSiteFkId() != null ? UUID.fromString(dto.getSiteFkId()) : null;
	                UUID verticalId = dto.getVerticalFkId() != null ? UUID.fromString(dto.getVerticalFkId()) : null;
	                UUID materialId = dto.getMaterialFkId() != null ? UUID.fromString(dto.getMaterialFkId()) : null;
	                UUID foundId = shutdownNormsRepository.findIdByFilters(plantId, siteId, verticalId, materialId, year);
	                if (foundId != null) {
	                    existingEntity = shutdownNormsRepository.findById(foundId).orElse(null);
	                }
	            

	            if (existingEntity != null) {
	                boolean monthChanged = false;
	                if (!Objects.equals(Optional.ofNullable(existingEntity.getApril()).orElse(0.0), Optional.ofNullable(dto.getApril()).orElse(0.0))) monthChanged = true;
	                if (!Objects.equals(Optional.ofNullable(existingEntity.getMay()).orElse(0.0), Optional.ofNullable(dto.getMay()).orElse(0.0))) monthChanged = true;
	                if (!Objects.equals(Optional.ofNullable(existingEntity.getJune()).orElse(0.0), Optional.ofNullable(dto.getJune()).orElse(0.0))) monthChanged = true;
	                if (!Objects.equals(Optional.ofNullable(existingEntity.getJuly()).orElse(0.0), Optional.ofNullable(dto.getJuly()).orElse(0.0))) monthChanged = true;
	                if (!Objects.equals(Optional.ofNullable(existingEntity.getAugust()).orElse(0.0), Optional.ofNullable(dto.getAugust()).orElse(0.0))) monthChanged = true;
	                if (!Objects.equals(Optional.ofNullable(existingEntity.getSeptember()).orElse(0.0), Optional.ofNullable(dto.getSeptember()).orElse(0.0))) monthChanged = true;
	                if (!Objects.equals(Optional.ofNullable(existingEntity.getOctober()).orElse(0.0), Optional.ofNullable(dto.getOctober()).orElse(0.0))) monthChanged = true;
	                if (!Objects.equals(Optional.ofNullable(existingEntity.getNovember()).orElse(0.0), Optional.ofNullable(dto.getNovember()).orElse(0.0))) monthChanged = true;
	                if (!Objects.equals(Optional.ofNullable(existingEntity.getDecember()).orElse(0.0), Optional.ofNullable(dto.getDecember()).orElse(0.0))) monthChanged = true;
	                if (!Objects.equals(Optional.ofNullable(existingEntity.getJanuary()).orElse(0.0), Optional.ofNullable(dto.getJanuary()).orElse(0.0))) monthChanged = true;
	                if (!Objects.equals(Optional.ofNullable(existingEntity.getFebruary()).orElse(0.0), Optional.ofNullable(dto.getFebruary()).orElse(0.0))) monthChanged = true;
	                if (!Objects.equals(Optional.ofNullable(existingEntity.getMarch()).orElse(0.0), Optional.ofNullable(dto.getMarch()).orElse(0.0))) monthChanged = true;

	                boolean remarkChanged = !Objects.equals(existingEntity.getRemarks(), dto.getRemarks());

	                if (monthChanged && !remarkChanged) {
	                    dto.setSaveStatus("Failed");
	                    dto.setErrDescription("Please update remark");
	                    failedList.add(dto);
	                    continue; 
	                }
	            }

	            ShutdownNormsValue shutdownNormsValue = (existingEntity != null) ? existingEntity : new ShutdownNormsValue();
	            
	            try {
	                shutdownNormsValue.setApril(Optional.ofNullable(dto.getApril()).orElse(0.0));
	                shutdownNormsValue.setMay(Optional.ofNullable(dto.getMay()).orElse(0.0));
	                shutdownNormsValue.setJune(Optional.ofNullable(dto.getJune()).orElse(0.0));
	                shutdownNormsValue.setJuly(Optional.ofNullable(dto.getJuly()).orElse(0.0));
	                shutdownNormsValue.setAugust(Optional.ofNullable(dto.getAugust()).orElse(0.0));
	                shutdownNormsValue.setSeptember(Optional.ofNullable(dto.getSeptember()).orElse(0.0));
	                shutdownNormsValue.setOctober(Optional.ofNullable(dto.getOctober()).orElse(0.0));
	                shutdownNormsValue.setNovember(Optional.ofNullable(dto.getNovember()).orElse(0.0));
	                shutdownNormsValue.setDecember(Optional.ofNullable(dto.getDecember()).orElse(0.0));
	                shutdownNormsValue.setJanuary(Optional.ofNullable(dto.getJanuary()).orElse(0.0));
	                shutdownNormsValue.setFebruary(Optional.ofNullable(dto.getFebruary()).orElse(0.0));
	                shutdownNormsValue.setMarch(Optional.ofNullable(dto.getMarch()).orElse(0.0));
	            } catch (Exception e) {
	                dto.setSaveStatus("Failed");
	                dto.setErrDescription("Please enter numeric values");
	                failedList.add(dto);
	                continue;
	            }
	            if (existingEntity != null) {
	                shutdownNormsValue.setModifiedOn(new Date());
	            } else {
	                shutdownNormsValue.setCreatedOn(new Date());
	                if (dto.getSiteFkId() != null) shutdownNormsValue.setSiteFkId(UUID.fromString(dto.getSiteFkId()));
	                if (dto.getPlantFkId() != null) shutdownNormsValue.setPlantFkId(UUID.fromString(dto.getPlantFkId()));
	                if (dto.getVerticalFkId() != null) shutdownNormsValue.setVerticalFkId(UUID.fromString(dto.getVerticalFkId()));
	                if (dto.getMaterialFkId() != null) shutdownNormsValue.setMaterialFkId(UUID.fromString(dto.getMaterialFkId()));
	                if (dto.getNormParameterTypeId() != null) {
	                    shutdownNormsValue.setNormParameterTypeFkId(UUID.fromString(dto.getNormParameterTypeId()));
	                }
	            }

	            shutdownNormsValue.setFinancialYear(year);
	            shutdownNormsValue.setRemarks(dto.getRemarks());
	            shutdownNormsValue.setMcuVersion("V1");
	            shutdownNormsValue.setUpdatedBy(Utility.getUserName());

	            shutdownNormsValueList.add(shutdownNormsRepository.save(shutdownNormsValue));
	            System.out.println("Data Saved Successfully");
	        }

	        List<ScreenMapping> screenMappingList = screenMappingRepository.findByDependentScreen("shutdown-norms");
	        for (ScreenMapping screenMapping : screenMappingList) {
	            AopCalculation aopCalculation = new AopCalculation();
	            aopCalculation.setAopYear(year);
	            aopCalculation.setIsChanged(true);
	            aopCalculation.setCalculationScreen(screenMapping.getCalculationScreen());
	            aopCalculation.setPlantId(plantId);
	            aopCalculation.setUpdatedScreen(screenMapping.getDependentScreen());
	            aopCalculationRepository.save(aopCalculation);
	        }

	        Map<String, Object> map = new HashMap<>();
	        map.put("data", failedList);
	        return map;

	    } catch (Exception ex) {
	        ex.printStackTrace();
	        throw new RuntimeException("Failed to save data", ex);
	    }
	}
		
	
	public Map<String,Object> savePPShutdownNormsData(List<ShutdownNormsValueDTO> shutdownNormsValueDTOList) {
		
		String year=null;
		UUID plantId=null;
		UUID gradeId=null;
		List<ShutdownNormsValueDTO> failedList = new ArrayList<>();
		try {

			boolean hasAllGradeUpdated = false;
			boolean hasMonthChanged = false;

			for (ShutdownNormsValueDTO shutdownNormsValueDTO : shutdownNormsValueDTOList) {

				UUID recordGradeId = null;

				year=shutdownNormsValueDTO.getFinancialYear();
				plantId=UUID.fromString(shutdownNormsValueDTO.getPlantFkId());

		List<GradeShutdownNormsValue> gradeShutdownNormsValueList=new ArrayList<>();

				if (shutdownNormsValueDTO.getSaveStatus() != null
						&& shutdownNormsValueDTO.getSaveStatus().equalsIgnoreCase("Failed")) {
					failedList.add(shutdownNormsValueDTO);
					continue;
				}
				
				
				if (shutdownNormsValueDTO.getGradeFkId() != null && !shutdownNormsValueDTO.getGradeFkId().trim().isEmpty()) {
				    try {
				        gradeId = UUID.fromString(shutdownNormsValueDTO.getGradeFkId());
						recordGradeId = gradeId;
				    } catch (IllegalArgumentException e) {
				        // Handle case where the string is not a valid UUID format
				        shutdownNormsValueDTO.setSaveStatus("Failed");
				        shutdownNormsValueDTO.setErrDescription("Invalid Grade ID format");
				    }
				}
				

				UUID materialId = null;
				if (shutdownNormsValueDTO.getMaterialFkId() != null && !shutdownNormsValueDTO.getMaterialFkId().trim().isEmpty()) {
					materialId = UUID.fromString(shutdownNormsValueDTO.getMaterialFkId());
				}
				

				GradeShutdownNormsValue existingRecord = null;
				
					existingRecord = gradeShutdownNormsValueRepository.findByMaterialGradePlantAndYear(materialId,
							recordGradeId, plantId, shutdownNormsValueDTO.getFinancialYear());
				

				GradeShutdownNormsValue gradeShutdownNormsValue;

				if (existingRecord != null) {
					gradeShutdownNormsValue = existingRecord;
					gradeShutdownNormsValue.setModifiedOn(new Date());
					// remark validation
					boolean isRemarkValid = isRemarkValid(existingRecord, shutdownNormsValueDTO);
					 hasMonthChanged = hasMonthChanged(existingRecord, shutdownNormsValueDTO);
					if (!isRemarkValid) {
						shutdownNormsValueDTO.setSaveStatus("Failed");
						shutdownNormsValueDTO.setErrDescription("Please update remark");
						failedList.add(shutdownNormsValueDTO);
						continue;
					}
				} else {
					gradeShutdownNormsValue = new GradeShutdownNormsValue();
					gradeShutdownNormsValue.setCreatedOn(new Date());
					gradeShutdownNormsValue.setFinancialYear(shutdownNormsValueDTO.getFinancialYear());
					gradeShutdownNormsValue.setPlantFkId(UUID.fromString(shutdownNormsValueDTO.getPlantFkId()));

					if (recordGradeId != null) {
						gradeShutdownNormsValue.setGradeFkId(recordGradeId);
					}
					
					if (materialId != null) {
						gradeShutdownNormsValue.setMaterialFkId(materialId);
					}

					if (shutdownNormsValueDTO.getSiteFkId() != null) {
						gradeShutdownNormsValue.setSiteFkId(UUID.fromString(shutdownNormsValueDTO.getSiteFkId()));
					}
					
					if (shutdownNormsValueDTO.getVerticalFkId() != null) {
						gradeShutdownNormsValue.setVerticalFkId(UUID.fromString(shutdownNormsValueDTO.getVerticalFkId()));
					}

					if (shutdownNormsValueDTO.getNormParameterTypeId() != null) {
						gradeShutdownNormsValue
								.setNormParameterTypeFkId(UUID.fromString(shutdownNormsValueDTO.getNormParameterTypeId()));
					}
                    // change flag for SP call logic
					hasMonthChanged = true;
				}


				gradeShutdownNormsValue.setApril(Optional.ofNullable(shutdownNormsValueDTO.getApril()).orElse(0.0));
				gradeShutdownNormsValue.setMay(Optional.ofNullable(shutdownNormsValueDTO.getMay()).orElse(0.0));
				gradeShutdownNormsValue.setJune(Optional.ofNullable(shutdownNormsValueDTO.getJune()).orElse(0.0));
				gradeShutdownNormsValue.setJuly(Optional.ofNullable(shutdownNormsValueDTO.getJuly()).orElse(0.0));
				gradeShutdownNormsValue.setAugust(Optional.ofNullable(shutdownNormsValueDTO.getAugust()).orElse(0.0));

				gradeShutdownNormsValue.setSeptember(Optional.ofNullable(shutdownNormsValueDTO.getSeptember()).orElse(0.0));
				gradeShutdownNormsValue.setOctober(Optional.ofNullable(shutdownNormsValueDTO.getOctober()).orElse(0.0));
				gradeShutdownNormsValue.setNovember(Optional.ofNullable(shutdownNormsValueDTO.getNovember()).orElse(0.0));
				gradeShutdownNormsValue.setDecember(Optional.ofNullable(shutdownNormsValueDTO.getDecember()).orElse(0.0));
				gradeShutdownNormsValue.setJanuary(Optional.ofNullable(shutdownNormsValueDTO.getJanuary()).orElse(0.0));
				gradeShutdownNormsValue.setFebruary(Optional.ofNullable(shutdownNormsValueDTO.getFebruary()).orElse(0.0));
				gradeShutdownNormsValue.setMarch(Optional.ofNullable(shutdownNormsValueDTO.getMarch()).orElse(0.0));
				

			
				gradeShutdownNormsValue.setRemarks(shutdownNormsValueDTO.getRemarks());
				gradeShutdownNormsValue.setMcuVersion("V1");
				gradeShutdownNormsValue.setUpdatedBy(Utility.getUserName());
			
				gradeShutdownNormsValueList.add(gradeShutdownNormsValueRepository.save(gradeShutdownNormsValue));
                
				// check if any value is updated for All Grade
				String name=normParametersRepository.findNormParameterName(gradeId);
				if("All Grade".equalsIgnoreCase(name) && hasMonthChanged) {
					hasAllGradeUpdated=true;
				}
			}

			
			if(hasAllGradeUpdated) {
				Plants plant = plantsRepository.findById(plantId).get();
				// Sites site = siteRepository.findById(plant.getSiteFkId()).get();
				Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
				String verticalName = plantsRepository.findVerticalNameByPlantId(plantId);
				Sites site = siteRepository.findById(plant.getSiteFkId()).get();
				String procedureName=verticalName+"_"+site.getName()+"_DistributeShutdownGrades";
				distributeShutdownGrades( procedureName,  year,  plantId.toString());
			}

			List<ScreenMapping> screenMappingList= screenMappingRepository.findByDependentScreen("shutdown-norms");
			for(ScreenMapping screenMapping:screenMappingList) {
				AopCalculation aopCalculation=new AopCalculation();
				aopCalculation.setAopYear(year);
				aopCalculation.setIsChanged(true);
				aopCalculation.setCalculationScreen(screenMapping.getCalculationScreen());
				aopCalculation.setPlantId(plantId);
				aopCalculation.setUpdatedScreen(screenMapping.getDependentScreen());
				aopCalculationRepository.save(aopCalculation);
			}
			Map<String,Object> map=new HashMap<>();
			map.put("data", failedList);
			// TODO Auto-generated method stub
			return map;
		} catch (Exception ex) {
			throw new RuntimeException("Failed to save data", ex);
		}
	}

	private boolean isRemarkValid(GradeShutdownNormsValue existingValue,
        ShutdownNormsValueDTO newValue) {

    boolean monthChanged =
            !Objects.equals(existingValue.getApril(), Optional.ofNullable(newValue.getApril()).orElse(0.0))
            || !Objects.equals(existingValue.getMay(), Optional.ofNullable(newValue.getMay()).orElse(0.0))
            || !Objects.equals(existingValue.getJune(), Optional.ofNullable(newValue.getJune()).orElse(0.0))
            || !Objects.equals(existingValue.getJuly(), Optional.ofNullable(newValue.getJuly()).orElse(0.0))
            || !Objects.equals(existingValue.getAugust(), Optional.ofNullable(newValue.getAugust()).orElse(0.0))
            || !Objects.equals(existingValue.getSeptember(), Optional.ofNullable(newValue.getSeptember()).orElse(0.0))
            || !Objects.equals(existingValue.getOctober(), Optional.ofNullable(newValue.getOctober()).orElse(0.0))
            || !Objects.equals(existingValue.getNovember(), Optional.ofNullable(newValue.getNovember()).orElse(0.0))
            || !Objects.equals(existingValue.getDecember(), Optional.ofNullable(newValue.getDecember()).orElse(0.0))
            || !Objects.equals(existingValue.getJanuary(), Optional.ofNullable(newValue.getJanuary()).orElse(0.0))
            || !Objects.equals(existingValue.getFebruary(), Optional.ofNullable(newValue.getFebruary()).orElse(0.0))
            || !Objects.equals(existingValue.getMarch(), Optional.ofNullable(newValue.getMarch()).orElse(0.0));

    return !monthChanged || !Objects.equals(existingValue.getRemarks(), newValue.getRemarks());
}

private boolean hasMonthChanged(GradeShutdownNormsValue existingValue,
	ShutdownNormsValueDTO newValue) {

boolean monthChanged =
		!Objects.equals(existingValue.getApril(), Optional.ofNullable(newValue.getApril()).orElse(0.0))
		|| !Objects.equals(existingValue.getMay(), Optional.ofNullable(newValue.getMay()).orElse(0.0))
		|| !Objects.equals(existingValue.getJune(), Optional.ofNullable(newValue.getJune()).orElse(0.0))
		|| !Objects.equals(existingValue.getJuly(), Optional.ofNullable(newValue.getJuly()).orElse(0.0))
		|| !Objects.equals(existingValue.getAugust(), Optional.ofNullable(newValue.getAugust()).orElse(0.0))
		|| !Objects.equals(existingValue.getSeptember(), Optional.ofNullable(newValue.getSeptember()).orElse(0.0))
		|| !Objects.equals(existingValue.getOctober(), Optional.ofNullable(newValue.getOctober()).orElse(0.0))
		|| !Objects.equals(existingValue.getNovember(), Optional.ofNullable(newValue.getNovember()).orElse(0.0))
		|| !Objects.equals(existingValue.getDecember(), Optional.ofNullable(newValue.getDecember()).orElse(0.0))
		|| !Objects.equals(existingValue.getJanuary(), Optional.ofNullable(newValue.getJanuary()).orElse(0.0))
		|| !Objects.equals(existingValue.getFebruary(), Optional.ofNullable(newValue.getFebruary()).orElse(0.0))
		|| !Objects.equals(existingValue.getMarch(), Optional.ofNullable(newValue.getMarch()).orElse(0.0));

    return monthChanged;
}


	@Override
	@Transactional
	public AOPMessageVM getShutdownNormsSPData(String year, String plantId) {
		try {
			Plants plant = plantsRepository.findById(UUID.fromString(plantId)).get();
			Sites site = siteRepository.findById(plant.getSiteFkId()).get();
			Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
			String storedProcedure = vertical.getName() + "_"+site.getName()+"_CalculateShutdownNorms";
			Integer rowsAffected = getCalculatedShutdownNormsSP(storedProcedure, year, plant.getId().toString(),
					site.getId().toString(), vertical.getId().toString());
			
			
			aopCalculationRepository.deleteByPlantIdAndAopYearAndCalculationScreen(UUID.fromString(plantId), year,
					"shutdown-norms");
			AOPMessageVM aopMessageVM = new AOPMessageVM();
			aopMessageVM.setCode(200);
			aopMessageVM.setData(rowsAffected);
			aopMessageVM.setMessage("SP executed successfully");

			return aopMessageVM;
		} catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format for Plant ID", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}

	@Transactional
	public Integer getCalculatedShutdownNormsSP(String procedureName, String finYear, String plantId,
			String siteId, String verticalId) {
		try {
						

			String callSql = "{call " + procedureName + "(?, ?, ?, ?)}";

			try (Connection connection = dataSource.getConnection();
					CallableStatement stmt = connection.prepareCall(callSql)) {

				// Set parameters in the correct order
				stmt.setString(1, plantId); // @finYear
				stmt.setString(2, siteId.toString()); // @plantId
				stmt.setString(3, verticalId.toString()); // @verticalId
				stmt.setString(4, finYear); // @siteId

				// Execute the stored procedure
				int rowsAffected = stmt.executeUpdate();

				// Optional: commit if auto-commit is off
				if (!connection.getAutoCommit()) {
					connection.commit();
				}

				return rowsAffected;

			} catch (SQLException e) {
				e.printStackTrace();
				return 0;
			}


		} catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}
	
	@Transactional
	public Integer distributeShutdownGrades(String procedureName, String aopYear, String plantId
			) {
		try {
						

			String callSql = "{call " + procedureName + "(?, ?)}";

			try (Connection connection = dataSource.getConnection();
					CallableStatement stmt = connection.prepareCall(callSql)) {

				// Set parameters in the correct order
				stmt.setString(1, plantId); // @finYear
				
				stmt.setString(2, aopYear); // @siteId

				// Execute the stored procedure
				int rowsAffected = stmt.executeUpdate();

				// Optional: commit if auto-commit is off
				if (!connection.getAutoCommit()) {
					connection.commit();
				}

				return rowsAffected;

			} catch (SQLException e) {
				e.printStackTrace();
				return 0;
			}


		} catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}


	public List<Object[]> getShutdownNorms(String year, UUID plantId, String viewName,UUID gradeId) {
		try {
			String sql = "SELECT TOP (1000) [Id], [Site_FK_Id], [Plant_FK_Id], [Vertical_FK_Id], "
					+ "[Material_FK_Id], [April], [May], [June], [July], [August], [September], "
					+ "[October], [November], [December], [January], [February], [March], "
					+ "[FinancialYear], [Remarks], [CreatedOn], [ModifiedOn], [MCUVersion], "
					+ "[UpdatedBy], [NormParameterTypeId], [NormParameterTypeName], "
					+ "[NormParameterTypeDisplayName], [NormTypeDisplayOrder], [MaterialDisplayOrder], [UOM],[isEditable],[DisplayName] "
					+ "FROM " + viewName + " "
					+ "WHERE Plant_FK_Id = :plantId AND Grade_FK_Id = :gradeId AND (FinancialYear = :year OR FinancialYear IS NULL) "
					+ "ORDER BY NormTypeDisplayOrder";

			Query query = entityManager.createNativeQuery(sql);
			query.setParameter("plantId", plantId);
			query.setParameter("year", year);
			query.setParameter("gradeId", gradeId);

			return query.getResultList();
		} catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format for Plant ID", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}

	public List<Object[]> getShutdownNormsMEG(String year, UUID plantId, String viewName, String gradeId) {
		try {
			String sql = "SELECT TOP (1000) [Id], [Site_FK_Id], [Plant_FK_Id], [Vertical_FK_Id], "
					+ "[Material_FK_Id], [April], [May], [June], [July], [August], [September], "
					+ "[October], [November], [December], [January], [February], [March], "
					+ "[FinancialYear], [Remarks], [CreatedOn], [ModifiedOn], [MCUVersion], "
					+ "[UpdatedBy], [NormParameterTypeId], [NormParameterTypeName], "
					+ "[NormParameterTypeDisplayName], [NormTypeDisplayOrder], [MaterialDisplayOrder], [UOM],[isEditable],[DisplayName] "
					+ "FROM " + viewName + " "
					+ "WHERE Plant_FK_Id = :plantId AND (FinancialYear = :year OR FinancialYear IS NULL) " 
					+ "AND Grade_FK_Id = :gradeId "
					+ "ORDER BY NormTypeDisplayOrder,MaterialDisplayOrder";

			Query query = entityManager.createNativeQuery(sql);
			query.setParameter("plantId", plantId);
			query.setParameter("year", year);
			query.setParameter("gradeId", gradeId);

			return query.getResultList();
		} catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format for Plant ID", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}

	@Override
	public AOPMessageVM getUniqueGrades(String year, String plantId) {
		AOPMessageVM aopMessageVM = new AOPMessageVM();
		try {
			Plants plant = plantsRepository.findById(UUID.fromString(plantId)).get();
			// Sites site = siteRepository.findById(plant.getSiteFkId()).get();
			Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
			String viewName="vwScrn"+vertical.getName()+"ShutdownGrade";
			List<Object[]> grades=fetchUniqueGradeFkIds(viewName,UUID.fromString(plantId),year);
			List<Map<String, Object>> listOfMaps = new ArrayList<>();
			
			for (Object[] grade : grades) {
			    Map<String, Object> singleEntryMap = new HashMap<>();
			    singleEntryMap.put("gradeId", grade[0] != null ? grade[0].toString() : null);
			    singleEntryMap.put("displayName", grade[2] != null ? grade[2].toString() : null);
				singleEntryMap.put("name", grade[1] != null ? grade[1].toString() : null);
			    listOfMaps.add(singleEntryMap);
			}
			
			aopMessageVM.setCode(200);
			aopMessageVM.setData(listOfMaps);
			aopMessageVM.setMessage("Data fetched successfully");
		}catch(Exception e) {
			e.printStackTrace();
		}
		
		// TODO Auto-generated method stub
		return aopMessageVM;
	}
	
	 public List<Object[]> fetchUniqueGradeFkIds(String viewName, UUID plantId, String year) {
	        // Build SQL with safe view injection (ensure viewName is validated)
	        String sql = "SELECT * FROM " + viewName +
	                     " WHERE Plant_FK_Id = :plantId AND aopYear = :year order by DisplayOrder";

	        Query query = entityManager.createNativeQuery(sql);
	        query.setParameter("plantId", plantId);
	        query.setParameter("year", year);

	        @SuppressWarnings("unchecked")
	        List<Object[]> results = query.getResultList();
	        return results;
	    }




	@Override
	public AOPMessageVM getShutConsumptionData(String year, String plantId, String gradeId) {
		AOPMessageVM aopMessageVM = new AOPMessageVM();
		List<ShutdownConsumptionDTO> shutdownConsumptionDTOs=new ArrayList<ShutdownConsumptionDTO>();
		try {
			List<Object[]> obj=getShutdownHistoryData(plantId,year);
			for(Object[] row:obj) {
				ShutdownConsumptionDTO shutdownConsumptionDTO= new ShutdownConsumptionDTO();
				shutdownConsumptionDTO.setMaterial(row[0] != null ? row[0].toString() : null);
				shutdownConsumptionDTO.setUom(row[1] != null ? row[1].toString() : null);
				shutdownConsumptionDTO.setApril(row[2] != null ? Double.parseDouble(row[2].toString()) : 0.0);
				shutdownConsumptionDTO.setMay(row[3] != null ? Double.parseDouble(row[3].toString()) : 0.0);
				shutdownConsumptionDTO.setJune(row[4] != null ? Double.parseDouble(row[4].toString()) : 0.0);
				shutdownConsumptionDTO.setJuly(row[5] != null ? Double.parseDouble(row[5].toString()) : 0.0);
				shutdownConsumptionDTO.setAugust(row[6] != null ? Double.parseDouble(row[6].toString()) : 0.0);
				shutdownConsumptionDTO.setSeptember(row[7] != null ? Double.parseDouble(row[7].toString()) : 0.0);
				shutdownConsumptionDTO.setOctober(row[8] != null ? Double.parseDouble(row[8].toString()) : 0.0);
				shutdownConsumptionDTO.setNovember(row[9] != null ? Double.parseDouble(row[9].toString()) : 0.0);
				shutdownConsumptionDTO.setDecember(row[10] != null ? Double.parseDouble(row[10].toString()) : 0.0);
				shutdownConsumptionDTO.setJanuary(row[11] != null ? Double.parseDouble(row[11].toString()) : 0.0);
				shutdownConsumptionDTO.setFebruary(row[12] != null ? Double.parseDouble(row[12].toString()) : 0.0);
				shutdownConsumptionDTO.setMarch(row[13] != null ? Double.parseDouble(row[13].toString()) : 0.0);
				shutdownConsumptionDTOs.add(shutdownConsumptionDTO);
			}
		}catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format for Plant ID", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
		aopMessageVM.setCode(200);
		aopMessageVM.setData(shutdownConsumptionDTOs);
		aopMessageVM.setMessage("Data fetched successfully");
		// TODO Auto-generated method stub
		return aopMessageVM;
	}
	
	public List<Object[]> getShutdownHistoryData(String plantId, String aopYear) {
		try {
			String verticalName = plantsRepository.findVerticalNameByPlantId(UUID.fromString(plantId));
			Plants plant = plantsRepository.findById(UUID.fromString(plantId)).get();
			Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
			Sites site = siteRepository.findById(plant.getSiteFkId()).get();
			 String storedProcedure = verticalName + "_" + site.getName() + "_ShutdownConsumtion";
			
			String sql = "EXEC " + storedProcedure
					+ " @plantId = :plantId, @aopYear = :aopYear";

			Query query = entityManager.createNativeQuery(sql);

			query.setParameter("plantId", plantId);
			query.setParameter("aopYear", aopYear);

			return query.getResultList();
		} catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format ", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}
	
	public List<Object[]> getShutdownConsumptionData(String plantId, String aopYear,String storedProcedure) {
		try {
			
			String sql = "EXEC " + "[" + storedProcedure + "]"
					+ " @plantId = :plantId, @FinYear = :aopYear";

			Query query = entityManager.createNativeQuery(sql);

			query.setParameter("plantId", plantId);
			query.setParameter("aopYear", aopYear);

			return query.getResultList();
		} catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format ", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}

	public List<Object[]> getShutdownNormsGradeWiseDataFromSP(String plantId, String aopYear, String gradeId, String storedProcedure) {
		try {
			
			String sql = "EXEC " + "[" + storedProcedure + "]"
					+ " @plantId = :plantId, @FinYear = :aopYear, @GradeId = :gradeId";

			Query query = entityManager.createNativeQuery(sql);

			query.setParameter("plantId", plantId);
			query.setParameter("aopYear", aopYear);
			query.setParameter("gradeId", gradeId);

			return query.getResultList();
		} catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format ", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}
	
	public List<Object[]> getShutdownConsumptionData(String plantId, String aopYear) {
		try {
			String verticalName = plantsRepository.findVerticalNameByPlantId(UUID.fromString(plantId));
			Plants plant = plantsRepository.findById(UUID.fromString(plantId)).get();
			Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
			Sites site = siteRepository.findById(plant.getSiteFkId()).get();
			
			 String storedProcedure = verticalName + "_" + site.getName() + "_ShutdownConsumtion";
			
			String sql = "EXEC " + "[" + storedProcedure + "]"
					+ " @plantId = :plantId, @aopYear = :aopYear, @siteId = :siteId, @verticalId = :verticalId";

			Query query = entityManager.createNativeQuery(sql);

			query.setParameter("plantId", plantId);
			query.setParameter("aopYear", aopYear);
			query.setParameter("siteId", site.getId());
			query.setParameter("verticalId", vertical.getId());

			return query.getResultList();
		} catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format ", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}
	
	public AOPMessageVM getData(List<Object[]> obj,String plantId,String year){
		return getData(obj, plantId, year, false);
	}

	public AOPMessageVM getData(List<Object[]> obj,String plantId,String year, boolean isCrackerC2){
		List<ShutdownNormsValueDTO> shutdownNormsValueDTOs = new ArrayList<ShutdownNormsValueDTO>();
		for(Object[] row:obj) {
			ShutdownNormsValueDTO shutdownNormsValueDTO = new ShutdownNormsValueDTO();
			
			shutdownNormsValueDTO.setId(row[0] != null ? row[0].toString() : null);
			shutdownNormsValueDTO.setProductName(row[1] != null ? row[1].toString() : null);
			shutdownNormsValueDTO.setUOM(row[2] != null ? row[2].toString() : null);
			shutdownNormsValueDTO.setMaterialFkId(row[6] != null ? row[6].toString() : null);
			if (isCrackerC2) {
				shutdownNormsValueDTO.setApril(parseMonthValue(row[7]));
				shutdownNormsValueDTO.setMay(parseMonthValue(row[8]));
				shutdownNormsValueDTO.setJune(parseMonthValue(row[9]));
				shutdownNormsValueDTO.setJuly(parseMonthValue(row[10]));
				shutdownNormsValueDTO.setAugust(parseMonthValue(row[11]));
				shutdownNormsValueDTO.setSeptember(parseMonthValue(row[12]));
				shutdownNormsValueDTO.setOctober(parseMonthValue(row[13]));
				shutdownNormsValueDTO.setNovember(parseMonthValue(row[14]));
				shutdownNormsValueDTO.setDecember(parseMonthValue(row[15]));
				shutdownNormsValueDTO.setJanuary(parseMonthValue(row[16]));
				shutdownNormsValueDTO.setFebruary(parseMonthValue(row[17]));
				shutdownNormsValueDTO.setMarch(parseMonthValue(row[18]));
			} else {
				shutdownNormsValueDTO.setApril(row[7] != null ? Double.parseDouble(row[7].toString()) : 0.0);
				shutdownNormsValueDTO.setMay(row[8] != null ? Double.parseDouble(row[8].toString()) : 0.0);
				shutdownNormsValueDTO.setJune(row[9] != null ? Double.parseDouble(row[9].toString()) : 0.0);
				shutdownNormsValueDTO.setJuly(row[10] != null ? Double.parseDouble(row[10].toString()) : 0.0);
				shutdownNormsValueDTO.setAugust(row[11] != null ? Double.parseDouble(row[11].toString()) : 0.0);
				shutdownNormsValueDTO.setSeptember(row[12] != null ? Double.parseDouble(row[12].toString()) : 0.0);
				shutdownNormsValueDTO.setOctober(row[13] != null ? Double.parseDouble(row[13].toString()) : 0.0);
				shutdownNormsValueDTO.setNovember(row[14] != null ? Double.parseDouble(row[14].toString()) : 0.0);
				shutdownNormsValueDTO.setDecember(row[15] != null ? Double.parseDouble(row[15].toString()) : 0.0);
				shutdownNormsValueDTO.setJanuary(row[16] != null ? Double.parseDouble(row[16].toString()) : 0.0);
				shutdownNormsValueDTO.setFebruary(row[17] != null ? Double.parseDouble(row[17].toString()) : 0.0);
				shutdownNormsValueDTO.setMarch(row[18] != null ? Double.parseDouble(row[18].toString()) : 0.0);
			}
			shutdownNormsValueDTO.setRemarks(row[20] != null ? row[20].toString() : null);
			shutdownNormsValueDTO.setNormParameterTypeDisplayName(row[21] != null ? row[21].toString() : null);
			shutdownNormsValueDTO.setSapCode(row[22] != null ? row[22].toString() : null);
			shutdownNormsValueDTOs.add(shutdownNormsValueDTO);
		}
		Map<String, Object> map = new HashMap<>();

		List<AopCalculation> aopCalculation = aopCalculationRepository
				.findByPlantIdAndAopYearAndCalculationScreen(UUID.fromString(plantId), year, "shutdown-norms");
		map.put("mcuNormsValueDTOList", shutdownNormsValueDTOs);
		map.put("aopCalculation", aopCalculation);
		
		AOPMessageVM aopMessageVM = new AOPMessageVM();
		aopMessageVM.setCode(200);
		aopMessageVM.setData(map);
		aopMessageVM.setMessage("Data fetched successfully");

		return aopMessageVM;
	}

	private Double parseMonthValue(Object val) {
		if (val == null) {
			return null;
		}
		String s = val.toString().trim();
		if (s.isEmpty()) {
			return null;
		}
		try {
			return Double.parseDouble(s);
		} catch (NumberFormatException e) {
			return null;
		}
	}

	public AOPMessageVM getShutdownGradeData(List<Object[]> obj,String plantId,String year,String gradeId){
		List<ShutdownNormsValueDTO> shutdownNormsValueDTOList = new ArrayList<>();
		for (Object[] row : obj) {
			ShutdownNormsValueDTO shutdownNormsValueDTO = new ShutdownNormsValueDTO();
			if(row[5].toString()!=null && gradeId.equalsIgnoreCase(row[5].toString())) {
				shutdownNormsValueDTO.setId(row[0] != null ? row[0].toString() : null);
				shutdownNormsValueDTO.setSiteFkId(row[1] != null ? row[1].toString() : null);
				shutdownNormsValueDTO.setPlantFkId(row[2] != null ? row[2].toString() : null);
				shutdownNormsValueDTO.setVerticalFkId(row[3] != null ? row[3].toString() : null);
				shutdownNormsValueDTO.setMaterialFkId(row[4] != null ? row[4].toString() : null);
				shutdownNormsValueDTO.setGradeFkId(row[5] != null ? row[5].toString() : null);
				shutdownNormsValueDTO.setApril(row[6] != null ? Double.parseDouble(row[6].toString()) : 0.0);
				shutdownNormsValueDTO.setMay(row[7] != null ? Double.parseDouble(row[7].toString()) : 0.0);
				shutdownNormsValueDTO.setJune(row[8] != null ? Double.parseDouble(row[8].toString()) : 0.0);
				shutdownNormsValueDTO.setJuly(row[9] != null ? Double.parseDouble(row[9].toString()) : 0.0);
				shutdownNormsValueDTO.setAugust(row[10] != null ? Double.parseDouble(row[10].toString()) : 0.0);
				shutdownNormsValueDTO.setSeptember(row[11] != null ? Double.parseDouble(row[11].toString()) : 0.0);
				shutdownNormsValueDTO.setOctober(row[12] != null ? Double.parseDouble(row[12].toString()) : 0.0);
				shutdownNormsValueDTO.setNovember(row[13] != null ? Double.parseDouble(row[13].toString()) : 0.0);
				shutdownNormsValueDTO.setDecember(row[14] != null ? Double.parseDouble(row[14].toString()) : 0.0);
				shutdownNormsValueDTO.setJanuary(row[15] != null ? Double.parseDouble(row[15].toString()) : 0.0);
				shutdownNormsValueDTO.setFebruary(row[16] != null ? Double.parseDouble(row[16].toString()) : 0.0);
				shutdownNormsValueDTO.setMarch(row[17] != null ? Double.parseDouble(row[17].toString()) : 0.0);

				shutdownNormsValueDTO.setFinancialYear(row[18] != null ? row[18].toString() : null);
				shutdownNormsValueDTO.setRemarks(row[19] != null ? row[19].toString() : " ");
				shutdownNormsValueDTO.setCreatedOn(row[20] != null ? (Date) row[20] : null);
				shutdownNormsValueDTO.setModifiedOn(row[21] != null ? (Date) row[21] : null);
				shutdownNormsValueDTO.setMcuVersion(row[22] != null ? row[22].toString() : null);
				shutdownNormsValueDTO.setUpdatedBy(row[23] != null ? row[23].toString() : null);
				shutdownNormsValueDTO.setNormParameterTypeId(row[24] != null ? row[24].toString() : null);
				shutdownNormsValueDTO.setNormParameterTypeName(row[25] != null ? row[25].toString() : null);
				shutdownNormsValueDTO.setNormParameterTypeDisplayName(row[26] != null ? row[26].toString() : null);
				shutdownNormsValueDTO.setMaterialDisplayOrder(row[28] != null ? Integer.parseInt(row[28].toString()) : null);
				shutdownNormsValueDTO.setUOM(row[29] != null ? row[29].toString() : null);
				shutdownNormsValueDTO.setIsEditable(row[30] != null ? Boolean.valueOf(row[30].toString()) : null);
				shutdownNormsValueDTO.setProductName(row[31] != null ? row[31].toString() : null);
				shutdownNormsValueDTOList.add(shutdownNormsValueDTO);

			}
		}
		Map<String, Object> map = new HashMap<>();

		List<AopCalculation> aopCalculation = aopCalculationRepository
				.findByPlantIdAndAopYearAndCalculationScreen(UUID.fromString(plantId), year, "shutdown-norms");
		map.put("mcuNormsValueDTOList", shutdownNormsValueDTOList);
		map.put("aopCalculation", aopCalculation);
		
		AOPMessageVM aopMessageVM = new AOPMessageVM();
		aopMessageVM.setCode(200);
		aopMessageVM.setData(map);
		aopMessageVM.setMessage("Data fetched successfully");

		return aopMessageVM;
	}

	public AOPMessageVM getBMDGradeWiseData(List<Object[]> obj,String plantId,String year,String gradeId){
		List<ShutdownNormsValueDTO> shutdownNormsValueDTOList = new ArrayList<>();
		for (Object[] row : obj) {
			ShutdownNormsValueDTO shutdownNormsValueDTO = new ShutdownNormsValueDTO();
		
				shutdownNormsValueDTO.setId(row[0] != null ? row[0].toString() : null);
				shutdownNormsValueDTO.setSiteFkId(row[1] != null ? row[1].toString() : null);
				shutdownNormsValueDTO.setPlantFkId(row[2] != null ? row[2].toString() : null);
				shutdownNormsValueDTO.setVerticalFkId(row[3] != null ? row[3].toString() : null);
				shutdownNormsValueDTO.setMaterialFkId(row[4] != null ? row[4].toString() : null);
				shutdownNormsValueDTO.setGradeFkId(row[5] != null ? row[5].toString() : null);
				shutdownNormsValueDTO.setApril(row[6] != null ? Double.parseDouble(row[6].toString()) : 0.0);
				shutdownNormsValueDTO.setMay(row[7] != null ? Double.parseDouble(row[7].toString()) : 0.0);
				shutdownNormsValueDTO.setJune(row[8] != null ? Double.parseDouble(row[8].toString()) : 0.0);
				shutdownNormsValueDTO.setJuly(row[9] != null ? Double.parseDouble(row[9].toString()) : 0.0);
				shutdownNormsValueDTO.setAugust(row[10] != null ? Double.parseDouble(row[10].toString()) : 0.0);
				shutdownNormsValueDTO.setSeptember(row[11] != null ? Double.parseDouble(row[11].toString()) : 0.0);
				shutdownNormsValueDTO.setOctober(row[12] != null ? Double.parseDouble(row[12].toString()) : 0.0);
				shutdownNormsValueDTO.setNovember(row[13] != null ? Double.parseDouble(row[13].toString()) : 0.0);
				shutdownNormsValueDTO.setDecember(row[14] != null ? Double.parseDouble(row[14].toString()) : 0.0);
				shutdownNormsValueDTO.setJanuary(row[15] != null ? Double.parseDouble(row[15].toString()) : 0.0);
				shutdownNormsValueDTO.setFebruary(row[16] != null ? Double.parseDouble(row[16].toString()) : 0.0);
				shutdownNormsValueDTO.setMarch(row[17] != null ? Double.parseDouble(row[17].toString()) : 0.0);

				shutdownNormsValueDTO.setFinancialYear(row[18] != null ? row[18].toString() : null);
				shutdownNormsValueDTO.setRemarks(row[19] != null ? row[19].toString() : " ");
				shutdownNormsValueDTO.setCreatedOn(row[20] != null ? (Date) row[20] : null);
				shutdownNormsValueDTO.setModifiedOn(row[21] != null ? (Date) row[21] : null);
				shutdownNormsValueDTO.setMcuVersion(row[22] != null ? row[22].toString() : null);
				shutdownNormsValueDTO.setUpdatedBy(row[23] != null ? row[23].toString() : null);
				shutdownNormsValueDTO.setNormParameterTypeId(row[24] != null ? row[24].toString() : null);
				shutdownNormsValueDTO.setNormParameterTypeName(row[25] != null ? row[25].toString() : null);
				shutdownNormsValueDTO.setNormParameterTypeDisplayName(row[26] != null ? row[26].toString() : null);
				shutdownNormsValueDTO.setMaterialDisplayOrder(row[28] != null ? Integer.parseInt(row[28].toString()) : null);
				shutdownNormsValueDTO.setUOM(row[29] != null ? row[29].toString() : null);
				shutdownNormsValueDTO.setIsEditable(row[30] != null ? Boolean.valueOf(row[30].toString()) : null);
				shutdownNormsValueDTO.setProductName(row[31] != null ? row[31].toString() : null);
				shutdownNormsValueDTOList.add(shutdownNormsValueDTO);

			
		}
		Map<String, Object> map = new HashMap<>();

		List<AopCalculation> aopCalculation = aopCalculationRepository
				.findByPlantIdAndAopYearAndCalculationScreen(UUID.fromString(plantId), year, "shutdown-norms");
		map.put("mcuNormsValueDTOList", shutdownNormsValueDTOList);
		map.put("aopCalculation", aopCalculation);
		
		AOPMessageVM aopMessageVM = new AOPMessageVM();
		aopMessageVM.setCode(200);
		aopMessageVM.setData(map);
		aopMessageVM.setMessage("Data fetched successfully");

		return aopMessageVM;
	}

	public byte[] exportShutdownConsumption(String year, UUID plantFKId, boolean isAfterSave, List<ShutdownNormsValueDTO> dtoList,String gradeId) {
		try {
			
			Plants plant = plantsRepository.findById(plantFKId).get();
			Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();

			boolean filament = vertical.getName().equalsIgnoreCase("Filament");
			boolean staple = vertical.getName().equalsIgnoreCase("Staple");

			if(filament || staple) {
				return exportShutdownConsumptionWithSapCode(year, plantFKId, isAfterSave, dtoList, gradeId);
			}
			
			AOPMessageVM aopMessageVM = getShutdownNormsData( year,  plantFKId.toString(), gradeId);		
			List<Boolean> isEditable = new ArrayList<>();

			if (!isAfterSave) {
				Map<String, Object> responseMap = (Map<String, Object>) aopMessageVM.getData();
				dtoList = (List<ShutdownNormsValueDTO>) responseMap.get("mcuNormsValueDTOList");
			}

			Workbook workbook = new XSSFWorkbook();

			Sheet sheet = workbook.createSheet("Sheet1");
			int currentRow = 0;
			// List<List<Object>> rows = new ArrayList<>();

			List<List<Object>> rows = new ArrayList<>();
			
			// Create styles for locking/unlocking cells
			CellStyle lockedStyle = workbook.createCellStyle();
			lockedStyle.setLocked(true);
			lockedStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
			lockedStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

			CellStyle unlockedStyle = workbook.createCellStyle();
			unlockedStyle.setLocked(false);
			// Data rows
			for (ShutdownNormsValueDTO dto : dtoList) {
				//if (isAfterSave) {
					List<Object> list = new ArrayList<>();
					list.add(dto.getNormParameterTypeDisplayName());
					list.add(dto.getProductName());
					list.add(dto.getUOM());
					list.add(dto.getApril());
					list.add(dto.getMay());
					list.add(dto.getJune());
					list.add(dto.getJuly());
					list.add(dto.getAugust());
					list.add(dto.getSeptember());
					list.add(dto.getOctober());
					list.add(dto.getNovember());
					list.add(dto.getDecember());
					list.add(dto.getJanuary());
					list.add(dto.getFebruary());
					list.add(dto.getMarch());
					list.add(dto.getRemarks());
					list.add(dto.getId());
					list.add(dto.getMaterialFkId());
					isEditable.add(dto.getIsEditable());
					// list.add(dto.getMaterialFkId());
					 //list.add(dto.getIsEditable());
					if (isAfterSave) {
						list.add(dto.getSaveStatus());
						list.add(dto.getErrDescription());
					}
					rows.add(list);
				//}
			}

			List<String> innerHeaders = new ArrayList<>();
			innerHeaders.add("Type");
			innerHeaders.add("Particulars");
			innerHeaders.add("UOM");
			List<String> monthsList = getAcademicYearMonths(year);
			innerHeaders.addAll(monthsList);
			innerHeaders.add("Remarks");
			innerHeaders.add("Id");
			innerHeaders.add("Material Id");
			// innerHeaders.add("NormParamterId");
			 //innerHeaders.add("IsEditable");
			if (isAfterSave) {
				innerHeaders.add("Status");
				innerHeaders.add("Error Description");
			}
			List<List<String>> headers = new ArrayList<>();
			headers.add(innerHeaders);

			for (List<String> headerRowData : headers) {
				Row headerRow = sheet.createRow(currentRow++);
				for (int col = 0; col < headerRowData.size(); col++) {
					Cell cell = headerRow.createCell(col);
					cell.setCellValue(headerRowData.get(col));
					cell.setCellStyle(Utility.createBoldBorderedStyle(workbook));
				}
			}
			for (List<Object> rowData : rows) {
				boolean isRowEditable=true;
				if(isEditable.get(currentRow-1)!=null) {
					isRowEditable = isEditable.get(currentRow-1);
				}
				 
				Row row = sheet.createRow(currentRow++);
				for (int col = 0; col < rowData.size(); col++) {
					Cell cell = row.createCell(col);
					Object value = rowData.get(col);

					if (value instanceof Number) {
						cell.setCellValue(((Number) value).doubleValue()); // Handles Integer, Double, etc.
					} else if (value instanceof Boolean) {
						cell.setCellValue((Boolean) value);
					} else if (value != null) {
						cell.setCellValue(value.toString());
					} else {
						cell.setCellValue("");
					}
					if (isRowEditable) {
                        cell.setCellStyle(unlockedStyle);
                    } else {
                        cell.setCellStyle(lockedStyle);
                    }

				}
			}
			sheet.setColumnHidden(16, true);
			sheet.setColumnHidden(17, true);
			//sheet.setColumnHidden(18, true);
			try {// (FileOutputStream fileOut = new FileOutputStream("output/generated.xlsx")) {

				ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
				workbook.write(outputStream);
				workbook.close();
				return outputStream.toByteArray();
			} catch (Exception e) {
				e.printStackTrace();
			}

		} catch (Exception e) {
			e.printStackTrace();
		}
		return null;
	}
	
	public byte[] exportShutdownConsumptionWithSapCode(String year, UUID plantFKId, boolean isAfterSave, List<ShutdownNormsValueDTO> dtoList, String gradeId) {
		try {
			AOPMessageVM aopMessageVM = getShutdownNormsData(year, plantFKId.toString(), gradeId);
			List<Boolean> isEditable = new ArrayList<>();

			if (!isAfterSave) {
				Map<String, Object> responseMap = (Map<String, Object>) aopMessageVM.getData();
				dtoList = (List<ShutdownNormsValueDTO>) responseMap.get("mcuNormsValueDTOList");
			}

			List<String> activeShutdownMonths = shutDownPlanService.getShutdownMonths(plantFKId, null, year, gradeId);
			Set<String> activeMonthSet = new HashSet<>();
			if (activeShutdownMonths != null) {
				for (Object monthObj : activeShutdownMonths) {
					if (monthObj != null) {
						activeMonthSet.add(String.valueOf(monthObj).trim());
					}
				}
			}
			Map<Integer, String> colToMonthMap = new HashMap<>();
			colToMonthMap.put(4, "4");   
			colToMonthMap.put(5, "5");   
			colToMonthMap.put(6, "6");   
			colToMonthMap.put(7, "7");   
			colToMonthMap.put(8, "8");   
			colToMonthMap.put(9, "9");   
			colToMonthMap.put(10, "10"); 
			colToMonthMap.put(11, "11"); 
			colToMonthMap.put(12, "12"); 
			colToMonthMap.put(13, "1");  
			colToMonthMap.put(14, "2");  
			colToMonthMap.put(15, "3");  

			XSSFWorkbook workbook = new XSSFWorkbook();
			XSSFSheet sheet = workbook.createSheet("Sheet1");
			sheet.protectSheet("");

			CellStyle lockedStyle = Utility.createBorderedLockedStyle(workbook);
			CellStyle unlockedStyle = Utility.createBorderedUnlockedStyle(workbook);

			CellStyle headerStyle = workbook.createCellStyle();
			headerStyle.setBorderTop(BorderStyle.THIN);
			headerStyle.setBorderBottom(BorderStyle.THIN);
			headerStyle.setBorderLeft(BorderStyle.THIN);
			headerStyle.setBorderRight(BorderStyle.THIN);
			headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
			headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
			Font headerFont = workbook.createFont();
			headerFont.setBold(true);
			headerStyle.setFont(headerFont);

			int currentRow = 0;

			List<List<Object>> rows = new ArrayList<>();

			for (ShutdownNormsValueDTO dto : dtoList) {
				List<Object> list = new ArrayList<>();
				list.add(dto.getNormParameterTypeDisplayName());
				list.add(dto.getSapCode());
				list.add(dto.getProductName());
				list.add(dto.getUOM());
				list.add(dto.getApril());
				list.add(dto.getMay());
				list.add(dto.getJune());
				list.add(dto.getJuly());
				list.add(dto.getAugust());
				list.add(dto.getSeptember());
				list.add(dto.getOctober());
				list.add(dto.getNovember());
				list.add(dto.getDecember());
				list.add(dto.getJanuary());
				list.add(dto.getFebruary());
				list.add(dto.getMarch());
				list.add(dto.getRemarks());
				list.add(dto.getId());
				list.add(dto.getMaterialFkId());
				isEditable.add(dto.getIsEditable());
				if (isAfterSave) {
					list.add(dto.getSaveStatus());
					list.add(dto.getErrDescription());
				}
				rows.add(list);
			}

			List<String> innerHeaders = new ArrayList<>();
			innerHeaders.add("Type");
			innerHeaders.add("SAP MAT Code");
			innerHeaders.add("Particulars");
			innerHeaders.add("UOM / MT");
			List<String> monthsList = getAcademicYearMonths(year);
			innerHeaders.addAll(monthsList);
			innerHeaders.add("Remarks");
			innerHeaders.add("Id");
			innerHeaders.add("Material Id");
			if (isAfterSave) {
				innerHeaders.add("Status");
				innerHeaders.add("Error Description");
			}

			int numCols = innerHeaders.size();

			Row headerRow = sheet.createRow(currentRow++);
			headerRow.setHeightInPoints(20f);
			for (int col = 0; col < numCols; col++) {
				Cell cell = headerRow.createCell(col);
				cell.setCellValue(innerHeaders.get(col));
				cell.setCellStyle(headerStyle);
			}

			for (int i = 0; i < rows.size(); i++) {
				List<Object> rowData = rows.get(i);
				boolean isRowEditable = Boolean.TRUE.equals(isEditable.get(i));

				Row row = sheet.createRow(currentRow++);
				row.setHeightInPoints(16.5f);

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

						String monthNumber = colToMonthMap.get(col);
						boolean isMonthActive = activeMonthSet.contains(monthNumber);

						if (isRowEditable && isMonthActive) {
							cell.setCellStyle(unlockedStyle);
						} else {
							cell.setCellStyle(lockedStyle);
						}
						if(col==16) {
							cell.setCellStyle(unlockedStyle);
						}
				}
			}

			sheet.setColumnHidden(17, true);
			sheet.setColumnHidden(18, true);

			for (int col = 0; col < numCols; col++) {
				if (col != 17 && col != 18) {
					sheet.autoSizeColumn(col);
					int currentWidth = sheet.getColumnWidth(col);
					sheet.setColumnWidth(col, Math.min(Math.max(currentWidth + 1200, 5000) + FILTER_ARROW_PADDING, 60 * 256));
				}
			}

			sheet.setAutoFilter(new CellRangeAddress(0, Math.max(currentRow - 1, 0), 0, numCols - 1));

			// Protection keeps "Format columns" locked, which stops Excel from
			// unhiding the hidden columns when the neighbouring column is resized.
			sheet.lockFormatColumns(true);
			sheet.lockAutoFilter(false);
			sheet.lockSort(false);
			sheet.lockInsertRows(false);
			sheet.lockDeleteRows(false);
			sheet.lockSelectLockedCells(false);
			sheet.lockSelectUnlockedCells(false);

			try (ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
				workbook.write(outputStream);
				workbook.close();
				return outputStream.toByteArray();
			}

		} catch (Exception e) {
			e.printStackTrace();
		}
		return null;
	}

	// ref: exportShutdownConsumptionWithSapCode | grade wise export, one tab per grade
	@Override
	@SuppressWarnings("unchecked")
	public byte[] exportGradeWiseShutdownConsumption(String year, UUID plantFKId, boolean isAfterSave, List<ShutdownNormsValueDTO> dtoList) {
		try (XSSFWorkbook workbook = new XSSFWorkbook()) {
			List<Map<String, Object>> gradeList = new ArrayList<>();
			AOPMessageVM gradesVM = aopConsumptionNormService.getProposedAOPGrades(year, plantFKId.toString());
			if (gradesVM != null && gradesVM.getData() instanceof List) {
				gradeList = (List<Map<String, Object>>) gradesVM.getData();
			}

			CellStyle lockedStyle = Utility.createBorderedLockedStyle(workbook);
			CellStyle unlockedStyle = Utility.createBorderedUnlockedStyle(workbook);
			CellStyle headerStyle = Utility.createBorderedLockedStyle(workbook);
			Font headerFont = workbook.createFont();
			headerFont.setBold(true);
			headerStyle.setFont(headerFont);

			Set<String> usedSheetNames = new HashSet<>();
			// failed records not yet written to a grade tab (used only for the error file)
			List<ShutdownNormsValueDTO> remaining = new ArrayList<>();
			if (isAfterSave && dtoList != null) {
				remaining.addAll(dtoList);
			}


			for (Map<String, Object> grade : gradeList) {
				String gradeId = String.valueOf(grade.get("gradeId"));
				String displayName = grade.get("DisplayName") != null ? grade.get("DisplayName").toString() : gradeId;


				List<ShutdownNormsValueDTO> gradeRows = new ArrayList<>();
				if (isAfterSave) {
					gradeRows = remaining.stream()
							.filter(dto -> gradeId.equalsIgnoreCase(dto.getGradeFkId()))
							.collect(Collectors.toList());
					// error file: only create tabs for grades that have failed records
					if (gradeRows.isEmpty()) {
						continue;
					}
					remaining.removeIf(dto -> gradeId.equalsIgnoreCase(dto.getGradeFkId()));
				} else {
					AOPMessageVM aopMessageVM = getShutdownNormsGradeWiseData(year, plantFKId.toString(), gradeId);
					Map<String, Object> responseMap = (Map<String, Object>) aopMessageVM.getData();
					gradeRows = (List<ShutdownNormsValueDTO>) responseMap.get("mcuNormsValueDTOList");
				}

				Set<String> activeMonths = getActiveShutdownMonths(plantFKId, year, gradeId);
				writeGradeWiseShutdownSheet(workbook, uniqueSheetName(displayName, usedSheetNames), year, gradeId,
						gradeRows, activeMonths, isAfterSave, headerStyle, lockedStyle, unlockedStyle);
			}

			// failed records whose grade is missing or unknown must still be reported
			if (!remaining.isEmpty()) {
				writeGradeWiseShutdownSheet(workbook, uniqueSheetName("Invalid Grade", usedSheetNames), year, null,
						remaining, Collections.emptySet(), isAfterSave, headerStyle, lockedStyle, unlockedStyle);
			}

			if (workbook.getNumberOfSheets() == 0) {
				workbook.createSheet("No Grades");
			}

			try (ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
				workbook.write(outputStream);
				return outputStream.toByteArray();
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
		return null;
	}

	private Set<String> getActiveShutdownMonths(UUID plantFKId, String year, String gradeId) {
		Set<String> activeMonths = new HashSet<>();
		List<?> months = shutDownPlanService.getShutdownMonths(plantFKId, null, year, gradeId);
		if (months != null) {
			for (Object month : months) {
				if (month != null) {
					activeMonths.add(String.valueOf(month).trim());
				}
			}
		}
		return activeMonths;
	}

	// Excel sheet names are case-insensitive, unique and limited to 31 characters
	private String uniqueSheetName(String displayName, Set<String> usedSheetNames) {
		String baseName = Utility.sanitizeSheetName(displayName);
		String sheetName = baseName;
		int suffix = 1;
		while (!usedSheetNames.add(sheetName.toLowerCase(Locale.ENGLISH))) {
			String suffixStr = "_" + suffix++;
			int maxBase = 31 - suffixStr.length();
			sheetName = (baseName.length() > maxBase ? baseName.substring(0, maxBase) : baseName) + suffixStr;
		}
		return sheetName;
	}

	// col 0: Type, col 1: SAP MAT Code, col 2: Particulars, col 3: UOM, col 4-15: months (Apr-Mar),
	// col 16: Remarks, col 17: Id (hidden), col 18: Material Id (hidden), col 19: Grade Id (hidden)
	private void writeGradeWiseShutdownSheet(XSSFWorkbook workbook, String sheetName, String year, String gradeId,
			List<ShutdownNormsValueDTO> dtoList, Set<String> activeMonths, boolean isAfterSave,
			CellStyle headerStyle, CellStyle lockedStyle, CellStyle unlockedStyle) {
		XSSFSheet sheet = workbook.createSheet(sheetName);
		sheet.protectSheet("");

		List<String> headers = new ArrayList<>(Arrays.asList("Type", "SAP MAT Code", "Particulars", "UOM / MT"));
		headers.addAll(getAcademicYearMonths(year));
		headers.addAll(Arrays.asList("Remarks", "Id", "Material Id", "Grade Id"));
		if (isAfterSave) {
			headers.add("Status");
			headers.add("Error Description");
		}
		int numCols = headers.size();

		int currentRow = 0;
		Row headerRow = sheet.createRow(currentRow++);
		headerRow.setHeightInPoints(20f);
		for (int col = 0; col < numCols; col++) {
			Cell cell = headerRow.createCell(col);
			cell.setCellValue(headers.get(col));
			cell.setCellStyle(headerStyle);
		}

		for (ShutdownNormsValueDTO dto : dtoList) {
			List<Object> rowData = new ArrayList<>();
			rowData.add(dto.getNormParameterTypeDisplayName());
			rowData.add(dto.getSapCode());
			rowData.add(dto.getProductName());
			rowData.add(dto.getUOM());
			rowData.add(dto.getApril());
			rowData.add(dto.getMay());
			rowData.add(dto.getJune());
			rowData.add(dto.getJuly());
			rowData.add(dto.getAugust());
			rowData.add(dto.getSeptember());
			rowData.add(dto.getOctober());
			rowData.add(dto.getNovember());
			rowData.add(dto.getDecember());
			rowData.add(dto.getJanuary());
			rowData.add(dto.getFebruary());
			rowData.add(dto.getMarch());
			rowData.add(dto.getRemarks());
			rowData.add(dto.getId());
			rowData.add(dto.getMaterialFkId());
			rowData.add(gradeId != null ? gradeId : dto.getGradeFkId());
			if (isAfterSave) {
				rowData.add(dto.getSaveStatus());
				rowData.add(dto.getErrDescription());
			}

			boolean isRowEditable = Boolean.TRUE.equals(dto.getIsEditable());
			Row row = sheet.createRow(currentRow++);
			row.setHeightInPoints(16.5f);
			for (int col = 0; col < rowData.size(); col++) {
				Cell cell = row.createCell(col);
				Object value = rowData.get(col);
				if (value instanceof Number) {
					cell.setCellValue(((Number) value).doubleValue());
				} else {
					cell.setCellValue(value != null ? value.toString() : "");
				}

				boolean isActiveMonth = activeMonths.contains(String.valueOf(getMonthNumberFromColumnIndexWithSapCode(col)));
				boolean isUnlocked = col == 16 || (isRowEditable && isActiveMonth);
				cell.setCellStyle(isUnlocked ? unlockedStyle : lockedStyle);
			}
		}

		for (int col = 0; col < numCols; col++) {
			if (col >= 17 && col <= 19) {
				sheet.setColumnHidden(col, true);
				continue;
			}
			sheet.autoSizeColumn(col);
			int currentWidth = sheet.getColumnWidth(col);
			sheet.setColumnWidth(col, Math.min(Math.max(currentWidth + 1200, 5000) + FILTER_ARROW_PADDING, 60 * 256));
		}

		sheet.setAutoFilter(new CellRangeAddress(0, currentRow - 1, 0, numCols - 1));

		// Protection keeps "Format columns" locked, which stops Excel from
		// unhiding the hidden columns when the neighbouring column is resized.
		sheet.lockFormatColumns(true);
		sheet.lockAutoFilter(false);
		sheet.lockSort(false);
		sheet.lockInsertRows(false);
		sheet.lockDeleteRows(false);
		sheet.lockSelectLockedCells(false);
		sheet.lockSelectUnlockedCells(false);
	}

	public byte[] exportDMDShutdownConsumption(String year, UUID plantFKId, boolean isAfterSave, List<ShutdownNormsValueDTO> dtoList, String gradeId) {
		
		Plants plant = plantsRepository.findById(plantFKId).get();
		Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
		Sites site = siteRepository.findById(plant.getSiteFkId()).get();
		boolean ptapmdpia = vertical.getName().equalsIgnoreCase("PTA") && site.getName().equalsIgnoreCase("PMD") && plant.getName().equalsIgnoreCase("PIA");

		if(ptapmdpia){ 
			//seperate method for sap code column
			return exportDMDShutdownConsumptionWithSapCode(year, plantFKId, isAfterSave, dtoList, gradeId);
		}
		try {
	        AOPMessageVM aopMessageVM = getShutdownNormsData(year, plantFKId.toString(), gradeId);
	        List<Boolean> isEditable = new ArrayList<>();

	        if (!isAfterSave) {
	            Map<String, Object> responseMap = (Map<String, Object>) aopMessageVM.getData();
	            dtoList = (List<ShutdownNormsValueDTO>) responseMap.get("mcuNormsValueDTOList");
	        }

	       
	        List<Integer> activeMonths = plantService.getShutdownMonths(plantFKId, "Shutdown", year, null);
	        if (activeMonths == null) activeMonths = new ArrayList<>();

	        Workbook workbook = new XSSFWorkbook();
	        Sheet sheet = workbook.createSheet("Sheet1");
	        
	       
	        CellStyle unlockedStyle = workbook.createCellStyle();
	        unlockedStyle.setLocked(false); 
	        unlockedStyle.setBorderBottom(BorderStyle.THIN);
	        unlockedStyle.setBorderTop(BorderStyle.THIN);
	        unlockedStyle.setBorderLeft(BorderStyle.THIN);
	        unlockedStyle.setBorderRight(BorderStyle.THIN);

	        
	        CellStyle lockedGrayStyle = workbook.createCellStyle();
	        lockedGrayStyle.setLocked(true);
	        lockedGrayStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
	        lockedGrayStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
	        lockedGrayStyle.setBorderBottom(BorderStyle.THIN);
	        lockedGrayStyle.setBorderTop(BorderStyle.THIN);
	        lockedGrayStyle.setBorderLeft(BorderStyle.THIN);
	        lockedGrayStyle.setBorderRight(BorderStyle.THIN);

	       
	        List<String> innerHeaders = new ArrayList<>();
	        innerHeaders.add("Type");         
	        innerHeaders.add("Particulars");  
	        innerHeaders.add("UOM");          
	        
	        
	        List<String> monthsList = getAcademicYearMonths(year);
	        innerHeaders.addAll(monthsList);
	        
	        innerHeaders.add("Remarks");      
	        innerHeaders.add("Id");           
	        innerHeaders.add("Material Id");  

	        if (isAfterSave) {
	            innerHeaders.add("Status");
	            innerHeaders.add("Error Description");
	        }

	        int currentRow = 0;
	        Row headerRow = sheet.createRow(currentRow++);
	        for (int col = 0; col < innerHeaders.size(); col++) {
	            Cell cell = headerRow.createCell(col);
	            cell.setCellValue(innerHeaders.get(col));
	            cell.setCellStyle(Utility.createBoldBorderedStyle(workbook));
	        }

	        for (ShutdownNormsValueDTO dto : dtoList) {
	            Row row = sheet.createRow(currentRow++);
	            
	            List<Object> rowData = new ArrayList<>();
	            rowData.add(dto.getNormParameterTypeDisplayName()); 
	            rowData.add(dto.getProductName());                  
	            rowData.add(dto.getUOM());                          
	            rowData.add(dto.getApril());                        
	            rowData.add(dto.getMay());                         
	            rowData.add(dto.getJune());                         
	            rowData.add(dto.getJuly());                        
	            rowData.add(dto.getAugust());                      
	            rowData.add(dto.getSeptember());                   
	            rowData.add(dto.getOctober());                      
	            rowData.add(dto.getNovember());                     
	            rowData.add(dto.getDecember());                     
	            rowData.add(dto.getJanuary());                      
	            rowData.add(dto.getFebruary());                    
	            rowData.add(dto.getMarch());                        
	            rowData.add(dto.getRemarks());                       
	            rowData.add(dto.getId());                            
	            rowData.add(dto.getMaterialFkId());                  
	            
	            if (isAfterSave) {
	                rowData.add(dto.getSaveStatus());
	                rowData.add(dto.getErrDescription());
	            }

	            boolean isRowEditable = dto.getIsEditable() != null ? dto.getIsEditable() : true;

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

					if (col >= 3 && col <= 14) {
	                    
	                    int monthNumber = getMonthNumberFromColumnIndex(col);
	                    
	                    if (activeMonths.contains(monthNumber)) {
	                        cell.setCellStyle(unlockedStyle); 
	                    } else {
	                        cell.setCellStyle(lockedGrayStyle); 
	                    }
	                } else if (col == 15) {
	                    
	                    cell.setCellStyle(unlockedStyle);
	                } else {
	                    
	                    cell.setCellStyle(lockedGrayStyle);
	                }
	            }
	        }

	        
	        for (int i = 0; i < innerHeaders.size(); i++) {
	            sheet.autoSizeColumn(i);
	        }

	        sheet.setColumnHidden(16, true);
	        sheet.setColumnHidden(17, true);
	        
	        
	        sheet.protectSheet("password"); 

	        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
	        workbook.write(outputStream);
	        workbook.close();
	        return outputStream.toByteArray();

	    } catch (Exception e) {
	        e.printStackTrace();
	    }
	    return null;
	}

	
	private int getMonthNumberFromColumnIndex(int col) {
	    switch (col) {
	        case 3: return 4;  case 4: return 5;  case 5: return 6;
	        case 6: return 7;  case 7: return 8;  case 8: return 9;
	        case 9: return 10; case 10: return 11; case 11: return 12;
	        case 12: return 1; case 13: return 2; case 14: return 3;
	        default: return -1;
	    }
	}

	/** Active months for export = Shutdown + Slowdown. */
	private Set<Integer> getActiveMonthsForExport(UUID plantFKId, String year, String gradeId, String plantName) {
	    Set<Integer> activeMonths = new HashSet<>();
	    List<Integer> shutdown = plantService.getShutdownMonths(plantFKId, "Shutdown", year, gradeId);
	    if (shutdown != null) activeMonths.addAll(shutdown);
	    List slowdown = slowdownNormsService.getSlowdownMonthsImport(plantFKId, "Slowdown", year);
	    if (slowdown != null)   {
			if(plantName != null && plantName.equalsIgnoreCase("SBR")) {  
               return activeMonths;
			}
			else
			activeMonths.addAll(slowdown); 


		}
	    return activeMonths;
	}
     
	/** Active months for export = Shutdown only */
	private Set<Integer> getActiveShutdownMonthsForExport(UUID plantFKId, String year, String gradeId, String plantName) {
	    Set<Integer> activeMonths = new HashSet<>();
	    List<Integer> shutdown = plantService.getShutdownMonths(plantFKId, "Shutdown", year, gradeId);
	    if (shutdown != null) activeMonths.addAll(shutdown);
	
	    return activeMonths;
	}

	/** Resolve cell style for export: gray out non-active month columns based on activeMonths. */
	private CellStyle resolveCellStyleForExport(int col, boolean isRowEditable,
			Set<Integer> activeMonths,
			CellStyle lockedStyle, CellStyle unlockedStyle, CellStyle lockedGrayStyle) {
	    if (!isRowEditable) {
	        return lockedGrayStyle;
	    }
	    if (activeMonths != null && col >= 3 && col <= 14) {
	        int monthNumber = getMonthNumberFromColumnIndex(col);
	        return activeMonths.contains(monthNumber) ? unlockedStyle : lockedGrayStyle;
	    }
	    return unlockedStyle;
	}

	public static List<String> getAcademicYearMonths(String year) {
		List<String> months = new ArrayList<>();
		int startYear = Integer.parseInt(year.substring(0, 4));
		int nextYear = startYear + 1;

		// Apr to Dec of startYear
		for (int month = 4; month <= 12; month++) {
			String label = formatMonthYear(month, startYear);
			months.add(label);
		}

		// Jan to Mar of nextYear
		for (int month = 1; month <= 3; month++) {
			String label = formatMonthYear(month, nextYear);
			months.add(label);
		}

		return months;
	}
	private static String formatMonthYear(int month, int year) {
		LocalDate date = LocalDate.of(year, month, 1);
		DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MMM-yy", Locale.ENGLISH);
		return date.format(formatter);
	}
	
	@Override
	public AOPMessageVM importShutdownConsumption(String year, UUID plantFKId, String gradeId, MultipartFile file) {
		
		try {
			Plants plant = plantsRepository.findById(plantFKId).get();
			List<ShutdownNormsValueDTO> data=null;
			Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
			Sites site = siteRepository.findById(plant.getSiteFkId()).get();

			boolean filament = vertical.getName().equalsIgnoreCase("Filament");
			boolean staple = vertical.getName().equalsIgnoreCase("Staple");
			if(filament || staple) {
				// seperate method to include sap code in import 
				return importShutdownConsumptionWithSapCode(year, plantFKId, gradeId, file);
			}

			boolean ptaDmd = vertical.getName().equalsIgnoreCase("PTA") && site.getName().equalsIgnoreCase("DMD");
			if(ptaDmd || staple) {
				data = readDMDShutdownConsumptions(file.getInputStream(), plantFKId, year);
			}else {
				// sepearate method to ignore non active months
				data = readShutdownConsumptions(file.getInputStream(), plantFKId, year);
			}
				Map<String,Object> map = saveShutdownNormsData(data);
				List<ShutdownNormsValueDTO> retrievedList = (List<ShutdownNormsValueDTO>) map.get("data");

			AOPMessageVM aopMessageVM = new AOPMessageVM();
			if (retrievedList != null && retrievedList.size() > 0) {
				byte[] fileByteArray =null;
				if((vertical.getName().equalsIgnoreCase("VCM") || vertical.getName().equalsIgnoreCase("Chemical")) && site.getName().equalsIgnoreCase("DMD")) {
					 fileByteArray = exportDMDShutdownConsumption(year, plantFKId, true, retrievedList,gradeId);
				}else {
					 fileByteArray = exportShutdownConsumption(year, plantFKId, true, retrievedList,gradeId);
				}
				
				String base64File = Base64.getEncoder().encodeToString(fileByteArray);
				aopMessageVM.setData(base64File);
				aopMessageVM.setCode(400);
				aopMessageVM.setMessage("Partial data has been saved");
			} else {
				// aopMessageVM.setData();
				aopMessageVM.setCode(200);
				aopMessageVM.setMessage("All data has been saved");
			}

			return aopMessageVM;
			// return ResponseEntity.ok(data);
		} catch (Exception e) {
			e.printStackTrace();
			// return ResponseEntity.internalServerError().build();
		}
		return null;
	}

	@Override
	public AOPMessageVM importShutdownConsumptionByMaterialId(String year, UUID plantFKId, String gradeId, MultipartFile file) {
		
		try {
			Plants plant = plantsRepository.findById(plantFKId).get();
			List<ShutdownNormsValueDTO> data=null;
			Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
			Sites site = siteRepository.findById(plant.getSiteFkId()).get();
			boolean ptaDmd = vertical.getName().equalsIgnoreCase("PTA") && site.getName().equalsIgnoreCase("DMD");
			boolean staple = vertical.getName().equalsIgnoreCase("Staple");
			boolean ptapmdpia = vertical.getName().equalsIgnoreCase("PTA") && site.getName().equalsIgnoreCase("PMD") && plant.getName().equalsIgnoreCase("PIA");

			if(ptapmdpia){ 
				//seperate method for sap code column
				return importShutdownConsumptionByMaterialIdWithSapCode(year, plantFKId, gradeId, file);
			}
			if(ptaDmd || staple) {
				data = readDMDShutdownConsumptions(file.getInputStream(), plantFKId, year);
			}else {
				// sepearate method to ignore non active months
				data = readShutdownConsumptions(file.getInputStream(), plantFKId, year);
			}
				Map<String,Object> map = saveShutdownNormsDataByMaterialId(data);
				List<ShutdownNormsValueDTO> retrievedList = (List<ShutdownNormsValueDTO>) map.get("data");

			AOPMessageVM aopMessageVM = new AOPMessageVM();
			if (retrievedList != null && retrievedList.size() > 0) {
				byte[] fileByteArray =null;
				if((vertical.getName().equalsIgnoreCase("VCM") || vertical.getName().equalsIgnoreCase("Chemical")) && site.getName().equalsIgnoreCase("DMD")) {
					 fileByteArray = exportDMDShutdownConsumption(year, plantFKId, true, retrievedList,gradeId);
				}else {
					 fileByteArray = exportShutdownConsumption(year, plantFKId, true, retrievedList,gradeId);
				}
				
				String base64File = Base64.getEncoder().encodeToString(fileByteArray);
				aopMessageVM.setData(base64File);
				aopMessageVM.setCode(400);
				aopMessageVM.setMessage("Partial data has been saved");
			} else {
				// aopMessageVM.setData();
				aopMessageVM.setCode(200);
				aopMessageVM.setMessage("All data has been saved");
			}

			return aopMessageVM;
			// return ResponseEntity.ok(data);
		} catch (Exception e) {
			e.printStackTrace();
			// return ResponseEntity.internalServerError().build();
		}
		return null;
	}

	// ref: importShutdownConsumption | new method to include sap code.
	public AOPMessageVM importShutdownConsumptionWithSapCode(String year, UUID plantFKId, String gradeId, MultipartFile file) {
		try {
			Plants plant = plantsRepository.findById(plantFKId).get();
			List<ShutdownNormsValueDTO> data = null;
			Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
			Sites site = siteRepository.findById(plant.getSiteFkId()).get();
			boolean ptaDmd = vertical.getName().equalsIgnoreCase("PTA") && site.getName().equalsIgnoreCase("DMD");
			boolean staple = vertical.getName().equalsIgnoreCase("Staple");
			boolean filament = vertical.getName().equalsIgnoreCase("Filament");
			if (ptaDmd || staple || filament) {
				data = readDMDShutdownConsumptionsWithSapCode(file.getInputStream(), plantFKId, year);
			} else {
				data = readShutdownConsumptionsWithSapCode(file.getInputStream(), plantFKId, year);
			}
			Map<String, Object> map = saveShutdownNormsData(data);
			List<ShutdownNormsValueDTO> retrievedList = (List<ShutdownNormsValueDTO>) map.get("data");

			AOPMessageVM aopMessageVM = new AOPMessageVM();
			if (retrievedList != null && retrievedList.size() > 0) {
				byte[] fileByteArray = null;
				if ((vertical.getName().equalsIgnoreCase("VCM") || vertical.getName().equalsIgnoreCase("Chemical")) && site.getName().equalsIgnoreCase("DMD")) {
					fileByteArray = exportDMDShutdownConsumption(year, plantFKId, true, retrievedList, gradeId);
				} else {
					fileByteArray = exportShutdownConsumptionWithSapCode(year, plantFKId, true, retrievedList, gradeId);
				}
				String base64File = Base64.getEncoder().encodeToString(fileByteArray);
				aopMessageVM.setData(base64File);
				aopMessageVM.setCode(400);
				aopMessageVM.setMessage("Partial data has been saved");
			} else {
				aopMessageVM.setCode(200);
				aopMessageVM.setMessage("All data has been saved");
			}

			return aopMessageVM;
		} catch (Exception e) {
			e.printStackTrace();
		}
		return null;
	}

	// ref: importShutdownConsumptionWithSapCode | grade wise import, one tab per grade
	@Override
	@SuppressWarnings("unchecked")
	public AOPMessageVM importGradeWiseShutdownConsumption(String year, UUID plantFKId, MultipartFile file) {
		AOPMessageVM aopMessageVM = new AOPMessageVM();
		try {
			List<ShutdownNormsValueDTO> data = readGradeWiseShutdownConsumption(file.getInputStream(), plantFKId, year);
			if (data.isEmpty()) {
				aopMessageVM.setCode(400);
				aopMessageVM.setMessage("No records found in the uploaded file");
				return aopMessageVM;
			}

			Map<String, Object> map = savePPShutdownNormsData(data);
			List<ShutdownNormsValueDTO> failedRecords = (List<ShutdownNormsValueDTO>) map.get("data");

			if (failedRecords != null && !failedRecords.isEmpty()) {
				byte[] fileByteArray = exportGradeWiseShutdownConsumption(year, plantFKId, true, failedRecords);
				if (fileByteArray != null) {
					aopMessageVM.setData(Base64.getEncoder().encodeToString(fileByteArray));
				}
				aopMessageVM.setCode(400);
				aopMessageVM.setMessage("Partial data has been saved");
			} else {
				aopMessageVM.setCode(200);
				aopMessageVM.setMessage("All data has been saved");
			}
		} catch (Exception e) {
			e.printStackTrace();
			aopMessageVM.setCode(500);
			aopMessageVM.setMessage("Failed to import data");
		}
		return aopMessageVM;
	}

	// ref: readDMDShutdownConsumptionsWithSapCode | reads every tab, grade comes from the hidden Grade Id column
	private List<ShutdownNormsValueDTO> readGradeWiseShutdownConsumption(InputStream inputStream, UUID plantFKId, String year) throws java.io.IOException {
		List<ShutdownNormsValueDTO> configList = new ArrayList<>();
		Plants plant = plantsRepository.findById(plantFKId)
			.orElseThrow(() -> new RuntimeException("Plant not found"));
		String siteId = plant.getSiteFkId().toString();
		String verticalId = plant.getVerticalFKId().toString();

		try (Workbook workbook = new XSSFWorkbook(inputStream)) {
			for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
				Iterator<Row> rowIterator = workbook.getSheetAt(i).iterator();
				if (rowIterator.hasNext()) rowIterator.next(); // Skip header

				while (rowIterator.hasNext()) {
					Row row = rowIterator.next();
					ShutdownNormsValueDTO dto = new ShutdownNormsValueDTO();
					dto.setFinancialYear(year);
					dto.setPlantFkId(plantFKId.toString());
					dto.setSiteFkId(siteId);
					dto.setVerticalFkId(verticalId);
					try {
						dto.setNormParameterTypeDisplayName(getStringCellValue(row.getCell(0), dto));
						// SAP MAT Code is read only so that it can be shown in the error file
						dto.setSapCode(getStringCellValue(row.getCell(1), dto));
						dto.setProductName(getStringCellValue(row.getCell(2), dto));
						dto.setUOM(getStringCellValue(row.getCell(3), dto));
						dto.setApril(getNumericCellValue(row.getCell(4), dto));
						dto.setMay(getNumericCellValue(row.getCell(5), dto));
						dto.setJune(getNumericCellValue(row.getCell(6), dto));
						dto.setJuly(getNumericCellValue(row.getCell(7), dto));
						dto.setAugust(getNumericCellValue(row.getCell(8), dto));
						dto.setSeptember(getNumericCellValue(row.getCell(9), dto));
						dto.setOctober(getNumericCellValue(row.getCell(10), dto));
						dto.setNovember(getNumericCellValue(row.getCell(11), dto));
						dto.setDecember(getNumericCellValue(row.getCell(12), dto));
						dto.setJanuary(getNumericCellValue(row.getCell(13), dto));
						dto.setFebruary(getNumericCellValue(row.getCell(14), dto));
						dto.setMarch(getNumericCellValue(row.getCell(15), dto));
						dto.setRemarks(getStringCellValue(row.getCell(16), dto));
						dto.setId(getStringCellValue(row.getCell(17), dto));
						dto.setMaterialFkId(getStringCellValue(row.getCell(18), dto));
						dto.setGradeFkId(getStringCellValue(row.getCell(19), dto));

						if (dto.getProductName() == null && dto.getMaterialFkId() == null && dto.getGradeFkId() == null) {
							continue; // blank row
						}
						
						if (!isValidUuid(dto.getGradeFkId()) || !isValidUuid(dto.getMaterialFkId())) {
							dto.setSaveStatus("Failed");
							dto.setErrDescription("Grade Id or Material Id is missing or invalid");
						}
					} catch (Exception e) {
						e.printStackTrace();
						dto.setErrDescription(e.getMessage());
						dto.setSaveStatus("Failed");
					}
					configList.add(dto);
				}
			}
		}
		return configList;
	}

	private static boolean isValidUuid(String value) {
		if (value == null) {
			return false;
		}
		try {
			UUID.fromString(value);
			return true;
		} catch (IllegalArgumentException e) {
			return false;
		}
	}

	public List<ShutdownNormsValueDTO> readShutdownConsumptions(InputStream inputStream, UUID plantFKId, String year) {
	    List<ShutdownNormsValueDTO> configList = new ArrayList<>();
	    
	    
	    Plants plant = plantsRepository.findById(plantFKId)
	        .orElseThrow(() -> new RuntimeException("Plant not found"));
	    Sites site = siteRepository.findById(plant.getSiteFkId())
	        .orElseThrow(() -> new RuntimeException("Site not found"));
	    Verticals vertical = verticalRepository.findById(plant.getVerticalFKId())
	        .orElseThrow(() -> new RuntimeException("Vertical not found"));

	    Set<Integer> activeMonths = new HashSet<>();

	    try (Workbook workbook = new XSSFWorkbook(inputStream)) {
	        
	        List<Integer> shutdown = plantService.getShutdownMonths(plantFKId, "Shutdown", year, null);
	        if (shutdown != null) activeMonths.addAll(shutdown);
	       
	        Sheet sheet = workbook.getSheetAt(0);
	        if (sheet != null) {
	            Iterator<Row> rowIterator = sheet.iterator();

	            if (rowIterator.hasNext()) rowIterator.next(); // Skip header

	            while (rowIterator.hasNext()) {
	                Row row = rowIterator.next();
	                if (row.getPhysicalNumberOfCells() == 0) continue;

	                ShutdownNormsValueDTO dto = new ShutdownNormsValueDTO();
	                try {
	                    dto.setNormParameterTypeDisplayName(getStringCellValue(row.getCell(0), dto));
	                    dto.setProductName(getStringCellValue(row.getCell(1), dto));
	                    dto.setUOM(getStringCellValue(row.getCell(2), dto));
	                    dto.setFinancialYear(year);

	                  
	                    if (activeMonths.contains(4)) dto.setApril(getNumericCellValue(row.getCell(3), dto));
	                    if (activeMonths.contains(5)) dto.setMay(getNumericCellValue(row.getCell(4), dto));
	                    if (activeMonths.contains(6)) dto.setJune(getNumericCellValue(row.getCell(5), dto));
	                    if (activeMonths.contains(7)) dto.setJuly(getNumericCellValue(row.getCell(6), dto));
	                    if (activeMonths.contains(8)) dto.setAugust(getNumericCellValue(row.getCell(7), dto));
	                    if (activeMonths.contains(9)) dto.setSeptember(getNumericCellValue(row.getCell(8), dto));
	                    if (activeMonths.contains(10)) dto.setOctober(getNumericCellValue(row.getCell(9), dto));
	                    if (activeMonths.contains(11)) dto.setNovember(getNumericCellValue(row.getCell(10), dto));
	                    if (activeMonths.contains(12)) dto.setDecember(getNumericCellValue(row.getCell(11), dto));
	                    if (activeMonths.contains(1)) dto.setJanuary(getNumericCellValue(row.getCell(12), dto));
	                    if (activeMonths.contains(2)) dto.setFebruary(getNumericCellValue(row.getCell(13), dto));
	                    if (activeMonths.contains(3)) dto.setMarch(getNumericCellValue(row.getCell(14), dto));

	                    dto.setRemarks(getStringCellValue(row.getCell(15), dto));
	                    dto.setId(getStringCellValue(row.getCell(16), dto));
	                    dto.setPlantFkId(plantFKId.toString());
	                    dto.setSiteFkId(site.getId().toString());
	                    dto.setVerticalFkId(vertical.getId().toString());
	                    dto.setMaterialFkId(getStringCellValue(row.getCell(17), dto));
	                    
	                   

	                } catch (Exception e) {
	                    e.printStackTrace();
	                    dto.setErrDescription(e.getMessage());
	                    dto.setSaveStatus("Failed");
	                }
	                configList.add(dto);
	            }
	        }
	    } catch (Exception e) {
	        e.printStackTrace();
	    }

	    return configList;
	}
	
	public List<ShutdownNormsValueDTO> readDMDShutdownConsumptions(InputStream inputStream, UUID plantFKId, String year) {
	    List<ShutdownNormsValueDTO> configList = new ArrayList<>();

	    Plants plant = plantsRepository.findById(plantFKId)
	            .orElseThrow(() -> new RuntimeException("Plant not found"));
	    Sites site = siteRepository.findById(plant.getSiteFkId())
	            .orElseThrow(() -> new RuntimeException("Site not found"));
	    Verticals vertical = verticalRepository.findById(plant.getVerticalFKId())
	            .orElseThrow(() -> new RuntimeException("Vertical not found"));

	    try (Workbook workbook = new XSSFWorkbook(inputStream)) {
	        Sheet sheet = workbook.getSheetAt(0);
	        if (sheet != null) {
	            Iterator<Row> rowIterator = sheet.iterator();

	            if (rowIterator.hasNext()) rowIterator.next(); // Skip header

	            while (rowIterator.hasNext()) {
	                Row row = rowIterator.next();
	                if (row.getPhysicalNumberOfCells() == 0) continue;

	                ShutdownNormsValueDTO dto = new ShutdownNormsValueDTO();
	                try {
	                    dto.setNormParameterTypeDisplayName(getStringCellValue(row.getCell(0), dto));
	                    dto.setProductName(getStringCellValue(row.getCell(1), dto));
	                    dto.setUOM(getStringCellValue(row.getCell(2), dto));
	                    dto.setFinancialYear(year);

	                    // Reading all months directly from the columns
	                    dto.setApril(getNumericCellValue(row.getCell(3), dto));
	                    dto.setMay(getNumericCellValue(row.getCell(4), dto));
	                    dto.setJune(getNumericCellValue(row.getCell(5), dto));
	                    dto.setJuly(getNumericCellValue(row.getCell(6), dto));
	                    dto.setAugust(getNumericCellValue(row.getCell(7), dto));
	                    dto.setSeptember(getNumericCellValue(row.getCell(8), dto));
	                    dto.setOctober(getNumericCellValue(row.getCell(9), dto));
	                    dto.setNovember(getNumericCellValue(row.getCell(10), dto));
	                    dto.setDecember(getNumericCellValue(row.getCell(11), dto));
	                    dto.setJanuary(getNumericCellValue(row.getCell(12), dto));
	                    dto.setFebruary(getNumericCellValue(row.getCell(13), dto));
	                    dto.setMarch(getNumericCellValue(row.getCell(14), dto));

	                    dto.setRemarks(getStringCellValue(row.getCell(15), dto));
	                    dto.setId(getStringCellValue(row.getCell(16), dto));
	                    dto.setPlantFkId(plantFKId.toString());
	                    dto.setSiteFkId(site.getId().toString());
	                    dto.setVerticalFkId(vertical.getId().toString());
	                    dto.setMaterialFkId(getStringCellValue(row.getCell(17), dto));

	                } catch (Exception e) {
	                    e.printStackTrace();
	                    dto.setErrDescription(e.getMessage());
	                    dto.setSaveStatus("Failed");
	                }
	                configList.add(dto);
	            }
	        }
	    } catch (Exception e) {
	        e.printStackTrace();
	    }

	    return configList;
	}

	private int getMonthNumberFromColumnIndexWithSapCode(int col) {
	    switch (col) {
	        case 4: return 4;  case 5: return 5;  case 6: return 6;
	        case 7: return 7;  case 8: return 8;  case 9: return 9;
	        case 10: return 10; case 11: return 11; case 12: return 12;
	        case 13: return 1; case 14: return 2; case 15: return 3;
	        default: return -1;
	    }
	}

	// ref: exportDMDShutdownConsumption | new method to include sap code column
	public byte[] exportDMDShutdownConsumptionWithSapCode(String year, UUID plantFKId, boolean isAfterSave, List<ShutdownNormsValueDTO> dtoList, String gradeId) {
	    try {
	        AOPMessageVM aopMessageVM = getShutdownNormsData(year, plantFKId.toString(), gradeId);

	        if (!isAfterSave) {
	            Map<String, Object> responseMap = (Map<String, Object>) aopMessageVM.getData();
	            dtoList = (List<ShutdownNormsValueDTO>) responseMap.get("mcuNormsValueDTOList");
	        }

	        List<Integer> activeMonths = plantService.getShutdownMonths(plantFKId, "Shutdown", year, null);
	        if (activeMonths == null) activeMonths = new ArrayList<>();

	        Workbook workbook = new XSSFWorkbook();
	        Sheet sheet = workbook.createSheet("Sheet1");

	        CellStyle unlockedStyle = workbook.createCellStyle();
	        unlockedStyle.setLocked(false);
	        unlockedStyle.setBorderBottom(BorderStyle.THIN);
	        unlockedStyle.setBorderTop(BorderStyle.THIN);
	        unlockedStyle.setBorderLeft(BorderStyle.THIN);
	        unlockedStyle.setBorderRight(BorderStyle.THIN);

	        CellStyle lockedGrayStyle = workbook.createCellStyle();
	        lockedGrayStyle.setLocked(true);
	        lockedGrayStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
	        lockedGrayStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
	        lockedGrayStyle.setBorderBottom(BorderStyle.THIN);
	        lockedGrayStyle.setBorderTop(BorderStyle.THIN);
	        lockedGrayStyle.setBorderLeft(BorderStyle.THIN);
	        lockedGrayStyle.setBorderRight(BorderStyle.THIN);

	        // col 0: Type, col 1: Particulars, col 2: UOM, col 3: Sap Code (read-only),
	        // col 4-15: months, col 16: Remarks, col 17: Id (hidden), col 18: Material Id (hidden)
	        List<String> innerHeaders = new ArrayList<>();
	        innerHeaders.add("Type");
	        innerHeaders.add("Particulars");
	        innerHeaders.add("UOM");
	        innerHeaders.add("Sap Code");

	        List<String> monthsList = getAcademicYearMonths(year);
	        innerHeaders.addAll(monthsList);

	        innerHeaders.add("Remarks");
	        innerHeaders.add("Id");
	        innerHeaders.add("Material Id");

	        if (isAfterSave) {
	            innerHeaders.add("Status");
	            innerHeaders.add("Error Description");
	        }

	        int currentRow = 0;
	        Row headerRow = sheet.createRow(currentRow++);
	        for (int col = 0; col < innerHeaders.size(); col++) {
	            Cell cell = headerRow.createCell(col);
	            cell.setCellValue(innerHeaders.get(col));
	            cell.setCellStyle(Utility.createBoldBorderedStyle(workbook));
	        }

	        for (ShutdownNormsValueDTO dto : dtoList) {
	            Row row = sheet.createRow(currentRow++);

	            List<Object> rowData = new ArrayList<>();
	            rowData.add(dto.getNormParameterTypeDisplayName());
	            rowData.add(dto.getProductName());
	            rowData.add(dto.getUOM());
	            rowData.add(dto.getSapCode());
	            rowData.add(dto.getApril());
	            rowData.add(dto.getMay());
	            rowData.add(dto.getJune());
	            rowData.add(dto.getJuly());
	            rowData.add(dto.getAugust());
	            rowData.add(dto.getSeptember());
	            rowData.add(dto.getOctober());
	            rowData.add(dto.getNovember());
	            rowData.add(dto.getDecember());
	            rowData.add(dto.getJanuary());
	            rowData.add(dto.getFebruary());
	            rowData.add(dto.getMarch());
	            rowData.add(dto.getRemarks());
	            rowData.add(dto.getId());
	            rowData.add(dto.getMaterialFkId());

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

	                // months at cols 4-15; remarks at col 16; all others locked gray
	                if (col >= 4 && col <= 15) {
	                    int monthNumber = getMonthNumberFromColumnIndexWithSapCode(col);
	                    if (activeMonths.contains(monthNumber)) {
	                        cell.setCellStyle(unlockedStyle);
	                    } else {
	                        cell.setCellStyle(lockedGrayStyle);
	                    }
	                } else if (col == 16) {
	                    cell.setCellStyle(unlockedStyle);
	                } else {
	                    cell.setCellStyle(lockedGrayStyle);
	                }
	            }
	        }

	        for (int i = 0; i < innerHeaders.size(); i++) {
	            sheet.autoSizeColumn(i);
	        }

	        sheet.setColumnHidden(17, true); // Id
	        sheet.setColumnHidden(18, true); // Material Id

	        sheet.protectSheet("password");

	        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
	        workbook.write(outputStream);
	        workbook.close();
	        return outputStream.toByteArray();

	    } catch (Exception e) {
	        e.printStackTrace();
	    }
	    return null;
	}

	// ref: importShutdownConsumptionByMaterialId | new method to include sap code column
	public AOPMessageVM importShutdownConsumptionByMaterialIdWithSapCode(String year, UUID plantFKId, String gradeId, MultipartFile file) {

	    try {
	        Plants plant = plantsRepository.findById(plantFKId).get();
	        List<ShutdownNormsValueDTO> data = null;
	        Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
	        Sites site = siteRepository.findById(plant.getSiteFkId()).get();
	        boolean ptaDmd = vertical.getName().equalsIgnoreCase("PTA") && site.getName().equalsIgnoreCase("DMD");
	        boolean staple = vertical.getName().equalsIgnoreCase("Staple");
	        if (ptaDmd || staple) {
	            data = readDMDShutdownConsumptionsWithSapCodePta(file.getInputStream(), plantFKId, year);
	        } else {
	            data = readShutdownConsumptionsWithSapCodePta(file.getInputStream(), plantFKId, year);
	        }
	        Map<String, Object> map = saveShutdownNormsDataByMaterialId(data);
	        List<ShutdownNormsValueDTO> retrievedList = (List<ShutdownNormsValueDTO>) map.get("data");

	        AOPMessageVM aopMessageVM = new AOPMessageVM();
	        if (retrievedList != null && retrievedList.size() > 0) {
	            byte[] fileByteArray = null;
	            if ((vertical.getName().equalsIgnoreCase("VCM") || vertical.getName().equalsIgnoreCase("Chemical")) && site.getName().equalsIgnoreCase("DMD")) {
	                fileByteArray = exportDMDShutdownConsumptionWithSapCode(year, plantFKId, true, retrievedList, gradeId);
	            } else {
	                fileByteArray = exportShutdownConsumption(year, plantFKId, true, retrievedList, gradeId);
	            }

	            String base64File = Base64.getEncoder().encodeToString(fileByteArray);
	            aopMessageVM.setData(base64File);
	            aopMessageVM.setCode(400);
	            aopMessageVM.setMessage("Partial data has been saved");
	        } else {
	            aopMessageVM.setCode(200);
	            aopMessageVM.setMessage("All data has been saved");
	        }

	        return aopMessageVM;
	    } catch (Exception e) {
	        e.printStackTrace();
	    }
	    return null;
	}

	public List<ShutdownNormsValueDTO> readDMDShutdownConsumptionsWithSapCodePta(InputStream inputStream, UUID plantFKId, String year) {
	    List<ShutdownNormsValueDTO> configList = new ArrayList<>();

	    Plants plant = plantsRepository.findById(plantFKId)
	            .orElseThrow(() -> new RuntimeException("Plant not found"));
	    Sites site = siteRepository.findById(plant.getSiteFkId())
	            .orElseThrow(() -> new RuntimeException("Site not found"));
	    Verticals vertical = verticalRepository.findById(plant.getVerticalFKId())
	            .orElseThrow(() -> new RuntimeException("Vertical not found"));

	    try (Workbook workbook = new XSSFWorkbook(inputStream)) {
	        Sheet sheet = workbook.getSheetAt(0);
	        if (sheet != null) {
	            Iterator<Row> rowIterator = sheet.iterator();

	            if (rowIterator.hasNext()) rowIterator.next(); // Skip header

	            while (rowIterator.hasNext()) {
	                Row row = rowIterator.next();
	                if (row.getPhysicalNumberOfCells() == 0) continue;

	                ShutdownNormsValueDTO dto = new ShutdownNormsValueDTO();
	                try {
	                    // col 0: Type, col 1: Particulars, col 2: UOM, col 3: Sap Code (read-only, skipped)
	                    dto.setNormParameterTypeDisplayName(getStringCellValue(row.getCell(0), dto));
	                    dto.setProductName(getStringCellValue(row.getCell(1), dto));
	                    dto.setUOM(getStringCellValue(row.getCell(2), dto));
	                    dto.setFinancialYear(year);

	                    dto.setApril(getNumericCellValue(row.getCell(4), dto));
	                    dto.setMay(getNumericCellValue(row.getCell(5), dto));
	                    dto.setJune(getNumericCellValue(row.getCell(6), dto));
	                    dto.setJuly(getNumericCellValue(row.getCell(7), dto));
	                    dto.setAugust(getNumericCellValue(row.getCell(8), dto));
	                    dto.setSeptember(getNumericCellValue(row.getCell(9), dto));
	                    dto.setOctober(getNumericCellValue(row.getCell(10), dto));
	                    dto.setNovember(getNumericCellValue(row.getCell(11), dto));
	                    dto.setDecember(getNumericCellValue(row.getCell(12), dto));
	                    dto.setJanuary(getNumericCellValue(row.getCell(13), dto));
	                    dto.setFebruary(getNumericCellValue(row.getCell(14), dto));
	                    dto.setMarch(getNumericCellValue(row.getCell(15), dto));

	                    dto.setRemarks(getStringCellValue(row.getCell(16), dto));
	                    dto.setId(getStringCellValue(row.getCell(17), dto));
	                    dto.setPlantFkId(plantFKId.toString());
	                    dto.setSiteFkId(site.getId().toString());
	                    dto.setVerticalFkId(vertical.getId().toString());
	                    dto.setMaterialFkId(getStringCellValue(row.getCell(18), dto));

	                } catch (Exception e) {
	                    e.printStackTrace();
	                    dto.setErrDescription(e.getMessage());
	                    dto.setSaveStatus("Failed");
	                }
	                configList.add(dto);
	            }
	        }
	    } catch (Exception e) {
	        e.printStackTrace();
	    }

	    return configList;
	}

	public List<ShutdownNormsValueDTO> readShutdownConsumptionsWithSapCodePta(InputStream inputStream, UUID plantFKId, String year) {
	    List<ShutdownNormsValueDTO> configList = new ArrayList<>();

	    Plants plant = plantsRepository.findById(plantFKId)
	        .orElseThrow(() -> new RuntimeException("Plant not found"));
	    Sites site = siteRepository.findById(plant.getSiteFkId())
	        .orElseThrow(() -> new RuntimeException("Site not found"));
	    Verticals vertical = verticalRepository.findById(plant.getVerticalFKId())
	        .orElseThrow(() -> new RuntimeException("Vertical not found"));

	    Set<Integer> activeMonths = new HashSet<>();

	    try (Workbook workbook = new XSSFWorkbook(inputStream)) {

	        List<Integer> shutdown = plantService.getShutdownMonths(plantFKId, "Shutdown", year, null);
	        if (shutdown != null) activeMonths.addAll(shutdown);

	        Sheet sheet = workbook.getSheetAt(0);
	        if (sheet != null) {
	            Iterator<Row> rowIterator = sheet.iterator();

	            if (rowIterator.hasNext()) rowIterator.next(); // Skip header

	            while (rowIterator.hasNext()) {
	                Row row = rowIterator.next();
	                if (row.getPhysicalNumberOfCells() == 0) continue;

	                ShutdownNormsValueDTO dto = new ShutdownNormsValueDTO();
	                try {
	                    // col 0: Type, col 1: Particulars, col 2: UOM, col 3: Sap Code (read-only, skipped)
	                    dto.setNormParameterTypeDisplayName(getStringCellValue(row.getCell(0), dto));
	                    dto.setProductName(getStringCellValue(row.getCell(1), dto));
	                    dto.setUOM(getStringCellValue(row.getCell(2), dto));
	                    dto.setFinancialYear(year);

	                    if (activeMonths.contains(4))  dto.setApril(getNumericCellValue(row.getCell(4), dto));
	                    if (activeMonths.contains(5))  dto.setMay(getNumericCellValue(row.getCell(5), dto));
	                    if (activeMonths.contains(6))  dto.setJune(getNumericCellValue(row.getCell(6), dto));
	                    if (activeMonths.contains(7))  dto.setJuly(getNumericCellValue(row.getCell(7), dto));
	                    if (activeMonths.contains(8))  dto.setAugust(getNumericCellValue(row.getCell(8), dto));
	                    if (activeMonths.contains(9))  dto.setSeptember(getNumericCellValue(row.getCell(9), dto));
	                    if (activeMonths.contains(10)) dto.setOctober(getNumericCellValue(row.getCell(10), dto));
	                    if (activeMonths.contains(11)) dto.setNovember(getNumericCellValue(row.getCell(11), dto));
	                    if (activeMonths.contains(12)) dto.setDecember(getNumericCellValue(row.getCell(12), dto));
	                    if (activeMonths.contains(1))  dto.setJanuary(getNumericCellValue(row.getCell(13), dto));
	                    if (activeMonths.contains(2))  dto.setFebruary(getNumericCellValue(row.getCell(14), dto));
	                    if (activeMonths.contains(3))  dto.setMarch(getNumericCellValue(row.getCell(15), dto));

	                    dto.setRemarks(getStringCellValue(row.getCell(16), dto));
	                    dto.setId(getStringCellValue(row.getCell(17), dto));
	                    dto.setPlantFkId(plantFKId.toString());
	                    dto.setSiteFkId(site.getId().toString());
	                    dto.setVerticalFkId(vertical.getId().toString());
	                    dto.setMaterialFkId(getStringCellValue(row.getCell(18), dto));

	                } catch (Exception e) {
	                    e.printStackTrace();
	                    dto.setErrDescription(e.getMessage());
	                    dto.setSaveStatus("Failed");
	                }
	                configList.add(dto);
	            }
	        }
	    } catch (Exception e) {
	        e.printStackTrace();
	    }

	    return configList;
	}
	
	public List<ShutdownNormsValueDTO> readShutdownConsumptionsWithSapCode(InputStream inputStream, UUID plantFKId, String year) {
		List<ShutdownNormsValueDTO> configList = new ArrayList<>();

		Plants plant = plantsRepository.findById(plantFKId)
			.orElseThrow(() -> new RuntimeException("Plant not found"));
		Sites site = siteRepository.findById(plant.getSiteFkId())
			.orElseThrow(() -> new RuntimeException("Site not found"));
		Verticals vertical = verticalRepository.findById(plant.getVerticalFKId())
			.orElseThrow(() -> new RuntimeException("Vertical not found"));

		Set<Integer> activeMonths = new HashSet<>();

		try (Workbook workbook = new XSSFWorkbook(inputStream)) {
			List<Integer> shutdown = plantService.getShutdownMonths(plantFKId, "Shutdown", year, null);
			if (shutdown != null) activeMonths.addAll(shutdown);

			Sheet sheet = workbook.getSheetAt(0);
			if (sheet != null) {
				Iterator<Row> rowIterator = sheet.iterator();

				if (rowIterator.hasNext()) rowIterator.next(); // Skip header

				while (rowIterator.hasNext()) {
					Row row = rowIterator.next();
					if (row.getPhysicalNumberOfCells() == 0) continue;

					ShutdownNormsValueDTO dto = new ShutdownNormsValueDTO();
					try {
						dto.setNormParameterTypeDisplayName(getStringCellValue(row.getCell(0), dto));
						dto.setProductName(getStringCellValue(row.getCell(1), dto));
						// col 2 = Sap Code: read-only, not stored
						dto.setUOM(getStringCellValue(row.getCell(3), dto));
						dto.setFinancialYear(year);

						if (activeMonths.contains(4))  dto.setApril(getNumericCellValue(row.getCell(4), dto));
						if (activeMonths.contains(5))  dto.setMay(getNumericCellValue(row.getCell(5), dto));
						if (activeMonths.contains(6))  dto.setJune(getNumericCellValue(row.getCell(6), dto));
						if (activeMonths.contains(7))  dto.setJuly(getNumericCellValue(row.getCell(7), dto));
						if (activeMonths.contains(8))  dto.setAugust(getNumericCellValue(row.getCell(8), dto));
						if (activeMonths.contains(9))  dto.setSeptember(getNumericCellValue(row.getCell(9), dto));
						if (activeMonths.contains(10)) dto.setOctober(getNumericCellValue(row.getCell(10), dto));
						if (activeMonths.contains(11)) dto.setNovember(getNumericCellValue(row.getCell(11), dto));
						if (activeMonths.contains(12)) dto.setDecember(getNumericCellValue(row.getCell(12), dto));
						if (activeMonths.contains(1))  dto.setJanuary(getNumericCellValue(row.getCell(13), dto));
						if (activeMonths.contains(2))  dto.setFebruary(getNumericCellValue(row.getCell(14), dto));
						if (activeMonths.contains(3))  dto.setMarch(getNumericCellValue(row.getCell(15), dto));

						dto.setRemarks(getStringCellValue(row.getCell(16), dto));
						dto.setId(getStringCellValue(row.getCell(17), dto));
						dto.setPlantFkId(plantFKId.toString());
						dto.setSiteFkId(site.getId().toString());
						dto.setVerticalFkId(vertical.getId().toString());
						dto.setMaterialFkId(getStringCellValue(row.getCell(18), dto));

					} catch (Exception e) {
						e.printStackTrace();
						dto.setErrDescription(e.getMessage());
						dto.setSaveStatus("Failed");
					}
					configList.add(dto);
				}
			}
		} catch (Exception e) {
			e.printStackTrace();
		}

		return configList;
	}

	public List<ShutdownNormsValueDTO> readDMDShutdownConsumptionsWithSapCode(InputStream inputStream, UUID plantFKId, String year) {
		List<ShutdownNormsValueDTO> configList = new ArrayList<>();
		Plants plant = plantsRepository.findById(plantFKId)
			.orElseThrow(() -> new RuntimeException("Plant not found"));
		Sites site = siteRepository.findById(plant.getSiteFkId())
			.orElseThrow(() -> new RuntimeException("Site not found"));
		Verticals vertical = verticalRepository.findById(plant.getVerticalFKId())
			.orElseThrow(() -> new RuntimeException("Vertical not found"));
		try (Workbook workbook = new XSSFWorkbook(inputStream)) {
			Sheet sheet = workbook.getSheetAt(0);
			if (sheet != null) {
				Iterator<Row> rowIterator = sheet.iterator();
				if (rowIterator.hasNext()) rowIterator.next(); // Skip header
				while (rowIterator.hasNext()) {
					Row row = rowIterator.next();
					if (row.getPhysicalNumberOfCells() == 0) continue;
					ShutdownNormsValueDTO dto = new ShutdownNormsValueDTO();
					try {
						dto.setNormParameterTypeDisplayName(getStringCellValue(row.getCell(0), dto));
						// col 1 = SAP MAT Code: read-only, not stored
						dto.setProductName(getStringCellValue(row.getCell(2), dto));
						dto.setUOM(getStringCellValue(row.getCell(3), dto));
						dto.setFinancialYear(year);
						dto.setApril(getNumericCellValue(row.getCell(4), dto));
						dto.setMay(getNumericCellValue(row.getCell(5), dto));
						dto.setJune(getNumericCellValue(row.getCell(6), dto));
						dto.setJuly(getNumericCellValue(row.getCell(7), dto));
						dto.setAugust(getNumericCellValue(row.getCell(8), dto));
						dto.setSeptember(getNumericCellValue(row.getCell(9), dto));
						dto.setOctober(getNumericCellValue(row.getCell(10), dto));
						dto.setNovember(getNumericCellValue(row.getCell(11), dto));
						dto.setDecember(getNumericCellValue(row.getCell(12), dto));
						dto.setJanuary(getNumericCellValue(row.getCell(13), dto));
						dto.setFebruary(getNumericCellValue(row.getCell(14), dto));
						dto.setMarch(getNumericCellValue(row.getCell(15), dto));
						dto.setRemarks(getStringCellValue(row.getCell(16), dto));
						dto.setId(getStringCellValue(row.getCell(17), dto));
						dto.setPlantFkId(plantFKId.toString());
						dto.setSiteFkId(site.getId().toString());
						dto.setVerticalFkId(vertical.getId().toString());
						dto.setMaterialFkId(getStringCellValue(row.getCell(18), dto));
					} catch (Exception e) {
						e.printStackTrace();
						dto.setErrDescription(e.getMessage());
						dto.setSaveStatus("Failed");
					}
					configList.add(dto);
				}
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
		return configList;
	}


	

	public static Boolean getBooleanCellValue(Cell cell, ShutdownNormsValueDTO dto) {
		if (cell == null)
			return null;

		CellType type = cell.getCellType();
		if (type == CellType.FORMULA) {
			type = cell.getCachedFormulaResultType();
		}

		switch (type) {
			case BOOLEAN:
				return cell.getBooleanCellValue();
			case STRING:
				String text = cell.getStringCellValue().trim().toLowerCase();
				if ("true".equals(text))
					return true;
				if ("false".equals(text))
					return false;
				return null;
			case NUMERIC:
				double num = cell.getNumericCellValue();
				if (num == 1.0)
					return true;
				if (num == 0.0)
					return false;
				return null;
			case BLANK:
			case _NONE:
			default:
				return null;
		}
	}


}
