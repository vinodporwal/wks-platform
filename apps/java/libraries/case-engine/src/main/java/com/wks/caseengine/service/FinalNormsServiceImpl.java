package com.wks.caseengine.service;


import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import java.util.HashSet;
import java.util.Set;
import org.springframework.web.multipart.MultipartFile;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wks.caseengine.dto.ModeWiseNormsDTO;
import com.wks.caseengine.entity.AopCalculation;
import com.wks.caseengine.entity.MCUNormsValue;
import com.wks.caseengine.entity.Plants;
import com.wks.caseengine.entity.ScreenMapping;
import com.wks.caseengine.entity.Sites;
import com.wks.caseengine.entity.Verticals;
import com.wks.caseengine.exception.RestInvalidArgumentException;
import com.wks.caseengine.message.vm.AOPMessageVM;
import com.wks.caseengine.repository.AopCalculationRepository;
import com.wks.caseengine.repository.MCUNormsValueRepository;
import com.wks.caseengine.repository.PlantsRepository;
import com.wks.caseengine.repository.ScreenMappingRepository;
import com.wks.caseengine.repository.SiteRepository;
import com.wks.caseengine.repository.VerticalsRepository;
import com.wks.caseengine.utility.Utility;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;

@Service
public class FinalNormsServiceImpl implements FinalNormsService {

	@PersistenceContext
	private EntityManager entityManager;

	@Autowired
	private PlantsRepository plantsRepository;

	@Autowired
	private SiteRepository siteRepository;

	@Autowired
	private VerticalsRepository verticalRepository;
	
	@Autowired
	private MCUNormsValueRepository mcuNormsValueRepository;
	
	@Autowired
	private AopCalculationRepository aopCalculationRepository;
	
	@Autowired
	private ScreenMappingRepository screenMappingRepository;
	
	@Autowired
	@org.springframework.context.annotation.Lazy
	private NormalOperationNormsService normalOperationNormsService;

	private DataSource dataSource;
	public FinalNormsServiceImpl(DataSource dataSource) {
		this.dataSource = dataSource;
	}

