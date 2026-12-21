package com.wks.caseengine.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import jakarta.transaction.Transactional;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.wks.caseengine.dto.CalculatedConsumptionNormsDTO;
import com.wks.caseengine.dto.ShutdownNormsValueDTO;
import com.wks.caseengine.dto.AOPConsumptionNormDTO;
import com.wks.caseengine.entity.AOPConsumptionNorm;
import com.wks.caseengine.entity.AopCalculation;
import com.wks.caseengine.entity.Plants;
import com.wks.caseengine.entity.ScreenMapping;
import com.wks.caseengine.entity.Sites;
import com.wks.caseengine.entity.Verticals;
import com.wks.caseengine.exception.RestInvalidArgumentException;
import com.wks.caseengine.message.vm.AOPMessageVM;
import com.wks.caseengine.repository.AOPConsumptionNormRepository;
import com.wks.caseengine.repository.AopCalculationRepository;
import com.wks.caseengine.repository.PlantsRepository;
import com.wks.caseengine.repository.ScreenMappingRepository;
import com.wks.caseengine.repository.SiteRepository;
import com.wks.caseengine.repository.VerticalsRepository;
import com.wks.caseengine.utility.Utility;

import javax.sql.DataSource;

import java.io.ByteArrayOutputStream;
import java.sql.CallableStatement;
import java.sql.SQLException;
import java.sql.Connection;



@Service
public class AOPConsumptionNormServiceImpl implements AOPConsumptionNormService {

	@Autowired
	private AOPConsumptionNormRepository aOPConsumptionNormRepository;

	@PersistenceContext
	private EntityManager entityManager;

	@Autowired
	private PlantsRepository plantsRepository;

	@Autowired
	private SiteRepository siteRepository;

	@Autowired
	private VerticalsRepository verticalRepository;
	
	private DataSource dataSource;
	
	@Autowired
	private AopCalculationRepository aopCalculationRepository;
	
	@Autowired
	private ScreenMappingRepository screenMappingRepository;
	
	// Inject or set your DataSource (e.g., via constructor or setter)
		public AOPConsumptionNormServiceImpl(DataSource dataSource) {
			this.dataSource = dataSource;
		}

	@Override
	public AOPMessageVM getAOPConsumptionNorm(String plantId, String year,String gradeId) {
		AOPMessageVM aopMessageVM = new AOPMessageVM();
		Plants plant = plantsRepository.findById(UUID.fromString(plantId)).get();
		Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
		Sites site = siteRepository.findById(plant.getSiteFkId()).get();
		Boolean elastomer = vertical.getName().equalsIgnoreCase("ELASTOMER") && site.getName().equalsIgnoreCase("JMD") && plant.getName().equalsIgnoreCase("HIIR");
	    boolean pvc= vertical.getName().equalsIgnoreCase("PVC") && (site.getName().equalsIgnoreCase("VMD") || site.getName().equalsIgnoreCase("DMD") || site.getName().equalsIgnoreCase("HMD"));
		boolean elastomerhmdsbr = vertical.getName().equalsIgnoreCase("ELASTOMER") && site.getName().equalsIgnoreCase("HMD") && plant.getName().equalsIgnoreCase("SBR");
		boolean staple = vertical.getName().equalsIgnoreCase("STAPLE");
		boolean filament = vertical.getName().equalsIgnoreCase("Filament");
		boolean chemical = vertical.getName().equalsIgnoreCase("Chemical");
		boolean ptapmdpia = vertical.getName().equalsIgnoreCase("PTA") && site.getName().equalsIgnoreCase("pmd") && plant.getName().equalsIgnoreCase("pia");
		boolean pcgSSHAndDEA = vertical.getName().equalsIgnoreCase("PCG") && plant.getName().equalsIgnoreCase("SSH_DEA");
		boolean hasSuperType = pcgSSHAndDEA;
		Boolean withGrade=false;
		boolean elastomerHmdpbr3 = vertical.getName().equalsIgnoreCase("ELASTOMER") && site.getName().equalsIgnoreCase("HMD") && plant.getName().equalsIgnoreCase("PBR3");
		boolean elastomerVmd = vertical.getName().equalsIgnoreCase("ELASTOMER") && site.getName().equalsIgnoreCase("VMD");
		if(elastomerhmdsbr || pvc) {
			withGrade=true;
		}
		try {
			List<Object[]> resultList =null;
			 if(vertical.getName().equalsIgnoreCase("CRACKER")) {
				List<Object[]> obj=getOverallConsumptionData(plantId,year);
				return getData(obj, plantId, year);
			}
			 if(vertical.getName().equalsIgnoreCase("VCM") || vertical.getName().equalsIgnoreCase("PTA") || vertical.getName().equalsIgnoreCase("Chemical")){
				 String procedureName = vertical.getName()+"_"+site.getName()+"_"+"GetAOPConsumptionNorms";
				 resultList= findByYearAndPlantId(year, UUID.fromString(plantId) ,  procedureName);
			}
			else if(elastomerhmdsbr) { 
				String procedureName = vertical.getName()+"_"+site.getName()+"_"+"OverAllConsumtionGrade";
				resultList = findByYearAndPlantIdAndGrade(year, vertical.getId(), site.getId(), UUID.fromString(plantId), procedureName);
			}
			else {
				resultList = getAOPConsumptionNormDataFromView(year, UUID.fromString(plantId),gradeId);
			}
			 
			List<AOPConsumptionNormDTO> aOPConsumptionNormDTOList = new ArrayList<>();

			for (Object[] row : resultList) {
				AOPConsumptionNormDTO dto = new AOPConsumptionNormDTO();

				dto.setId(row[0] != null ? row[0].toString() : null);
				dto.setSiteFkId(row[1] != null ? row[1].toString() : null);
				dto.setVerticalFkId(row[2] != null ? row[2].toString() : null);
				dto.setAopCaseId(row[3] != null ? row[3].toString() : null);
				dto.setAopStatus(row[4] != null ? row[4].toString() : null);
				dto.setAopRemarks(row[5] != null ? row[5].toString() : null);
				if(vertical.getName().equalsIgnoreCase("PE") || vertical.getName().equalsIgnoreCase("PP") || vertical.getName().equalsIgnoreCase("PET") || withGrade || pvc || elastomer) {
					if(elastomerhmdsbr) { 
						dto.setGradeId(row[6] != null ? row[6].toString() : null);
					}
					else {dto.setGradeId(gradeId); }
					
					dto.setMaterialFkId(row[7] != null ? row[7].toString() : null);
					dto.setJan(row[8] != null ? Double.valueOf(row[8].toString()) : null);
					dto.setFeb(row[9] != null ? Double.valueOf(row[9].toString()) : null);
					dto.setMarch(row[10] != null ? Double.valueOf(row[10].toString()) : null);
					dto.setApril(row[11] != null ? Double.valueOf(row[11].toString()) : null);
					dto.setMay(row[12] != null ? Double.valueOf(row[12].toString()) : null);
					dto.setJune(row[13] != null ? Double.valueOf(row[13].toString()) : null);
					dto.setJuly(row[14] != null ? Double.valueOf(row[14].toString()) : null);
					dto.setAug(row[15] != null ? Double.valueOf(row[15].toString()) : null);
					dto.setSep(row[16] != null ? Double.valueOf(row[16].toString()) : null);
					dto.setOct(row[17] != null ? Double.valueOf(row[17].toString()) : null);
					dto.setNov(row[18] != null ? Double.valueOf(row[18].toString()) : null);
					dto.setDec(row[19] != null ? Double.valueOf(row[19].toString()) : null);
					dto.setAopYear(row[20] != null ? row[20].toString() : null);
					dto.setPlantFkId(row[21] != null ? row[21].toString() : null);
					dto.setNormParameterTypeDisplayName(row[22] != null ? row[22].toString() : null);
					dto.setUOM(row[23] != null ? row[23].toString() : null);
					dto.setIsEditable(row[24] != null ? Boolean.valueOf(row[24].toString()) : null);
					dto.setProductName(row[25] != null ? row[25].toString() : null);

					if(elastomerhmdsbr) {
						dto.setWtAverage(row[26] != null ? Double.parseDouble(row[26].toString()) : null);
					}
				}else {
					dto.setMaterialFkId(row[6] != null ? row[6].toString() : null);
					dto.setJan(row[7] != null ? Double.valueOf(row[7].toString()) : null);
					dto.setFeb(row[8] != null ? Double.valueOf(row[8].toString()) : null);
					dto.setMarch(row[9] != null ? Double.valueOf(row[9].toString()) : null);
					dto.setApril(row[10] != null ? Double.valueOf(row[10].toString()) : null);
					dto.setMay(row[11] != null ? Double.valueOf(row[11].toString()) : null);
					dto.setJune(row[12] != null ? Double.valueOf(row[12].toString()) : null);
					dto.setJuly(row[13] != null ? Double.valueOf(row[13].toString()) : null);
					dto.setAug(row[14] != null ? Double.valueOf(row[14].toString()) : null);
					dto.setSep(row[15] != null ? Double.valueOf(row[15].toString()) : null);
					dto.setOct(row[16] != null ? Double.valueOf(row[16].toString()) : null);
					dto.setNov(row[17] != null ? Double.valueOf(row[17].toString()) : null);
					dto.setDec(row[18] != null ? Double.valueOf(row[18].toString()) : null);
					dto.setAopYear(row[19] != null ? row[19].toString() : null);
					dto.setPlantFkId(row[20] != null ? row[20].toString() : null);
					dto.setNormParameterTypeDisplayName(row[21] != null ? row[21].toString() : null);
					dto.setUOM(row[22] != null ? row[22].toString() : null);
					dto.setIsEditable(row[23] != null ? Boolean.valueOf(row[23].toString()) : null);
					dto.setProductName(row[24] != null ? row[24].toString() : null);
					if(staple || filament){
					dto.setSapCode(row[25] != null ? row[25].toString() : "");
					}
					if(vertical.getName().equalsIgnoreCase("VCM") || vertical.getName().equalsIgnoreCase("PTA") || vertical.getName().equalsIgnoreCase("Chemical") || elastomerHmdpbr3 || elastomerVmd) {
						dto.setWtAverage(row[25] != null ? Double.parseDouble(row[25].toString()) : null);
						
					}
					if(chemical || ptapmdpia) {
						dto.setSapCode(row[26] != null ? row[26].toString() : "");
					}
					if(vertical.getName().equalsIgnoreCase("CRUDE") || vertical.getName().equalsIgnoreCase("MEROX") || vertical.getName().equalsIgnoreCase("Coker") || vertical.getName().equalsIgnoreCase("VGOHT") || vertical.getName().equalsIgnoreCase("FCC") || vertical.getName().equalsIgnoreCase("RefineryUtility")) {
						dto.setSapCode(row[25] != null ? row[25].toString() : "");
					}
					if(vertical.getName().equalsIgnoreCase("PCG")) {
						dto.setSapCode(row[26] != null ? row[26].toString() : "");
					}
					if(vertical.getName().equalsIgnoreCase("MEROX")) {
						dto.setLastFy(row[26] != null ? Double.valueOf(row[26].toString()) : null);
					}
					if(hasSuperType) {
						dto.setNormParameterSuperTypeDisplayName(row[27] != null ? row[27].toString() : null);
					}
				}

				// apply grade filter for elastomerhmdsbr
				if(elastomerhmdsbr) {  
					if(gradeId==null || gradeId.isEmpty())  {
						continue;
					}
					 if(!gradeId.equalsIgnoreCase(dto.getGradeId())) {
						continue;
					}
				}
					
				
				aOPConsumptionNormDTOList.add(dto);
			}
			Map<String, Object> map = new HashMap<>(); 
			
			List<AopCalculation> aopCalculation=aopCalculationRepository.findByPlantIdAndAopYearAndCalculationScreen(UUID.fromString(plantId),year,"consumption-aop");
			map.put("aopConsumptionNormDTOList", aOPConsumptionNormDTOList);
			map.put("aopCalculation", aopCalculation);
			aopMessageVM.setCode(200);
			aopMessageVM.setData(map);
			aopMessageVM.setMessage("Data fetched successfully");
			return aopMessageVM;
		} catch (IllegalArgumentException e) {
			e.printStackTrace();
			throw new RestInvalidArgumentException("Invalid UUID format for Plant ID", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}

	@Override
	public AOPMessageVM getAOPConsumptionNormWithYTD(String plantId, String year,String gradeId) {
		AOPMessageVM aopMessageVM = new AOPMessageVM();
		Plants plant = plantsRepository.findById(UUID.fromString(plantId)).get();
		Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
		Sites site = siteRepository.findById(plant.getSiteFkId()).get();
		
		try {
			List<Object[]> resultList =null;
			String procedureName = vertical.getName()+"_"+site.getName()+"_"+"AOPConsumptionNorms";
			
			if(gradeId!=null && !gradeId.isEmpty()) {
				resultList= findByYearAndPlantIdAndGradeId(year, UUID.fromString(plantId), gradeId, procedureName);
			} else {
				resultList= findByYearAndPlantId(year, UUID.fromString(plantId) ,  procedureName);
			}
			 
			List<AOPConsumptionNormDTO> aOPConsumptionNormDTOList = new ArrayList<>();

			for (Object[] row : resultList) {
				AOPConsumptionNormDTO dto = new AOPConsumptionNormDTO();

				dto.setId(row[0] != null ? row[0].toString() : null);
				dto.setSiteFkId(row[1] != null ? row[1].toString() : null);
				dto.setVerticalFkId(row[2] != null ? row[2].toString() : null);
				dto.setAopCaseId(row[3] != null ? row[3].toString() : null);
				dto.setAopStatus(row[4] != null ? row[4].toString() : null);
				dto.setAopRemarks(row[5] != null ? row[5].toString() : null);
				
				
					
					dto.setMaterialFkId(row[6] != null ? row[6].toString() : null);
					dto.setJan(row[7] != null ? Double.valueOf(row[7].toString()) : null);
					dto.setFeb(row[8] != null ? Double.valueOf(row[8].toString()) : null);
					dto.setMarch(row[9] != null ? Double.valueOf(row[9].toString()) : null);
					dto.setApril(row[10] != null ? Double.valueOf(row[10].toString()) : null);
					dto.setMay(row[11] != null ? Double.valueOf(row[11].toString()) : null);
					dto.setJune(row[12] != null ? Double.valueOf(row[12].toString()) : null);
					dto.setJuly(row[13] != null ? Double.valueOf(row[13].toString()) : null);
					dto.setAug(row[14] != null ? Double.valueOf(row[14].toString()) : null);
					dto.setSep(row[15] != null ? Double.valueOf(row[15].toString()) : null);
					dto.setOct(row[16] != null ? Double.valueOf(row[16].toString()) : null);
					dto.setNov(row[17] != null ? Double.valueOf(row[17].toString()) : null);
					dto.setDec(row[18] != null ? Double.valueOf(row[18].toString()) : null);
					dto.setAopYear(row[19] != null ? row[19].toString() : null);
					dto.setPlantFkId(row[20] != null ? row[20].toString() : null);
					dto.setNormParameterTypeDisplayName(row[21] != null ? row[21].toString() : null);
					dto.setUOM(row[22] != null ? row[22].toString() : null);
					dto.setIsEditable(row[23] != null ? Boolean.valueOf(row[23].toString()) : null);
					dto.setProductName(row[24] != null ? row[24].toString() : null);
					dto.setSapCode(row[25] != null ? row[25].toString() : "");
					dto.setYtd(row[26] != null ? Double.valueOf(row[26].toString()) : null);
		
				aOPConsumptionNormDTOList.add(dto);
			}
			Map<String, Object> map = new HashMap<>(); 
			
			List<AopCalculation> aopCalculation=aopCalculationRepository.findByPlantIdAndAopYearAndCalculationScreen(UUID.fromString(plantId),year,"consumption-aop");
			map.put("aopConsumptionNormDTOList", aOPConsumptionNormDTOList);
			map.put("aopCalculation", aopCalculation);
			aopMessageVM.setCode(200);
			aopMessageVM.setData(map);
			aopMessageVM.setMessage("Data fetched successfully");
			return aopMessageVM;
		} catch (IllegalArgumentException e) {
			e.printStackTrace();
			throw new RestInvalidArgumentException("Invalid UUID format for Plant ID", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}



	
	
	public List<Object[]> findByYearAndPlantId(String aopYear, UUID plantId, String procedureName) {
		try {

			String sql = "EXEC " + "[" + procedureName + "]"
					+ " @PlantId = :plantId, @FinYear = :aopYear";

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

	public List<Object[]> findByYearAndPlantIdAndGradeId(String aopYear, UUID plantId, String gradeId, String procedureName) {
		try {

			String sql = "EXEC " + "[" + procedureName + "]"
					+ " @PlantId = :plantId, @FinYear = :aopYear, @GradeId = :gradeId";

			Query query = entityManager.createNativeQuery(sql);
			query.setParameter("plantId", plantId);
			query.setParameter("aopYear", aopYear);
			query.setParameter("gradeId", gradeId);
			return query.getResultList();
		} catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format for Plant ID", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}

	public List<Object[]> findByYearAndPlantIdAndGrade(String aopYear,  UUID verticalId, UUID siteId, UUID plantId, String procedureName) {
		try {
			String sql = "EXEC " + "[" + procedureName + "]"
					+ " @PlantId = :plantId,  @verticalId = :verticalId, @siteId = :siteId, @aopYear = :aopYear";

			Query query = entityManager.createNativeQuery(sql);
			query.setParameter("plantId", plantId);
			query.setParameter("aopYear", aopYear);
			query.setParameter("verticalId", verticalId);
			query.setParameter("siteId", siteId);
			return query.getResultList();
		}
		catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format for Plant ID", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}
	public byte[] exportOverallConsumption(String year, UUID plantFKId, boolean isAfterSave, List<AOPConsumptionNormDTO> dtoList) {
		try {
			AOPMessageVM gradesVM = getConsumptionAOPGrades(year, plantFKId.toString());
			List<Map<String, String>> gradeInfoList = extractGradeInfo(gradesVM);
			Workbook workbook = new XSSFWorkbook();
			CellStyle lockedStyle = Utility.createLockedStyle(workbook);
			CellStyle unlockedStyle = Utility.createUnlockedStyle(workbook);

			for (Map<String, String> gradeInfo : gradeInfoList) {
				
				String currentGradeId = gradeInfo.get("gradeId");
				String sheetName = Utility.sanitizeSheetName(gradeInfo.get("displayName"));
				
				AOPMessageVM aopMessageVM =null;
				List<AOPConsumptionNormDTO> currentDtoList = new ArrayList<>();
				List<Boolean> isEditable = new ArrayList<>();
				if(!isAfterSave){
					 aopMessageVM = getAOPConsumptionNorm( plantFKId.toString(),year, currentGradeId);
				}
				if (aopMessageVM!=null && aopMessageVM.getData() != null) {
					
					Map<String, Object> responseMap = (Map<String, Object>) aopMessageVM.getData();
					currentDtoList = (List<AOPConsumptionNormDTO>) responseMap.get("aopConsumptionNormDTOList");
				} else if (isAfterSave) {
					currentDtoList = dtoList.stream()
				            .filter(dto -> currentGradeId.equals(dto.getGradeId()))
				            .collect(Collectors.toList()); 
				} else {
                    continue; 
                }
                
				Sheet sheet = workbook.createSheet(sheetName);
				int currentRow = 0;

				List<List<Object>> rows = new ArrayList<>();
				for (AOPConsumptionNormDTO dto : currentDtoList) {
					List<Object> list = new ArrayList<>();
					list.add(dto.getNormParameterTypeDisplayName());
					list.add(dto.getProductName());
					list.add(dto.getUOM());
					list.add(dto.getApril());
					list.add(dto.getMay());
					list.add(dto.getJune());
					list.add(dto.getJuly());
					list.add(dto.getAug());
					list.add(dto.getSep());
					list.add(dto.getOct());
					list.add(dto.getNov());
					list.add(dto.getDec());
					list.add(dto.getJan());
					list.add(dto.getFeb());
					list.add(dto.getMarch());
					list.add(dto.getId()); 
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
				innerHeaders.add("Id");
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
						
						if (isRowEditable) {
							cell.setCellStyle(unlockedStyle);
						} else {
							cell.setCellStyle(lockedStyle);
						}
					}
				}
				sheet.setColumnHidden(15, true);
				
			} 
			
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
	public byte[] exportOverallConsumptionWithoutGrades(String year, UUID plantFKId, boolean isAfterSave, List<AOPConsumptionNormDTO> dtoList) {
		try {
	
			Workbook workbook = new XSSFWorkbook();
			CellStyle lockedStyle = Utility.createLockedStyle(workbook);
			CellStyle unlockedStyle = Utility.createUnlockedStyle(workbook);

			
				
			
				String sheetName = Utility.sanitizeSheetName("Overall Consumption");
				
				AOPMessageVM aopMessageVM =null;
				List<AOPConsumptionNormDTO> currentDtoList = new ArrayList<>();
				List<Boolean> isEditable = new ArrayList<>();
				if(!isAfterSave){
					 aopMessageVM = getAOPConsumptionNorm( plantFKId.toString(),year, null);
				}
				if (aopMessageVM!=null && aopMessageVM.getData() != null) {
					
					Map<String, Object> responseMap = (Map<String, Object>) aopMessageVM.getData();
					currentDtoList = (List<AOPConsumptionNormDTO>) responseMap.get("aopConsumptionNormDTOList");
				} else if (isAfterSave) {
					currentDtoList = dtoList.stream()
				            .collect(Collectors.toList()); 
				} 
                
				Sheet sheet = workbook.createSheet(sheetName);
				int currentRow = 0;

				List<List<Object>> rows = new ArrayList<>();
				for (AOPConsumptionNormDTO dto : currentDtoList) {
					List<Object> list = new ArrayList<>();
					list.add(dto.getNormParameterTypeDisplayName());
					list.add(dto.getProductName());
					list.add(dto.getUOM());
					list.add(dto.getApril());
					list.add(dto.getMay());
					list.add(dto.getJune());
					list.add(dto.getJuly());
					list.add(dto.getAug());
					list.add(dto.getSep());
					list.add(dto.getOct());
					list.add(dto.getNov());
					list.add(dto.getDec());
					list.add(dto.getJan());
					list.add(dto.getFeb());
					list.add(dto.getMarch());
					list.add(dto.getId()); 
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
				innerHeaders.add("Id");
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
						
						if (isRowEditable) {
							cell.setCellStyle(unlockedStyle);
						} else {
							cell.setCellStyle(lockedStyle);
						}
					}
				}
				sheet.setColumnHidden(15, true);
				
			
			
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
	public byte[] exportOverallConsumptionWithYTD(String year, UUID plantFKId, boolean isAfterSave, List<AOPConsumptionNormDTO> dtoList) {
		try {

			Plants plants = plantsRepository.findById(plantFKId).get();
			Sites sites = siteRepository.findById(plants.getSiteFkId()).get();
			Verticals verticals = verticalRepository.findById(plants.getVerticalFKId()).get();

			boolean filament = verticals.getName().equals("Filament");
			boolean staple = verticals.getName().equals("Staple");
		
			if(filament || staple) {
				// seperate method to include sap code column
				return exportOverallConsumptionWithYTDAndSAPCode(year, plantFKId, isAfterSave, dtoList);
			}

			Workbook workbook = new XSSFWorkbook();
			CellStyle lockedStyle = Utility.createLockedStyle(workbook);
			CellStyle unlockedStyle = Utility.createUnlockedStyle(workbook);

			String sheetName = Utility.sanitizeSheetName("Overall Consumption");

			AOPMessageVM aopMessageVM = null;
			List<AOPConsumptionNormDTO> currentDtoList = new ArrayList<>();
			List<Boolean> isEditable = new ArrayList<>();
			if (!isAfterSave) {
				aopMessageVM = getAOPConsumptionNormWithYTD(plantFKId.toString(), year, null);
			}
			if (aopMessageVM != null && aopMessageVM.getData() != null) {
				Map<String, Object> responseMap = (Map<String, Object>) aopMessageVM.getData();
				currentDtoList = (List<AOPConsumptionNormDTO>) responseMap.get("aopConsumptionNormDTOList");
			} else if (isAfterSave) {
				currentDtoList = dtoList.stream().collect(Collectors.toList());
			}

			Sheet sheet = workbook.createSheet(sheetName);
			int currentRow = 0;

			List<List<Object>> rows = new ArrayList<>();
			for (AOPConsumptionNormDTO dto : currentDtoList) {
				List<Object> list = new ArrayList<>();
				list.add(dto.getNormParameterTypeDisplayName());
				list.add(dto.getProductName());
				list.add(dto.getUOM());
				list.add(dto.getApril());
				list.add(dto.getMay());
				list.add(dto.getJune());
				list.add(dto.getJuly());
				list.add(dto.getAug());
				list.add(dto.getSep());
				list.add(dto.getOct());
				list.add(dto.getNov());
				list.add(dto.getDec());
				list.add(dto.getJan());
				list.add(dto.getFeb());
				list.add(dto.getMarch());
				list.add(dto.getYtd());
				list.add(dto.getId());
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
			innerHeaders.add("YTD");
			innerHeaders.add("Id");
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

					if (isRowEditable) {
						cell.setCellStyle(unlockedStyle);
					} else {
						cell.setCellStyle(lockedStyle);
					}
				}
			}
			// YTD is at index 15; Id shifts to index 16 — hide the Id column
			sheet.setColumnHidden(16, true);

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

	// ref: exportOverallConsumptionWithYTD | new method to include sap code column
	@Override
	public byte[] exportOverallConsumptionWithYTDAndSAPCode(String year, UUID plantFKId, boolean isAfterSave, List<AOPConsumptionNormDTO> dtoList) {
		try {
			Workbook workbook = new XSSFWorkbook();
			CellStyle lockedStyle = Utility.createLockedStyle(workbook);
			CellStyle unlockedStyle = Utility.createUnlockedStyle(workbook);

			String sheetName = Utility.sanitizeSheetName("Overall Consumption");

			AOPMessageVM aopMessageVM = null;
			List<AOPConsumptionNormDTO> currentDtoList = new ArrayList<>();
			List<Boolean> isEditable = new ArrayList<>();
			if (!isAfterSave) {
				aopMessageVM = getAOPConsumptionNormWithYTD(plantFKId.toString(), year, null);
			}
			if (aopMessageVM != null && aopMessageVM.getData() != null) {
				Map<String, Object> responseMap = (Map<String, Object>) aopMessageVM.getData();
				currentDtoList = (List<AOPConsumptionNormDTO>) responseMap.get("aopConsumptionNormDTOList");
			} else if (isAfterSave) {
				currentDtoList = dtoList.stream().collect(Collectors.toList());
			}

			Sheet sheet = workbook.createSheet(sheetName);
			int currentRow = 0;

			List<List<Object>> rows = new ArrayList<>();
			for (AOPConsumptionNormDTO dto : currentDtoList) {
				List<Object> list = new ArrayList<>();
				list.add(dto.getNormParameterTypeDisplayName());
				list.add(dto.getSapCode());
				list.add(dto.getProductName());
				list.add(dto.getUOM());
				list.add(dto.getApril());
				list.add(dto.getMay());
				list.add(dto.getJune());
				list.add(dto.getJuly());
				list.add(dto.getAug());
				list.add(dto.getSep());
				list.add(dto.getOct());
				list.add(dto.getNov());
				list.add(dto.getDec());
				list.add(dto.getJan());
				list.add(dto.getFeb());
				list.add(dto.getMarch());
				list.add(dto.getYtd());
				list.add(dto.getId());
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
			List<String> monthsList = Utility.getAcademicYearMonths(year);
			innerHeaders.addAll(monthsList);
			innerHeaders.add("YTD");
			innerHeaders.add("Id");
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

					if (isRowEditable) {
						cell.setCellStyle(unlockedStyle);
					} else {
						cell.setCellStyle(lockedStyle);
					}
				}
			}
			// SAP MAT Code shifts Id to index 17 — hide the Id column
			sheet.setColumnHidden(17, true);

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

	// ref: exportOverallConsumptionWithYTD | grade wise export, one tab per grade
	@Override
	@SuppressWarnings("unchecked")
	public byte[] exportGradeWiseConsumptionWithYTD(String year, UUID plantFKId) {
		try (Workbook workbook = new XSSFWorkbook()) {
			Plants plants = plantsRepository.findById(plantFKId).get();
			Verticals verticals = verticalRepository.findById(plants.getVerticalFKId()).get();
			boolean includeSapCode = "Filament".equals(verticals.getName()) || "Staple".equals(verticals.getName());

			CellStyle lockedStyle = Utility.createLockedStyle(workbook);
			CellStyle unlockedStyle = Utility.createUnlockedStyle(workbook);
			CellStyle headerStyle = Utility.createBoldBorderedStyle(workbook);
			// ensure thin borders on all four sides for data and header cells
			for (CellStyle s : new CellStyle[] { lockedStyle, unlockedStyle, headerStyle }) {
				s.setBorderTop(BorderStyle.THIN);
				s.setBorderBottom(BorderStyle.THIN);
				s.setBorderLeft(BorderStyle.THIN);
				s.setBorderRight(BorderStyle.THIN);
			}

			AOPMessageVM gradesVM = getProposedAOPGrades(year, plantFKId.toString());
			List<Map<String, Object>> gradeList = new ArrayList<>();
			if (gradesVM != null && gradesVM.getData() instanceof List) {
				gradeList = (List<Map<String, Object>>) gradesVM.getData();
			}

			Set<String> usedSheetNames = new HashSet<>();
			for (Map<String, Object> grade : gradeList) {
				String gradeId = String.valueOf(grade.get("gradeId"));
				String displayName = grade.get("DisplayName") != null ? grade.get("DisplayName").toString() : gradeId;

				// unique, valid excel sheet name (max 31 chars)
				String baseName = Utility.sanitizeSheetName(displayName);
				String sheetName = baseName;
				int suffix = 1;
				while (!usedSheetNames.add(sheetName.toLowerCase())) {
					String suffixStr = "_" + suffix++;
					int maxBase = Math.max(0, 31 - suffixStr.length());
					sheetName = (baseName.length() > maxBase ? baseName.substring(0, maxBase) : baseName) + suffixStr;
				}

				List<AOPConsumptionNormDTO> currentDtoList = new ArrayList<>();
				AOPMessageVM vm = getAOPConsumptionNormWithYTD(plantFKId.toString(), year, gradeId);
				if (vm != null && vm.getData() != null) {
					Map<String, Object> responseMap = (Map<String, Object>) vm.getData();
					List<AOPConsumptionNormDTO> fetched = (List<AOPConsumptionNormDTO>) responseMap
							.get("aopConsumptionNormDTOList");
					if (fetched != null) {
						currentDtoList = fetched;
					}
				}

				Sheet sheet = workbook.createSheet(sheetName);

				List<String> headers = new ArrayList<>();
				headers.add("Type");
				if (includeSapCode) {
					headers.add("SAP MAT Code");
				}
				headers.add("Particulars");
				headers.add(includeSapCode ? "UOM / MT" : "UOM");
				headers.addAll(Utility.getAcademicYearMonths(year));
				headers.add("YTD");
				headers.add("Id");

				int[] maxLen = new int[headers.size()];
				Row headerRow = sheet.createRow(0);
				for (int col = 0; col < headers.size(); col++) {
					Cell cell = headerRow.createCell(col);
					cell.setCellValue(headers.get(col));
					cell.setCellStyle(headerStyle);
					// bold header text is slightly wider
					maxLen[col] = headers.get(col).length() + 2;
				}

				int currentRow = 1;
				for (AOPConsumptionNormDTO dto : currentDtoList) {
					List<Object> rowData = new ArrayList<>();
					rowData.add(dto.getNormParameterTypeDisplayName());
					if (includeSapCode) {
						rowData.add(dto.getSapCode());
					}
					rowData.add(dto.getProductName());
					rowData.add(dto.getUOM());
					rowData.add(dto.getApril());
					rowData.add(dto.getMay());
					rowData.add(dto.getJune());
					rowData.add(dto.getJuly());
					rowData.add(dto.getAug());
					rowData.add(dto.getSep());
					rowData.add(dto.getOct());
					rowData.add(dto.getNov());
					rowData.add(dto.getDec());
					rowData.add(dto.getJan());
					rowData.add(dto.getFeb());
					rowData.add(dto.getMarch());
					rowData.add(dto.getYtd());
					rowData.add(dto.getId());

					boolean isRowEditable = dto.getIsEditable() == null || dto.getIsEditable();
					Row row = sheet.createRow(currentRow++);
					for (int col = 0; col < rowData.size(); col++) {
						Cell cell = row.createCell(col);
						Object value = rowData.get(col);
						if (value instanceof Number) {
							cell.setCellValue(((Number) value).doubleValue());
							maxLen[col] = Math.max(maxLen[col],
									new java.math.BigDecimal(value.toString()).toPlainString().length());
						} else if (value instanceof Boolean) {
							cell.setCellValue((Boolean) value);
							maxLen[col] = Math.max(maxLen[col], value.toString().length());
						} else if (value != null) {
							cell.setCellValue(value.toString());
							for (String line : value.toString().split("\\R", -1)) {
								maxLen[col] = Math.max(maxLen[col], line.length());
							}
						} else {
							cell.setCellValue("");
						}
						cell.setCellStyle(isRowEditable ? unlockedStyle : lockedStyle);
					}
				}
				// dynamic column width: longest value (incl. header) + padding, capped at Excel's 255 limit
				for (int col = 0; col < headers.size(); col++) {
					int width = Math.min(255, maxLen[col] + 2) * 256;
					sheet.setColumnWidth(col, width);
				}
				// hide the Id column (last column)
				sheet.setColumnHidden(headers.size() - 1, true);
			}

			if (workbook.getNumberOfSheets() == 0) {
				workbook.createSheet("No Grades");
			}

			ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
			workbook.write(outputStream);
			return outputStream.toByteArray();
		} catch (Exception e) {
			e.printStackTrace();
		}
		return null;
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
	                
	                if (gradeIdObj != null && displayNameObj != null) {
	                    Map<String, String> infoMap = new HashMap<>();
	                    infoMap.put("gradeId", gradeIdObj.toString());
	                    infoMap.put("displayName", displayNameObj.toString());
	                    gradeInfoList.add(infoMap);
	                }
	            }
	        } catch (ClassCastException e) {
	            System.err.println("Error casting data to List<Map<String, Object>>: " + e.getMessage());
	        }
	    }

	    return gradeInfoList;
	}

	@Override
	public List<AOPConsumptionNormDTO> saveAOPConsumptionNorm(List<AOPConsumptionNormDTO> aOPConsumptionNormDTOList) {

		try {
			for (AOPConsumptionNormDTO aOPConsumptionNormDTO : aOPConsumptionNormDTOList) {

				AOPConsumptionNorm aOPConsumptionNorm = new AOPConsumptionNorm();

				// AOPConsumptionNorm aOPConsumptionNorm = new AOPConsumptionNorm();

				if (aOPConsumptionNormDTO.getId() != null && !aOPConsumptionNormDTO.getId().isEmpty()) {
					aOPConsumptionNorm.setId(UUID.fromString(aOPConsumptionNormDTO.getId()));
					// aOPConsumptionNorm.setModifiedOn(new Date());
				} else {
					UUID plantId = null;
					UUID siteId = null;
					UUID verticalId = null;
					UUID materialId = null;

					if (aOPConsumptionNormDTO.getSiteFkId() != null) {
						siteId = UUID.fromString(aOPConsumptionNormDTO.getSiteFkId());
					}
					if (aOPConsumptionNormDTO.getPlantFkId() != null) {
						plantId = UUID.fromString(aOPConsumptionNormDTO.getPlantFkId());
					}
					if (aOPConsumptionNormDTO.getVerticalFkId() != null) {
						verticalId = UUID.fromString(aOPConsumptionNormDTO.getVerticalFkId());
					}
					if (aOPConsumptionNormDTO.getMaterialFkId() != null) {
						materialId = UUID.fromString(aOPConsumptionNormDTO.getMaterialFkId());
					}

					UUID Id = aOPConsumptionNormRepository.findIdByFilters(plantId, siteId, verticalId, materialId,
							aOPConsumptionNormDTO.getAopYear());
					if (Id != null) {
						aOPConsumptionNorm.setId(Id);
					}

					// aOPConsumptionNorm.setCreatedOn(new Date());
				}
				aOPConsumptionNorm.setAopCaseId(aOPConsumptionNormDTO.getAopCaseId());
				aOPConsumptionNorm.setAopCaseId(aOPConsumptionNormDTO.getAopCaseId());
				aOPConsumptionNorm.setAopRemarks(aOPConsumptionNormDTO.getAopRemarks());
				aOPConsumptionNorm.setAopStatus(aOPConsumptionNormDTO.getAopStatus());
				aOPConsumptionNorm.setAopYear(aOPConsumptionNormDTO.getAopYear());
				aOPConsumptionNorm.setJan(aOPConsumptionNormDTO.getJan());
				aOPConsumptionNorm.setFeb(aOPConsumptionNormDTO.getFeb());
				aOPConsumptionNorm.setMarch(aOPConsumptionNormDTO.getMarch());
				aOPConsumptionNorm.setApril(aOPConsumptionNormDTO.getApril());
				aOPConsumptionNorm.setMay(aOPConsumptionNormDTO.getMay());
				aOPConsumptionNorm.setJune(aOPConsumptionNormDTO.getJune());
				aOPConsumptionNorm.setJuly(aOPConsumptionNormDTO.getJuly());
				aOPConsumptionNorm.setAug(aOPConsumptionNormDTO.getAug());
				aOPConsumptionNorm.setSep(aOPConsumptionNormDTO.getSep());
				aOPConsumptionNorm.setOct(aOPConsumptionNormDTO.getOct());
				aOPConsumptionNorm.setNov(aOPConsumptionNormDTO.getNov());
				aOPConsumptionNorm.setDec(aOPConsumptionNormDTO.getDec());
				if (aOPConsumptionNormDTO.getId() != null) {
					aOPConsumptionNorm.setId(UUID.fromString(aOPConsumptionNormDTO.getId()));
				}
				if (aOPConsumptionNormDTO.getSiteFkId() != null) {
					aOPConsumptionNorm.setSiteFkId(UUID.fromString(aOPConsumptionNormDTO.getSiteFkId()));
				}
				if (aOPConsumptionNormDTO.getVerticalFkId() != null) {
					aOPConsumptionNorm.setVerticalFkId(UUID.fromString(aOPConsumptionNormDTO.getVerticalFkId()));
				}
				if (aOPConsumptionNormDTO.getMaterialFkId() != null) {
					aOPConsumptionNorm.setMaterialFkId(UUID.fromString(aOPConsumptionNormDTO.getMaterialFkId()));
				}
				if (aOPConsumptionNormDTO.getPlantFkId() != null) {
					aOPConsumptionNorm.setPlantFkId(UUID.fromString(aOPConsumptionNormDTO.getPlantFkId()));
				}

				aOPConsumptionNormRepository.save(aOPConsumptionNorm);
			}
			// TODO Auto-generated method stub
			return aOPConsumptionNormDTOList;
		} catch (Exception ex) {
			throw new RuntimeException("Failed to save data", ex);
		}
	}

	@Override
	public AOPMessageVM calculateExpressionConsumptionNorms(String year, String plantId) {
		AOPMessageVM aopMessageVM = new AOPMessageVM();
		try {
			Plants plant = plantsRepository.findById(UUID.fromString(plantId)).get();
			Sites site = siteRepository.findById(plant.getSiteFkId()).get();
			Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
			String storedProcedure = vertical.getName() + "_" + site.getName() + "_CalculateConsumptionAOPValues";

			if(vertical.getName().equalsIgnoreCase("PCG")) {
				storedProcedure = "[RIL.AOP.Refinery].[dbo].[" + storedProcedure + "]";
			}
			
			Integer result=  executeDynamicUpdateProcedure(storedProcedure, plantId, site.getId().toString(),
					vertical.getId().toString(), year);
			aopCalculationRepository.deleteByPlantIdAndAopYearAndCalculationScreen(UUID.fromString(plantId),year,"consumption-aop");
			List<ScreenMapping> screenMappingList= screenMappingRepository.findByDependentScreen("consumption-aop");
			for(ScreenMapping screenMapping:screenMappingList) {
				AopCalculation aopCalculation=new AopCalculation();
				aopCalculation.setAopYear(year);
				aopCalculation.setIsChanged(true);
				aopCalculation.setCalculationScreen(screenMapping.getCalculationScreen());
				aopCalculation.setPlantId(UUID.fromString(plantId));
				aopCalculation.setUpdatedScreen(screenMapping.getDependentScreen());
				aopCalculationRepository.save(aopCalculation);
			}
			aopMessageVM.setCode(200);
	        aopMessageVM.setMessage("SP Executed successfully");
	        aopMessageVM.setData(result);
	        return aopMessageVM;
		} catch (Exception e) {
			e.printStackTrace();
		}
		return aopMessageVM;
	}

	public int executeDynamicUpdateProcedure(String procedureName, String plantId, String siteId, String verticalId,
			String finYear) {
		try {

		String verticalName = verticalRepository.findById(UUID.fromString(verticalId)).get().getName();
			
			String callSql = "{call " + "[" + procedureName + "]" + "(?, ?, ?, ?)}";

			if(verticalName.equalsIgnoreCase("PCG")) {
				callSql = "{call "  + procedureName  + "(?, ?, ?, ?)}";
			}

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
			throw new RestInvalidArgumentException("Invalid UUID format ", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}

	@Override
	@Transactional
	public List<CalculatedConsumptionNormsDTO> getCalculatedConsumptionNorms(String year, String plantId) {
		try {
			Plants plant = plantsRepository.findById(UUID.fromString(plantId)).orElseThrow();
			Sites site = siteRepository.findById(plant.getSiteFkId()).orElseThrow();
			Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).orElseThrow();

			List<CalculatedConsumptionNormsDTO> listDTO = new ArrayList<>();
			String storedProcedure = vertical.getName() + "_"+site.getName()+"_CalculateConsumptionAOPValues";
			

			List<Object[]> results = getCalculatedConsumptionNormsSP(storedProcedure, year, plant.getId().toString(),
					site.getId().toString(), vertical.getId().toString());

			for (Object[] row : results) {
				CalculatedConsumptionNormsDTO dto = new CalculatedConsumptionNormsDTO();
				// dto.setId(row[0] != null ? UUID.fromString(row[0].toString()) : null);
				dto.setSiteFkId(row[0] != null ? UUID.fromString(row[0].toString()) : null);
				dto.setVerticalFkId(row[1] != null ? UUID.fromString(row[1].toString()) : null);
				dto.setAopCaseId(row[2] != null ? row[2].toString() : "N/A");
				dto.setAopStatus(row[3] != null ? row[3].toString() : "N/A");
				dto.setAopRemarks(row[4] != null ? row[4].toString() : "");
				dto.setMaterialFkId(row[5] != null ? UUID.fromString(row[5].toString()) : null);

				dto.setJan(row[8] != null ? Double.parseDouble(row[8].toString()) : 0.0f);
				dto.setFeb(row[9] != null ? Double.parseDouble(row[9].toString()) : 0.0f);
				dto.setMarch(row[10] != null ? Double.parseDouble(row[10].toString()) : 0.0f);
				dto.setApril(row[11] != null ? Double.parseDouble(row[11].toString()) : 0.0f);
				dto.setMay(row[12] != null ? Double.parseDouble(row[12].toString()) : 0.0f);
				dto.setJune(row[13] != null ? Double.parseDouble(row[13].toString()) : 0.0f);
				dto.setJuly(row[14] != null ? Double.parseDouble(row[14].toString()) : 0.0f);
				dto.setAug(row[15] != null ? Double.parseDouble(row[15].toString()) : 0.0f);
				dto.setSep(row[16] != null ? Double.parseDouble(row[16].toString()) : 0.0f);
				dto.setOct(row[17] != null ? Double.parseDouble(row[17].toString()) : 0.0f);
				dto.setNov(row[18] != null ? Double.parseDouble(row[18].toString()) : 0.0f);
				dto.setDec(row[19] != null ? Double.parseDouble(row[19].toString()) : 0.0f);

				dto.setAopYear(row[20] != null ? row[20].toString() : "N/A");
				dto.setPlantFkId(row[21] != null ? UUID.fromString(row[21].toString()) : null);
				dto.setNormParameterTypeDisplayName(row[7] != null ? row[7].toString() : "N/A");
				dto.setUOM(row[6] != null ? row[6].toString() : "");

				listDTO.add(dto);
			}

			return listDTO;
		} catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format for Plant ID", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}

	@Transactional
	public List<Object[]> getCalculatedConsumptionNormsSP(String procedureName, String finYear, String plantId,
			String siteId, String verticalId) {
		try {
			String sql = "EXEC " + procedureName
					+ " @plantId = :plantId, @siteId = :siteId, @verticalId = :verticalId, @finYear = :finYear";

			Query query = entityManager.createNativeQuery(sql);
			query.setParameter("plantId", plantId);
			query.setParameter("siteId", siteId);
			query.setParameter("verticalId", verticalId);
			query.setParameter("finYear", finYear);

			return query.getResultList();
		} catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format for Plant ID", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}

	@Transactional
	public List<Object[]> getAOPConsumptionNormDataFromView(String aopYear, UUID plantFkId,String gradeId) {
		try {
			Plants plant = plantsRepository.findById(plantFkId).get();
			Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
			Sites site = siteRepository.findById(plant.getSiteFkId()).get();
		    boolean pvc= vertical.getName().equalsIgnoreCase("PVC") && (site.getName().equalsIgnoreCase("VMD") || site.getName().equalsIgnoreCase("DMD") || site.getName().equalsIgnoreCase("HMD"));
			boolean elastomerHmdSbr = vertical.getName().equalsIgnoreCase("ELASTOMER") && site.getName().equalsIgnoreCase("HMD") && plant.getName().equalsIgnoreCase("SBR");
			Boolean withGrade=false;
			Boolean elastomer = vertical.getName().equalsIgnoreCase("Elastomer") && site.getName().equalsIgnoreCase("JMD") && plant.getName().equalsIgnoreCase("HIIR");
			if(elastomerHmdSbr || pvc) {
				withGrade=true;
			}
			String sql=null;
			String viewName = "vwScrn" + vertical.getName() + "AOPConsumptionNorms";
			if(withGrade || elastomer){
				viewName = "vwScrn" + vertical.getName() + "AOPConsumptionNormsGrade";
			}
			if(vertical.getName().equalsIgnoreCase("PE") || vertical.getName().equalsIgnoreCase("PP") || vertical.getName().equalsIgnoreCase("PET") || withGrade || pvc || elastomer) {
				 sql = "SELECT * FROM " + viewName + " WHERE Plant_FK_Id = :plantFkId AND AOPYear = :aopYear AND Grade_FK_Id = :gradeId";
			}
			else if(vertical.getName().equalsIgnoreCase("PCG")) {
				sql = "SELECT * FROM " +  "[RIL.AOP.Refinery].[dbo].[" + viewName + "]" + " WHERE Plant_FK_Id = :plantFkId AND AOPYear = :aopYear";
			}
			else {
				 sql = "SELECT * FROM " + viewName + " WHERE Plant_FK_Id = :plantFkId AND AOPYear = :aopYear";
			}

			Query query = entityManager.createNativeQuery(sql);
			query.setParameter("plantFkId", plantFkId);
			query.setParameter("aopYear", aopYear);
			if(vertical.getName().equalsIgnoreCase("PE") || vertical.getName().equalsIgnoreCase("PP") || vertical.getName().equalsIgnoreCase("PET") || withGrade || pvc || elastomer) {
				query.setParameter("gradeId", gradeId);
			}
			return query.getResultList(); // Later you can map this to a
		} catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format for Plant ID", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}

	@Override
	public AOPMessageVM getConsumptionAOPGrades(String financialYear, String plantId) {
		List<Map<String, Object>> gradeList = new ArrayList<>();
		AOPMessageVM aopMessageVM = new AOPMessageVM();
		try {
			Plants plant = plantsRepository.findById(UUID.fromString(plantId)).get();
			Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();

			String viewName = "vwScrn" + vertical.getName() + "ConsumptionAOPGrade";
			// Validate or sanitize viewName before using it directly in the query to
			// prevent SQL injection
			String sql = "SELECT * FROM " + "[" + viewName + "]"
					+ " WHERE AOPYear = :financialYear AND Plant_FK_Id = :plantId";

			Query query = entityManager.createNativeQuery(sql);
			query.setParameter("financialYear", financialYear);
			query.setParameter("plantId", plantId);

			List<Object[]> obj = query.getResultList(); // You can cast this to a DTO later

			for (Object[] result : obj) {
				Map<String, Object> map = new HashMap<>();
				map.put("gradeId", result[0].toString());
				map.put("displayName", result[1].toString());
				map.put("name", result[2].toString());
				map.put("plantId", result[3].toString());
				map.put("aopYear", result[4].toString());
				gradeList.add(map);
			}
			aopMessageVM.setCode(200);
			aopMessageVM.setMessage("Data fetched successfully");
			aopMessageVM.setData(gradeList);
			return aopMessageVM;
		} catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format for Plant ID", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}

	@Override
	public AOPMessageVM getProposedAOPGrades(String financialYear, String plantId) {
		List<Map<String, Object>> gradeList = new ArrayList<>();
		AOPMessageVM aopMessageVM = new AOPMessageVM();
		try {
			Plants plant = plantsRepository.findById(UUID.fromString(plantId)).get();
			Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();

			String viewName = "vwScrn" + vertical.getName() + "ProposedAOPGrade";
			// Validate or sanitize viewName before using it directly in the query to
			// prevent SQL injection
			String sql = "SELECT * FROM " + "[" + viewName + "]"
					+ " WHERE AOPYear = :financialYear AND Plant_FK_Id = :plantId";

			Query query = entityManager.createNativeQuery(sql);
			query.setParameter("financialYear", financialYear);
			query.setParameter("plantId", plantId);

			List<Object[]> obj = query.getResultList(); // You can cast this to a DTO later

			for (Object[] result : obj) {
				Map<String, Object> map = new HashMap<>();
				map.put("gradeId", result[0].toString());
				map.put("Name", result[1].toString());
				map.put("DisplayName", result[2].toString());
				map.put("plantId", result[3].toString());
				map.put("aopYear", result[4].toString());
				map.put("DisplayOrder", result[5].toString());
				gradeList.add(map);
			}
			aopMessageVM.setCode(200);
			aopMessageVM.setMessage("Data fetched successfully");
			aopMessageVM.setData(gradeList);
			return aopMessageVM;
		} catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format for Plant ID", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}
	
	public List<Object[]> getOverallConsumptionData(String plantId, String aopYear) {
		try {
			String verticalName = plantsRepository.findVerticalNameByPlantId(UUID.fromString(plantId));
			Plants plant = plantsRepository.findById(UUID.fromString(plantId)).get();
			Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
			Sites site = siteRepository.findById(plant.getSiteFkId()).get();
			
			 String storedProcedure = verticalName + "_" + site.getName() + "_OverAllConsumtion";
			
			String sql = "EXEC " +  "[" + storedProcedure + "]"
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
		Plants plant = plantsRepository.findById(UUID.fromString(plantId)).get();
		Sites site = siteRepository.findById(plant.getSiteFkId()).get();
		Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();

		boolean crackerC2 = vertical.getName().equalsIgnoreCase("Cracker") && site.getName().equalsIgnoreCase("C2");

		AOPMessageVM aopMessageVM = new AOPMessageVM();
		List<AOPConsumptionNormDTO> aopConsumptionNormDTOs = new ArrayList<AOPConsumptionNormDTO>();
		for(Object[] row:obj) {
			AOPConsumptionNormDTO aopConsumptionNormDTO = new AOPConsumptionNormDTO();
			aopConsumptionNormDTO.setId(row[0] != null ? row[0].toString() : null);
			aopConsumptionNormDTO.setProductName(row[1] != null ? row[1].toString() : null);
			aopConsumptionNormDTO.setUOM(row[2] != null ? row[2].toString() : null);
			aopConsumptionNormDTO.setAopCaseId(row[5] != null ? row[5].toString() : null);
			aopConsumptionNormDTO.setAopStatus(row[6] != null ? row[6].toString() : null);
			aopConsumptionNormDTO.setAopRemarks(row[7] != null ? row[7].toString() : null);
			aopConsumptionNormDTO.setMaterialFkId(row[8] != null ? row[8].toString() : null);
			aopConsumptionNormDTO.setJan(row[9] != null ? Double.parseDouble(row[9].toString()) : 0.0);
			aopConsumptionNormDTO.setFeb(row[10] != null ? Double.parseDouble(row[10].toString()) : 0.0);
			aopConsumptionNormDTO.setMarch(row[11] != null ? Double.parseDouble(row[11].toString()) : 0.0);
			aopConsumptionNormDTO.setApril(row[12] != null ? Double.parseDouble(row[12].toString()) : 0.0);
			aopConsumptionNormDTO.setMay(row[13] != null ? Double.parseDouble(row[13].toString()) : 0.0);
			aopConsumptionNormDTO.setJune(row[14] != null ? Double.parseDouble(row[14].toString()) : 0.0);
			aopConsumptionNormDTO.setJuly(row[15] != null ? Double.parseDouble(row[15].toString()) : 0.0);
			aopConsumptionNormDTO.setAug(row[16] != null ? Double.parseDouble(row[16].toString()) : 0.0);
			aopConsumptionNormDTO.setSep(row[17] != null ? Double.parseDouble(row[17].toString()) : 0.0);
			aopConsumptionNormDTO.setOct(row[18] != null ? Double.parseDouble(row[18].toString()) : 0.0);
			aopConsumptionNormDTO.setNov(row[19] != null ? Double.parseDouble(row[19].toString()) : 0.0);
			aopConsumptionNormDTO.setDec(row[20] != null ? Double.parseDouble(row[20].toString()) : 0.0);
			aopConsumptionNormDTO.setNormParameterTypeDisplayName(row[21] != null ? row[21].toString() : null);
			aopConsumptionNormDTO.setSapCode(row[22] != null ? row[22].toString() : null);
			if(crackerC2) { 
				aopConsumptionNormDTO.setWtAverage(row[25] != null ? Double.parseDouble(row[25].toString()) : 0.0);
			}
			aopConsumptionNormDTOs.add(aopConsumptionNormDTO);
		}
		Map<String, Object> map = new HashMap<>(); 
		
		List<AopCalculation> aopCalculation=aopCalculationRepository.findByPlantIdAndAopYearAndCalculationScreen(UUID.fromString(plantId),year,"consumption-aop");
		map.put("aopConsumptionNormDTOList", aopConsumptionNormDTOs);
		map.put("aopCalculation", aopCalculation);
		aopMessageVM.setCode(200);
		aopMessageVM.setData(map);
		aopMessageVM.setMessage("Data fetched successfully");
		return aopMessageVM;
	}

	@Override
	public AOPMessageVM getAOPConsumptionNormWithValueFormat(String plantId, String year,String gradeId) {
		AOPMessageVM aopMessageVM = new AOPMessageVM();
		Plants plant = plantsRepository.findById(UUID.fromString(plantId)).get();
		Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
		Sites site = siteRepository.findById(plant.getSiteFkId()).get();
	
         List<Object[]> resultList = getAOPConsumptionNormDataFromView(year, UUID.fromString(plantId),gradeId);
			 
		List<AOPConsumptionNormDTO> aOPConsumptionNormDTOList = new ArrayList<>();

			for (Object[] row : resultList) {
				AOPConsumptionNormDTO dto = new AOPConsumptionNormDTO();

				dto.setId(row[0] != null ? row[0].toString() : null);
				dto.setSiteFkId(row[1] != null ? row[1].toString() : null);
				dto.setVerticalFkId(row[2] != null ? row[2].toString() : null);
				dto.setAopCaseId(row[3] != null ? row[3].toString() : null);
				dto.setAopStatus(row[4] != null ? row[4].toString() : null);
				dto.setAopRemarks(row[5] != null ? row[5].toString() : null);
			
			
					dto.setMaterialFkId(row[6] != null ? row[6].toString() : null);
					dto.setJan(row[7] != null ? Double.valueOf(row[7].toString()) : null);
					dto.setFeb(row[8] != null ? Double.valueOf(row[8].toString()) : null);
					dto.setMarch(row[9] != null ? Double.valueOf(row[9].toString()) : null);
					dto.setApril(row[10] != null ? Double.valueOf(row[10].toString()) : null);
					dto.setMay(row[11] != null ? Double.valueOf(row[11].toString()) : null);
					dto.setJune(row[12] != null ? Double.valueOf(row[12].toString()) : null);
					dto.setJuly(row[13] != null ? Double.valueOf(row[13].toString()) : null);
					dto.setAug(row[14] != null ? Double.valueOf(row[14].toString()) : null);
					dto.setSep(row[15] != null ? Double.valueOf(row[15].toString()) : null);
					dto.setOct(row[16] != null ? Double.valueOf(row[16].toString()) : null);
					dto.setNov(row[17] != null ? Double.valueOf(row[17].toString()) : null);
					dto.setDec(row[18] != null ? Double.valueOf(row[18].toString()) : null);
					dto.setAopYear(row[19] != null ? row[19].toString() : null);
					dto.setPlantFkId(row[20] != null ? row[20].toString() : null);
					dto.setNormParameterTypeDisplayName(row[21] != null ? row[21].toString() : null);
					dto.setUOM(row[22] != null ? row[22].toString() : null);
					dto.setIsEditable(row[23] != null ? Boolean.valueOf(row[23].toString()) : null);
					dto.setProductName(row[24] != null ? row[24].toString() : null);
				    dto.setSapCode(row[25] != null ? row[25].toString() : "");
					dto.setDependantAttributeConfig(row[26] != null ? row[26].toString() : null);
						
				aOPConsumptionNormDTOList.add(dto);
			}
			Map<String, Object> map = new HashMap<>(); 
			
			List<AopCalculation> aopCalculation=aopCalculationRepository.findByPlantIdAndAopYearAndCalculationScreen(UUID.fromString(plantId),year,"consumption-aop");
			map.put("aopConsumptionNormDTOList", aOPConsumptionNormDTOList);
			map.put("aopCalculation", aopCalculation);
			aopMessageVM.setCode(200);
			aopMessageVM.setData(map);
			aopMessageVM.setMessage("Data fetched successfully");
			return aopMessageVM;
		
	}


}