	@Override
	public AOPMessageVM getFinalNorms(String year, String plantId, String mode, String method) {
		AOPMessageVM aopMessageVM = new AOPMessageVM();
		List<ModeWiseNormsDTO> finalNormsDTOList = new ArrayList<>();
		Plants plant = plantsRepository.findById(UUID.fromString(plantId))
				.orElseThrow(() -> new IllegalArgumentException("Invalid plant ID"));
		Sites site = siteRepository.findById(plant.getSiteFkId())
				.orElseThrow(() -> new IllegalArgumentException("Invalid site ID"));
		Verticals vertical = verticalRepository.findById(plant.getVerticalFKId())
				.orElseThrow(() -> new IllegalArgumentException("Invalid vertical ID"));
		String procedureName = vertical.getName() + "_" + site.getName() + "_GetFinalNorms";
		boolean showWtAverage = showWtAverage(plantId);
		try {
			List<Object[]> results = getFinalNormsData(plantId, year, mode, method, procedureName);

			for (Object[] row : results) {
				ModeWiseNormsDTO finalNormsDTO = new ModeWiseNormsDTO();

				finalNormsDTO.setId(row[0] != null ? row[0].toString() : null);
				finalNormsDTO.setNormParameterTypeId(row[2] != null ? row[2].toString() : null);
				finalNormsDTO.setMaterialFKId(row[3] != null ? row[3].toString() : null);
				finalNormsDTO.setNormType(row[4] != null ? row[4].toString() : null);
				finalNormsDTO.setSapMaterialCode(row[5] != null ? row[5].toString() : null);
				finalNormsDTO.setMaterialDisplayName(row[6] != null ? row[6].toString() : null);
				finalNormsDTO.setUom(row[7] != null ? row[7].toString() : null);

				finalNormsDTO.setApril(row[8] != null ? Double.parseDouble(row[8].toString()) : 0.0);
				finalNormsDTO.setMay(row[9] != null ? Double.parseDouble(row[9].toString()) : 0.0);
				finalNormsDTO.setJune(row[10] != null ? Double.parseDouble(row[10].toString()) : 0.0);
				finalNormsDTO.setJuly(row[11] != null ? Double.parseDouble(row[11].toString()) : 0.0);
				finalNormsDTO.setAugust(row[12] != null ? Double.parseDouble(row[12].toString()) : 0.0);
				finalNormsDTO.setSeptember(row[13] != null ? Double.parseDouble(row[13].toString()) : 0.0);
				finalNormsDTO.setOctober(row[14] != null ? Double.parseDouble(row[14].toString()) : 0.0);
				finalNormsDTO.setNovember(row[15] != null ? Double.parseDouble(row[15].toString()) : 0.0);
				finalNormsDTO.setDecember(row[16] != null ? Double.parseDouble(row[16].toString()) : 0.0);
				finalNormsDTO.setJanuary(row[17] != null ? Double.parseDouble(row[17].toString()) : 0.0);
				finalNormsDTO.setFebruary(row[18] != null ? Double.parseDouble(row[18].toString()) : 0.0);
				finalNormsDTO.setMarch(row[19] != null ? Double.parseDouble(row[19].toString()) : 0.0);

				finalNormsDTO.setRemark(row[21] != null ? row[21].toString() : "");
				finalNormsDTO.setIsEditable(row[24] != null ? Boolean.valueOf(row[24].toString()) : null);
				finalNormsDTO.setMethod(row[25] != null ? row[25].toString() : "");
				finalNormsDTO.setMaterialName(row[26] != null ? row[26].toString() : "");
				if (showWtAverage && row.length > 27 && row[27] != null) {
					try {
						finalNormsDTO.setWtAverage(Double.parseDouble(row[27].toString()));
					} catch (NumberFormatException e) {
						finalNormsDTO.setWtAverage(0.0);
					}
				}
				finalNormsDTOList.add(finalNormsDTO);
			}			
			Map<String, Object> map = new HashMap<>();

			List<AopCalculation> aopCalculation = aopCalculationRepository
					.findByPlantIdAndAopYearAndCalculationScreen(UUID.fromString(plantId), year, "normal-op-norms");
			map.put("mcuNormsValueDTOList", finalNormsDTOList);
			map.put("aopCalculation", aopCalculation);
			aopMessageVM.setCode(200);
			aopMessageVM.setData(map);
			aopMessageVM.setMessage("Data fetched successfully");
			return aopMessageVM;


		} catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format for Plant ID", e);
		} catch (Exception ex) {
			ex.printStackTrace();
			throw new RuntimeException("Failed to fetch data", ex);
		}

	}
	
	public List<Object[]> getFinalNormsData(String plantId, String aopYear, String Mode,
			String Method, String procedureName) {
		try {

			String sql = "EXEC " + procedureName +
					" @plantId = :plantId, @aopYear = :aopYear";

			Query query = entityManager.createNativeQuery(sql);

			query.setParameter("plantId", plantId);
			query.setParameter("aopYear", aopYear);
			//query.setParameter("Mode", Mode);
			//query.setParameter("Method", Method);
			

			return query.getResultList();
		} catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format ", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}

	@Override
	@Transactional 
	public List<ModeWiseNormsDTO> updateFinalNorms(String year, String plantId, String Mode, String Method,
			List<ModeWiseNormsDTO> modeWiseNormsDTOList) {

				List<ModeWiseNormsDTO> failedList = new ArrayList<>();

		List<MCUNormsValue> mcuNormsValueList = new ArrayList<>();
		Plants plant = plantsRepository.findById(UUID.fromString(plantId))
				.orElseThrow(() -> new IllegalArgumentException("Invalid plant ID"));
		Sites site = siteRepository.findById(plant.getSiteFkId())
				.orElseThrow(() -> new IllegalArgumentException("Invalid site ID"));
		Verticals vertical = verticalRepository.findById(plant.getVerticalFKId())
				.orElseThrow(() -> new IllegalArgumentException("Invalid vertical ID"));
		AOPMessageVM aopMessageVM = new AOPMessageVM();
		try {
			for(ModeWiseNormsDTO modeWiseNormsDTO : modeWiseNormsDTOList) {

				if("Failed".equalsIgnoreCase(modeWiseNormsDTO.getSaveStatus())) {
					failedList.add(modeWiseNormsDTO);
					continue;
				}

				MCUNormsValue mcuNormsValue=null;
				if(modeWiseNormsDTO.getId()==null) {
					mcuNormsValue = new MCUNormsValue();
					mcuNormsValue.setCreatedOn(new Date());
				}else {
					Optional<MCUNormsValue> mcuNormsValueOpt= mcuNormsValueRepository.findById(UUID.fromString(modeWiseNormsDTO.getId()));
					if(mcuNormsValueOpt.isPresent()) {
						 mcuNormsValue = mcuNormsValueOpt.get();
						 if (!isRemarkValid(mcuNormsValue, modeWiseNormsDTO)) {
							 modeWiseNormsDTO.setSaveStatus("Failed");
							 modeWiseNormsDTO.setErrDescription("please update remark");
							 failedList.add(modeWiseNormsDTO);
							 continue;
						 }
						 mcuNormsValue.setModifiedOn(new Date());
					}	
				}
					mcuNormsValue.setApril(modeWiseNormsDTO.getApril());
					mcuNormsValue.setMay(modeWiseNormsDTO.getMay());
					mcuNormsValue.setJune(modeWiseNormsDTO.getJune());
					mcuNormsValue.setJuly(modeWiseNormsDTO.getJuly());
					mcuNormsValue.setAugust(modeWiseNormsDTO.getAugust());
					mcuNormsValue.setSeptember(modeWiseNormsDTO.getSeptember());
					mcuNormsValue.setOctober(modeWiseNormsDTO.getOctober());
					mcuNormsValue.setNovember(modeWiseNormsDTO.getNovember());
					mcuNormsValue.setDecember(modeWiseNormsDTO.getDecember());
					mcuNormsValue.setJanuary(modeWiseNormsDTO.getJanuary());
					mcuNormsValue.setFebruary(modeWiseNormsDTO.getFebruary());
					mcuNormsValue.setMarch(modeWiseNormsDTO.getMarch());
					mcuNormsValue.setUpdatedBy(Utility.getUserName());
					mcuNormsValue.setIsChecked(false);
					mcuNormsValue.setFinancialYear(year);
					mcuNormsValue.setMaterialFkId(UUID.fromString(modeWiseNormsDTO.getMaterialFKId()));
					mcuNormsValue.setPlantFkId(UUID.fromString(plantId));
					mcuNormsValue.setSiteFkId(plant.getSiteFkId());
					mcuNormsValue.setVerticalFkId(plant.getVerticalFKId());
					mcuNormsValue.setRemarks(modeWiseNormsDTO.getRemark());
					mcuNormsValueList.add(mcuNormsValueRepository.save(mcuNormsValue));
				}

		}catch(Exception e) {
			e.printStackTrace();
			throw new RuntimeException("Failed to update data", e);
		}
		aopMessageVM.setCode(200);
		aopMessageVM.setMessage("Data updated successfully");
		aopMessageVM.setData(mcuNormsValueList);
				
		// TODO Auto-generated method stub
		return failedList;
	}
	
	
	// ─── Final Norms Export ─────────────────────────────────────────────────────


	private boolean showWtAverage(String plantId) { 

		Plants plant = plantsRepository.findById(UUID.fromString(plantId))
				.orElseThrow(() -> new IllegalArgumentException("Invalid plant ID"));
		Sites site = siteRepository.findById(plant.getSiteFkId())
				.orElseThrow(() -> new IllegalArgumentException("Invalid site ID"));
		Verticals vertical = verticalRepository.findById(plant.getVerticalFKId())
				.orElseThrow(() -> new IllegalArgumentException("Invalid vertical ID"));

		boolean CrackerC2AndHmd = vertical.getName().equalsIgnoreCase("Cracker")
				&& (site.getName().equalsIgnoreCase("C2") || site.getName().equalsIgnoreCase("HMD")
						|| site.getName().equalsIgnoreCase("DMD"));

		return CrackerC2AndHmd;

	}

	/** Builds Apr-YY ... Mar-YY+1 headers from a year such as 2026-27. */
	private List<String> buildMonthHeaders(String year) {
		if (year == null || !year.matches("\\d{4}-\\d{2}")) {
			throw new IllegalArgumentException("Invalid year format. Expected format: 2026-27");
		}
		int startYear = Integer.parseInt(year.substring(0, 4));
		String startYy = String.format("%02d", startYear % 100);
		String endYy = String.format("%02d", (startYear + 1) % 100);
		String[] months = { "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec", "Jan", "Feb", "Mar" };
		List<String> headers = new ArrayList<>();
		for (int i = 0; i < months.length; i++) {
			headers.add(months[i] + "-" + (i < 9 ? startYy : endYy));
		}
		return headers;
	}

	@Override
	@SuppressWarnings("unchecked")
	public byte[] createFinalNormsExcel(String year, String plantId, String mode, String method,
			boolean isAfterSave, List<ModeWiseNormsDTO> dtoList) {
		try {
			boolean showWtAvg = showWtAverage(plantId);
			if (!isAfterSave) {
				AOPMessageVM result = getFinalNorms(year, plantId, mode, method);
				Map<String, Object> data = (Map<String, Object>) result.getData();
				dtoList = (List<ModeWiseNormsDTO>) data.get("mcuNormsValueDTOList");
			}

			// Visible columns
			List<String> headerNames = new ArrayList<>(
					Arrays.asList("Type", "SAP MAT Code", "Particulars", "UOM"));
			headerNames.addAll(buildMonthHeaders(year));
			if (showWtAvg) {
				headerNames.add("Weighted Average");
			}
			headerNames.add("Remarks");
			// Hidden columns required for import/save
			int hiddenStart = headerNames.size();
			headerNames.add("Id");
			headerNames.add("MaterialFKId");
			headerNames.add("NormParameterTypeId");
			headerNames.add("IsEditable");
			int hiddenEnd = headerNames.size() - 1;
			int statusCol = -1;
			int errCol = -1;
			if (isAfterSave) {
				statusCol = headerNames.size();
				headerNames.add("Status");
				errCol = headerNames.size();
				headerNames.add("Error Description");
			}

			Workbook workbook = new XSSFWorkbook();
			Sheet sheet = workbook.createSheet("FinalNorms");
			sheet.protectSheet("");
			Row headerRow = sheet.createRow(0);
			for (int col = 0; col < headerNames.size(); col++) {
				Cell cell = headerRow.createCell(col);
				cell.setCellValue(headerNames.get(col));
				cell.setCellStyle(Utility.createBoldBorderedStyle(workbook));
			}

			CellStyle borderedStyle = Utility.createBorderedStyle(workbook);
			CellStyle unlockedStyle = Utility.createBorderedUnlockedStyle(workbook);
			CellStyle wrapStyle = workbook.createCellStyle();
			wrapStyle.setWrapText(true);
			wrapStyle.setLocked(false);
			wrapStyle.setBorderBottom(BorderStyle.THIN);
			wrapStyle.setBorderTop(BorderStyle.THIN);
			wrapStyle.setBorderLeft(BorderStyle.THIN);
			wrapStyle.setBorderRight(BorderStyle.THIN);

			int remarksCol = showWtAvg ? 17 : 16;
			int rowIdx = 1;

			Set<String> highlightedCells = fetchHighlightedCells(plantId, year);
			Map<String, CellStyle> coloredStyles = new HashMap<>();

			for (ModeWiseNormsDTO dto : dtoList) {
				Row row = sheet.createRow(rowIdx++);
				setText(row, 0, dto.getNormType(), borderedStyle);
				String methodColor = getMethodColor(dto.getMethod());
				setText(row, 1, dto.getSapMaterialCode(),
						methodColor != null ? getColoredStyle(workbook, coloredStyles, methodColor) : borderedStyle);
				setText(row, 2, dto.getMaterialName(), borderedStyle);
				setText(row, 3, dto.getUom(), borderedStyle);
				Double[] values = { dto.getApril(), dto.getMay(), dto.getJune(), dto.getJuly(), dto.getAugust(),
						dto.getSeptember(), dto.getOctober(), dto.getNovember(), dto.getDecember(),
						dto.getJanuary(), dto.getFebruary(), dto.getMarch() };
				for (int i = 0; i < values.length; i++) {
					Cell c = row.createCell(4 + i);
					c.setCellValue(values[i] != null ? values[i] : 0.0);
					boolean highlight = dto.getMaterialFKId() != null && highlightedCells
							.contains(dto.getMaterialFKId().toLowerCase() + "|" + i);
					c.setCellStyle(highlight ? getColoredStyle(workbook, coloredStyles, ORANGE_COLOR, true)
							: unlockedStyle);
				}
				if (showWtAvg) {
					Cell c = row.createCell(16);
					c.setCellValue(dto.getWtAverage() != null ? dto.getWtAverage() : 0.0);
					c.setCellStyle(borderedStyle);
				}
				setText(row, remarksCol, dto.getRemark(), wrapStyle);
				setText(row, hiddenStart, dto.getId(), borderedStyle);
				setText(row, hiddenStart + 1, dto.getMaterialFKId(), borderedStyle);
				setText(row, hiddenStart + 2, dto.getNormParameterTypeId(), borderedStyle);
				setText(row, hiddenStart + 3, dto.getIsEditable() != null ? dto.getIsEditable().toString() : "",
						borderedStyle);
				if (isAfterSave) {
					setText(row, statusCol, dto.getSaveStatus(), borderedStyle);
					setText(row, errCol, dto.getErrDescription(), borderedStyle);
				}
				row.setHeight((short) -1);
			}

			for (int col = 0; col < headerNames.size(); col++) {
				if (col == remarksCol) {
					sheet.setColumnWidth(col, 15000);
				} else {
					sheet.autoSizeColumn(col);
				}
			}
			for (int col = hiddenStart; col <= hiddenEnd; col++) {
				sheet.setColumnHidden(col, true);
			}

			ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
			workbook.write(outputStream);
			workbook.close();
			return outputStream.toByteArray();
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	private static final String ORANGE_COLOR = "FF8C00";

	private String getMethodColor(String method) {
		if (method == null) {
			return null;
		}
		switch (method.trim().toLowerCase()) {
		case "bestachieved(mincc)":
			return "2E7D32";
		case "expression":
			return "F51717";
		case "bestachieved(indiv)":
			return "1565C0";
		default:
			return null;
		}
	}

	/** Bordered style with font color (hex RRGGBB), cached per color. */
	private CellStyle getColoredStyle(Workbook workbook, Map<String, CellStyle> cache, String hex) {
		return getColoredStyle(workbook, cache, hex, false);
	}

	private CellStyle getColoredStyle(Workbook workbook, Map<String, CellStyle> cache, String hex,
			boolean unlocked) {
		return cache.computeIfAbsent(hex + (unlocked ? "|U" : ""), k -> {
			String h = hex;
			CellStyle style = unlocked ? Utility.createBorderedUnlockedStyle(workbook)
					: Utility.createBorderedStyle(workbook);
			XSSFFont font = ((XSSFWorkbook) workbook).createFont();
			byte[] rgb = { (byte) Integer.parseInt(h.substring(0, 2), 16),
					(byte) Integer.parseInt(h.substring(2, 4), 16),
					(byte) Integer.parseInt(h.substring(4, 6), 16) };
			font.setColor(new XSSFColor(rgb, null));
			style.setFont(font);
			return style;
		});
	}

	/**
	 * Returns keys "materialFKId(lowercase)|monthColumnIndex(0=Apr..11=Mar)" built
	 * from the mode-wise and final-norms transaction data.
	 */
	@SuppressWarnings("unchecked")
	private Set<String> fetchHighlightedCells(String plantId, String year) {
		Set<String> keys = new HashSet<>();
		try {
			List<AOPMessageVM> responses = new ArrayList<>();
			responses.add(normalOperationNormsService.getNormsTransactionFinalNormsModeWise(plantId, year));
			responses.add(normalOperationNormsService.getNormsTransactionFinalNorms(plantId, year));
			for (AOPMessageVM response : responses) {
				if (response == null || !(response.getData() instanceof List)) {
					continue;
				}
				for (Map<String, Object> entry : (List<Map<String, Object>>) response.getData()) {
					Object id = entry.get("normParameterId");
					Object month = entry.get("month");
					if (id == null || month == null) {
						continue;
					}
					try {
						int m = new java.math.BigDecimal(month.toString().trim()).intValue();
						if (m < 1 || m > 12) {
							continue;
						}
						keys.add(id.toString().toLowerCase() + "|" + ((m - 4 + 12) % 12));
					} catch (NumberFormatException ignored) {
					}
				}
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
		return keys;
	}

	private void setText(Row row, int col, String value, CellStyle style) {
		Cell cell = row.createCell(col);
		cell.setCellValue(value != null ? value : "");
		cell.setCellStyle(style);
	}

	// ─── Final Norms Import ─────────────────────────────────────────────────────

	private String readString(Cell cell, DataFormatter formatter) {
		if (cell == null) {
			return null;
		}
		String v = formatter.formatCellValue(cell).trim();
		return v.isEmpty() ? null : v;
	}

	private Double readDouble(Cell cell) {
		if (cell == null) {
			return 0.0;
		}
		if (cell.getCellType() == CellType.NUMERIC) {
			return cell.getNumericCellValue();
		}
		String v = new DataFormatter().formatCellValue(cell).trim().replace(",", "");
		return v.isEmpty() ? 0.0 : Double.parseDouble(v);
	}

	public List<ModeWiseNormsDTO> readFinalNormsExcel(InputStream inputStream, String plantId) {
		boolean showWtAvg = showWtAverage(plantId);
		int remarksCol = showWtAvg ? 17 : 16;
		int idCol = remarksCol + 1;
		List<ModeWiseNormsDTO> resultList = new ArrayList<>();
		DataFormatter formatter = new DataFormatter();

		try (Workbook workbook = new XSSFWorkbook(inputStream)) {
			Sheet sheet = workbook.getSheetAt(0);
			for (int r = 1; r <= sheet.getLastRowNum(); r++) {
				Row row = sheet.getRow(r);
				if (row == null) {
					continue;
				}
				ModeWiseNormsDTO dto = new ModeWiseNormsDTO();
				try {
					dto.setNormType(readString(row.getCell(0), formatter));
					dto.setSapMaterialCode(readString(row.getCell(1), formatter));
					dto.setMaterialName(readString(row.getCell(2), formatter));
					dto.setUom(readString(row.getCell(3), formatter));
					dto.setApril(readDouble(row.getCell(4)));
					dto.setMay(readDouble(row.getCell(5)));
					dto.setJune(readDouble(row.getCell(6)));
					dto.setJuly(readDouble(row.getCell(7)));
					dto.setAugust(readDouble(row.getCell(8)));
					dto.setSeptember(readDouble(row.getCell(9)));
					dto.setOctober(readDouble(row.getCell(10)));
					dto.setNovember(readDouble(row.getCell(11)));
					dto.setDecember(readDouble(row.getCell(12)));
					dto.setJanuary(readDouble(row.getCell(13)));
					dto.setFebruary(readDouble(row.getCell(14)));
					dto.setMarch(readDouble(row.getCell(15)));
					if (showWtAvg) {
						dto.setWtAverage(readDouble(row.getCell(16)));
					}
					String remark = readString(row.getCell(remarksCol), formatter);
					dto.setRemark(remark != null ? remark : "");
					dto.setId(readString(row.getCell(idCol), formatter));
					dto.setMaterialFKId(readString(row.getCell(idCol + 1), formatter));
					dto.setNormParameterTypeId(readString(row.getCell(idCol + 2), formatter));
					String editable = readString(row.getCell(idCol + 3), formatter);
					dto.setIsEditable(editable != null ? Boolean.valueOf(editable) : null);
					dto.setPlantFKId(plantId);

					if (dto.getMaterialFKId() == null) {
						if (dto.getNormType() == null && dto.getMaterialName() == null) {
							continue; // blank row
						}
						dto.setSaveStatus("Failed");
						dto.setErrDescription("Material reference is missing");
					}
				} catch (Exception e) {
					dto.setSaveStatus("Failed");
					dto.setErrDescription(e.getMessage() != null ? e.getMessage() : "Failed to read row");
				}
				resultList.add(dto);
			}
		} catch (Exception e) {
			throw new RuntimeException("Failed to read Final Norms Excel", e);
		}
		return resultList;
	}

	@Override
	public AOPMessageVM importFinalNormsExcel(String year, String plantId, String mode, String method,
			MultipartFile file) {
		if (file == null || file.isEmpty() || file.getOriginalFilename() == null
				|| !file.getOriginalFilename().endsWith(".xlsx")) {
			throw new IllegalArgumentException("Invalid or empty Excel file.");
		}
		try {
			List<ModeWiseNormsDTO> data = readFinalNormsExcel(file.getInputStream(), plantId);
			
			List<ModeWiseNormsDTO> failedRecords = updateFinalNorms(year, plantId, mode, method, data);

			AOPMessageVM aopMessageVM = new AOPMessageVM();
			if (!failedRecords.isEmpty()) {
				byte[] fileByteArray = createFinalNormsExcel(year, plantId, mode, method, true, failedRecords);
				aopMessageVM.setData(Base64.getEncoder().encodeToString(fileByteArray));
				aopMessageVM.setCode(400);
				aopMessageVM.setMessage("Partial data has been saved");
			} else {
				aopMessageVM.setCode(200);
				aopMessageVM.setMessage("All data has been saved");
			}
			return aopMessageVM;
		} catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid argument", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to import Final Norms data", ex);
		}
	}

	private boolean isRemarkValid(MCUNormsValue existing, ModeWiseNormsDTO dto) {
		boolean monthChanged = isChanged(existing.getApril(), dto.getApril())
				|| isChanged(existing.getMay(), dto.getMay())
				|| isChanged(existing.getJune(), dto.getJune())
				|| isChanged(existing.getJuly(), dto.getJuly())
				|| isChanged(existing.getAugust(), dto.getAugust())
				|| isChanged(existing.getSeptember(), dto.getSeptember())
				|| isChanged(existing.getOctober(), dto.getOctober())
				|| isChanged(existing.getNovember(), dto.getNovember())
				|| isChanged(existing.getDecember(), dto.getDecember())
				|| isChanged(existing.getJanuary(), dto.getJanuary())
				|| isChanged(existing.getFebruary(), dto.getFebruary())
				|| isChanged(existing.getMarch(), dto.getMarch());
		if (!monthChanged) {
			return true;
		}
		String oldRemark = existing.getRemarks() == null ? "" : existing.getRemarks().trim();
		String newRemark = dto.getRemark() == null ? "" : dto.getRemark().trim();
		return !oldRemark.equals(newRemark);
	}

	private boolean isChanged(Double oldValue, Double newValue) {
		double oldVal = oldValue == null ? 0.0 : oldValue;
		double newVal = newValue == null ? 0.0 : newValue;
		return Double.compare(oldVal, newVal) != 0;
	}

	@Override
	public AOPMessageVM calculateFinalNorms(String year, String plantId, String Mode, String Method) {
		AOPMessageVM aopMessageVM = new AOPMessageVM();
		try {
			Plants plant = plantsRepository.findById(UUID.fromString(plantId)).get();
			Sites site = siteRepository.findById(plant.getSiteFkId()).get();
			Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
			String storedProcedure = vertical.getName() + "_" + site.getName() + "_CalculateFinalNorms";
			System.out.println(storedProcedure);
			Integer result=  executeDynamicUpdateProcedure(storedProcedure, plantId, year);
			aopCalculationRepository.deleteByPlantIdAndAopYearAndCalculationScreen(UUID.fromString(plantId),year,"final-norms");
			List<ScreenMapping> screenMappingList= screenMappingRepository.findByDependentScreen("final-norms");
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
	
	public int executeDynamicUpdateProcedure(String procedureName, String plantId,
			String aopYear) {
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
			throw new RestInvalidArgumentException("Invalid UUID format ", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}
	
}
