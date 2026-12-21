package com.wks.caseengine.service;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.Month;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.wks.caseengine.dto.ShutdownGradeWiseDTO;
import com.wks.caseengine.entity.AopCalculation;
import com.wks.caseengine.entity.NormParameters;
import com.wks.caseengine.entity.PlantMaintenance;
import com.wks.caseengine.entity.PlantMaintenanceTransaction;
import com.wks.caseengine.entity.ScreenMapping;
import com.wks.caseengine.message.vm.AOPMessageVM;
import com.wks.caseengine.repository.AopCalculationRepository;
import com.wks.caseengine.repository.NormParametersRepository;
import com.wks.caseengine.repository.PlantMaintenanceRepository;
import com.wks.caseengine.repository.PlantMaintenanceTransactionRepository;
import com.wks.caseengine.repository.ScreenMappingRepository;
import com.wks.caseengine.repository.ShutDownPlanRepository;
import com.wks.caseengine.repository.SlowdownPlanRepository;
import com.wks.caseengine.utility.Utility;

/**
 * Grade-wise slowdown plan (PE flavour only). Independent of the helpers in
 * {@link SlowdownPlanServiceImpl}.
 *
 * Excel layout (Reduced Rate column removed):
 * 0 Slowdown Desc | 1 Particulars | 2 Month | 3 Duration (hrs) | 4 Remarks | 5 Id (hidden) | 6 Product (hidden)
 * [7 Status | 8 Error Description] after a failed import.
 */
@Service
public class ShutdownGradeWiseServiceImpl implements ShutdownGradeWiseService {

	private static final String SLOWDOWN = "Slowdown";
	private static final String SUCCESS = "Success";
	private static final String FAILED = "Failed";
	private static final DateTimeFormatter COMPARISON_FORMATTER = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss");

	private static final int COL_DESC = 0;
	private static final int COL_PARTICULARS = 1;
	private static final int COL_MONTH = 2;
	private static final int COL_DURATION = 3;
	private static final int COL_REMARK = 4;
	private static final int COL_ID = 5;
	private static final int COL_PRODUCT = 6;

	@Autowired
	private SlowdownPlanRepository slowdownPlanRepository;

	@Autowired
	private ShutDownPlanRepository shutDownPlanRepository;

	@Autowired
	private PlantMaintenanceRepository plantMaintenanceRepository;

	@Autowired
	private PlantMaintenanceTransactionRepository plantMaintenanceTransactionRepository;

	@Autowired
	private ScreenMappingRepository screenMappingRepository;

	@Autowired
	private AopCalculationRepository aopCalculationRepository;

	@Autowired
	private NormParametersRepository normParametersRepository;

	// ------------------------------------------------------------------ GET

	@Override
	public List<ShutdownGradeWiseDTO> getShutdownGradeWise(UUID plantId, String maintenanceTypeName, String year) {
		List<Object[]> rows = slowdownPlanRepository.getShutdownGradeWiseData(maintenanceTypeName,
				plantId.toString(), year);
		List<ShutdownGradeWiseDTO> result = new ArrayList<>();
		if (rows == null) {
			return result;
		}
		for (Object[] r : rows) {
			ShutdownGradeWiseDTO dto = new ShutdownGradeWiseDTO();
			dto.setDiscription((String) r[0]);
			dto.setMaintStartDateTime((Date) r[1]);
			dto.setMaintEndDateTime((Date) r[2]);
			if (r[3] != null) {
				int totalMinutes = ((Number) r[3]).intValue();
				dto.setDurationInMins(totalMinutes);
				dto.setDurationInHrs(minutesToHrsMin(totalMinutes));
			}
			dto.setId(r[4] != null ? r[4].toString() : null);
			dto.setProduct(r[5] != null ? r[5].toString() : null);
			dto.setRemark(r[6] != null ? r[6].toString() : null);
			dto.setDisplayOrder(r[7] != null ? ((Number) r[7]).intValue() : null);
			dto.setProductName(r[8] != null ? r[8].toString() : null);
			dto.setMonth(r[9] != null ? r[9].toString() : null);
			dto.setAudityear(year);
			result.add(dto);
		}
		return result;
	}

	// ----------------------------------------------------------------- POST

	@Override
	public List<ShutdownGradeWiseDTO> saveShutdownGradeWise(UUID plantId, String maintenanceTypeName, List<ShutdownGradeWiseDTO> dtoList) {
		List<ShutdownGradeWiseDTO> failedList = new ArrayList<>();
		String year = null;
		try {
			UUID plantMaintenanceId = resolvePlantMaintenanceId(plantId, maintenanceTypeName);

			for (ShutdownGradeWiseDTO dto : dtoList) {
				if (FAILED.equalsIgnoreCase(dto.getSaveStatus())) {
					failedList.add(dto);
					continue;
				}

				year = dto.getAudityear();
				PlantMaintenanceTransaction entity;

				if (dto.getId() == null || dto.getId().isEmpty()) {
					entity = new PlantMaintenanceTransaction();
					entity.setId(UUID.randomUUID());
					entity.setPlantId(plantId);
					entity.setPlantMaintenanceFkId(plantMaintenanceId);
					entity.setNormParametersFKId(dto.getProductId());
					entity.setAuditYear(dto.getAudityear());
					entity.setCreatedOn(new Date());
				} else {
					entity = slowdownPlanRepository.findById(UUID.fromString(dto.getId())).orElse(null);
					if (entity == null) {
						fail(dto, "Failed to find existing record for ID: " + dto.getId());
						failedList.add(dto);
						continue;
					}
					// reamrk validation 
					if(!isRemarkValidForshutdownGradeWise(entity, dto)) {
						fail(dto, "Please Update Remarks.");
						failedList.add(dto);
						continue;
					}
					
				}

				entity.setDiscription(dto.getDiscription());
				entity.setDurationInMins(hrsMinToMinutes(dto.getDurationInHrs()));
				entity.setMaintForMonth(monthNumberOf(startOfMonth(dto.getMonth(), year)));
				entity.setRemarks(dto.getRemark());
				entity.setVersion("V1");
				entity.setUser(Utility.getUserName());

				slowdownPlanRepository.save(entity);
			}

			List<ScreenMapping> mappings = screenMappingRepository.findByDependentScreen("shutdown-plan");
			for (ScreenMapping mapping : mappings) {
				AopCalculation calc = new AopCalculation();
				calc.setAopYear(year);
				calc.setIsChanged(true);
				calc.setCalculationScreen(mapping.getCalculationScreen());
				calc.setPlantId(plantId);
				calc.setUpdatedScreen(mapping.getDependentScreen());
				aopCalculationRepository.save(calc);
			}
			return failedList;
		} catch (Exception ex) {
			throw new RuntimeException("Failed to save data", ex);
		}
	}

	private boolean isRemarkValidForshutdownGradeWise(PlantMaintenanceTransaction entity, ShutdownGradeWiseDTO dto) {

		String originalDesc = entity.getDiscription();
				String originalStart = formatDate(entity.getMaintStartDateTime());
				String originalEnd = formatDate(entity.getMaintEndDateTime());
				Double originalRate = entity.getRate();
				String originalRemark = entity.getRemarks();

				boolean fieldsChanged = !Objects.equals(originalDesc, entity.getDiscription())
						|| !Objects.equals(originalStart, formatDate(entity.getMaintStartDateTime()))
						|| !Objects.equals(originalEnd, formatDate(entity.getMaintEndDateTime()))
						|| !Objects.equals(originalRate, entity.getRate());
				if (fieldsChanged && Objects.equals(originalRemark, dto.getRemark())) {
					return false;
				}

				return true;
		
	}

	// --------------------------------------------------------------- EXPORT

	/** Maximum visible column width expressed in characters (Excel units: 1 char = 256 POI units). */
	private static final int MAX_COL_WIDTH_CHARS = 50;
	/** Padding added on top of the longest cell content to avoid a cramped look. */
	private static final int COL_WIDTH_PADDING = 4;

	@Override
	public byte[] exportShutdownGradeWise(String year, String plantId, String maintenanceTypeName, boolean isAfterSave,
			List<ShutdownGradeWiseDTO> dtoList) {
		try {
			if (!isAfterSave) {
				dtoList = getShutdownGradeWise(UUID.fromString(plantId), maintenanceTypeName, year);
			}

			Workbook workbook = new XSSFWorkbook();

			// ── Styles ────────────────────────────────────────────────────────────────
			// Header: bold + all borders
			CellStyle boldStyle = Utility.createBoldBorderedStyle(workbook);

			// Plain data cells: all borders
			CellStyle dataStyle = workbook.createCellStyle();
			dataStyle.setBorderTop(BorderStyle.THIN);
			dataStyle.setBorderBottom(BorderStyle.THIN);
			dataStyle.setBorderLeft(BorderStyle.THIN);
			dataStyle.setBorderRight(BorderStyle.THIN);

			// Numeric (duration) cells: 2-decimal format + all borders
			CellStyle decimalStyle = workbook.createCellStyle();
			decimalStyle.setDataFormat(workbook.createDataFormat().getFormat("0.00"));
			decimalStyle.setBorderTop(BorderStyle.THIN);
			decimalStyle.setBorderBottom(BorderStyle.THIN);
			decimalStyle.setBorderLeft(BorderStyle.THIN);
			decimalStyle.setBorderRight(BorderStyle.THIN);

			// Visible columns are editable; only hidden columns (Id, Product) stay locked.
			
			dataStyle.setLocked(false);
			decimalStyle.setLocked(false);

			CellStyle lockedStyle = workbook.createCellStyle();
			lockedStyle.cloneStyleFrom(dataStyle);
			lockedStyle.setLocked(true);

			Sheet sheet = workbook.createSheet("Sheet1");
			sheet.protectSheet("shutdown-grade-wise");

			// ── Headers ───────────────────────────────────────────────────────────────
			List<String> headers = new ArrayList<>(
					Arrays.asList("Slowdown Desc", "Particulars", "Month", "Duration (hrs)", "Remarks", "Id", "Product"));
			if (isAfterSave) {
				headers.add("Status");
				headers.add("Error Description");
			}

			// Track the longest content length in each column to drive column widths.
			int[] maxLen = new int[headers.size()];

			Row headerRow = sheet.createRow(0);
			for (int i = 0; i < headers.size(); i++) {
				Cell cell = headerRow.createCell(i);
				cell.setCellValue(headers.get(i));
				cell.setCellStyle(boldStyle);
				maxLen[i] = headers.get(i).length();
			}

			// ── Data rows ─────────────────────────────────────────────────────────────
			int rowNum = 1;
			for (ShutdownGradeWiseDTO dto : dtoList) {
				List<Object> values = new ArrayList<>();
				values.add(dto.getDiscription());
				values.add(resolveParticulars(dto));
				String month = dto.getMonth();
		
					try {
						// DB stores month as an integer (e.g. "4") – convert to full name
						month = Month.of(Integer.parseInt(month.trim()))
								.getDisplayName(TextStyle.FULL, Locale.ENGLISH);
					} catch (NumberFormatException ignored) {
						// Already a name (e.g. "APRIL") – leave as-is
					}
				
				values.add(month);
				values.add(dto.getDurationInHrs());
				values.add(dto.getRemark());
				values.add(dto.getId());
				values.add(dto.getProduct());
				if (isAfterSave) {
					values.add(dto.getSaveStatus());
					values.add(dto.getErrDescription());
				}

				Row row = sheet.createRow(rowNum++);
				for (int col = 0; col < values.size(); col++) {
					Cell cell = row.createCell(col);
					Object value = values.get(col);
					boolean hiddenCol = col == COL_ID || col == COL_PRODUCT;
					CellStyle textStyle = hiddenCol ? lockedStyle : dataStyle;
					if (value instanceof Number) {
						cell.setCellValue(((Number) value).doubleValue());
						cell.setCellStyle(col == COL_DURATION ? decimalStyle : textStyle);
						String rendered = String.format("%.2f", ((Number) value).doubleValue());
						maxLen[col] = Math.max(maxLen[col], rendered.length());
					} else if (value != null) {
						cell.setCellValue(value.toString());
						cell.setCellStyle(textStyle);
						maxLen[col] = Math.max(maxLen[col], value.toString().length());
					} else {
						cell.setCellValue("");
						cell.setCellStyle(textStyle);
					}
				}
			}

			// ── Hide sensitive columns & lock their width to 0 ────────────────────────
			// Setting width = 0 on hidden columns removes the resize handle, so users
			// cannot drag the column border to reveal the hidden content.
			// Unlocked default style for visible columns so empty/new rows are editable too.
			for (int i = 0; i < headers.size(); i++) {
				if (i != COL_ID && i != COL_PRODUCT) {
					sheet.setDefaultColumnStyle(i, dataStyle);
				}
			}
			sheet.setColumnHidden(COL_ID, true);
		//	sheet.setColumnWidth(COL_ID, 0);
			sheet.setColumnHidden(COL_PRODUCT, true);
		//	sheet.setColumnWidth(COL_PRODUCT, 0);

			// ── Dynamic widths for visible columns ────────────────────────────────────
			for (int i = 0; i < headers.size(); i++) {
				if (i == COL_ID || i == COL_PRODUCT) {
					continue; // already zeroed above
				}
				int charWidth = Math.min(maxLen[i] + COL_WIDTH_PADDING, MAX_COL_WIDTH_CHARS);
				sheet.setColumnWidth(i, charWidth * 256); // POI unit: 1/256th of one character width
			}

			ByteArrayOutputStream out = new ByteArrayOutputStream();
			workbook.write(out);
			workbook.close();
			return out.toByteArray();
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	// --------------------------------------------------------------- IMPORT

	@Override
	public AOPMessageVM importShutdownGradeWise(String year, UUID plantId, String maintenanceTypeName,
			MultipartFile file) {
		AOPMessageVM vm = new AOPMessageVM();
		try {
			List<ShutdownGradeWiseDTO> data = readExcel(file.getInputStream(), plantId, year, maintenanceTypeName);
			List<ShutdownGradeWiseDTO> failedList = saveShutdownGradeWise(plantId, maintenanceTypeName, data);

			if (failedList != null && !failedList.isEmpty()) {
				byte[] bytes = exportShutdownGradeWise(year, plantId.toString(), maintenanceTypeName, true, failedList);
				vm.setData(Base64.getEncoder().encodeToString(bytes));
				vm.setCode(400);
				vm.setMessage("Partial data has been saved");
			} else {
				vm.setCode(200);
				vm.setMessage("All data has been saved");
			}
			return vm;
		} catch (Exception e) {
			e.printStackTrace();
		}
		return null;
	}

	private List<ShutdownGradeWiseDTO> readExcel(InputStream inputStream, UUID plantId, String year,
			String maintenanceTypeName) {
		List<ShutdownGradeWiseDTO> dtoList = new ArrayList<>();
		DataFormatter formatter = new DataFormatter();

		try (Workbook workbook = new XSSFWorkbook(inputStream)) {
			Sheet sheet = workbook.getSheetAt(0);
			FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();

			for (int r = 1; r <= sheet.getLastRowNum(); r++) {
				Row row = sheet.getRow(r);
				if (row == null) {
					continue;
				}
				ShutdownGradeWiseDTO dto = new ShutdownGradeWiseDTO();
				try {
					dto.setAudityear(year);

					String desc = cellText(row.getCell(COL_DESC), formatter, evaluator);
					dto.setDiscription(desc);
					if (desc == null && cellText(row.getCell(COL_MONTH), formatter, evaluator) == null) {
						continue; // blank row
					}
					if (desc == null) {
						fail(dto, "Please enter shutdown description");
					}

					if (dto.getSaveStatus() == null) {
						boolean duplicate = dtoList.stream()
								.anyMatch(e -> desc.equals(e.getDiscription()) && SUCCESS.equals(e.getSaveStatus()));
						if (duplicate) {
							fail(dto, "Description cannot be duplicate");
						}
					}

					String particulars = cellText(row.getCell(COL_PARTICULARS), formatter, evaluator);
					dto.setProductName(particulars);
					if (dto.getSaveStatus() == null) {
						if (particulars == null) {
							fail(dto, "Please enter particulars");
						} else {
							UUID productId = normParametersRepository
									.findNormParameterIdByDisplayNameAndPlant(particulars.trim(), plantId);
							if (productId == null) {
								fail(dto, "Particulars not found");
							} else {
								dto.setProductId(productId);
								dto.setProduct(productId.toString());
							}
						}
					}

					String month = cellText(row.getCell(COL_MONTH), formatter, evaluator);
					dto.setMonth(month);
					if (dto.getSaveStatus() == null) {
						if (month == null) {
							fail(dto, "Please enter month");
						} else {
							Month validMonth = null;
							for (Month m : Month.values()) {
								if (m.getDisplayName(TextStyle.FULL, Locale.ENGLISH).equalsIgnoreCase(month)) {
									validMonth = m;
									break;
								}
							}
							if (validMonth == null) {
								fail(dto, "Invalid month '" + month + "'. Please enter a valid month name e.g. April, June");
							} else {
								// normalize to proper case, e.g. "april" -> "April"
								dto.setMonth(validMonth.getDisplayName(TextStyle.FULL, Locale.ENGLISH));
							}
						}
					}

					String duration = cellText(row.getCell(COL_DURATION), formatter, evaluator);
					if (duration == null) {
						if (dto.getSaveStatus() == null) {
							fail(dto, "Please enter duration");
						}
					} else {
						dto.setDurationInHrs(Double.parseDouble(duration));
					}

					String remark = cellText(row.getCell(COL_REMARK), formatter, evaluator);
					dto.setRemark(remark);
					if (dto.getSaveStatus() == null && (remark == null || remark.trim().isEmpty())) {
						fail(dto, "Please enter remark");
					}

					dto.setId(cellText(row.getCell(COL_ID), formatter, evaluator));

					if (dto.getId() == null && dto.getSaveStatus() == null) {
						List<Object[]> existing = slowdownPlanRepository.findDiscriptionByPlantIdAndType(
								maintenanceTypeName, plantId.toString(), year, dto.getDiscription());
						if (existing != null && !existing.isEmpty()) {
							fail(dto, "The Description " + dto.getDiscription()
									+ " already exists in the list. please enter unique description to avoid duplication.");
						}
					}

					if (dto.getSaveStatus() == null) {
						dto.setSaveStatus(SUCCESS);
					}
				} catch (Exception e) {
					e.printStackTrace();
					if (dto.getSaveStatus() == null) {
						fail(dto, e.getMessage() != null ? e.getMessage()
								: "An unexpected error occurred during processing.");
					}
				}
				dtoList.add(dto);
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
		return dtoList;
	}

	// ------------------------------------------------------ private helpers

	private UUID resolvePlantMaintenanceId(UUID plantId, String maintenanceTypeName) {
		UUID id = shutDownPlanRepository.findIdByPlantIdAndMaintenanceTypeName(plantId, maintenanceTypeName);
		if (id == null) {
			UUID typeId = plantMaintenanceTransactionRepository.findIdByName(maintenanceTypeName);
			PlantMaintenance pm = new PlantMaintenance();
			pm.setMaintenanceText(maintenanceTypeName);
			pm.setIsDefault(true);
			pm.setPlantFkId(plantId);
			pm.setMaintenanceTypeFkId(typeId);
			plantMaintenanceRepository.save(pm);
			id = shutDownPlanRepository.findIdByPlantIdAndMaintenanceTypeName(plantId, maintenanceTypeName);
		}
		return id;
	}

	private String resolveParticulars(ShutdownGradeWiseDTO dto) {
		if (dto.getProduct() == null) {
			return dto.getProductName();
		}
		try {
			Optional<NormParameters> np = normParametersRepository.findById(UUID.fromString(dto.getProduct()));
			return np.isPresent() ? np.get().getDisplayName() : dto.getProduct();
		} catch (Exception e) {
			return "Invalid Product ID";
		}
	}

	private void fail(ShutdownGradeWiseDTO dto, String message) {
		dto.setSaveStatus(FAILED);
		dto.setErrDescription(message);
	}

	/** Reads a cell as trimmed text; returns null for blank cells. */
	private String cellText(Cell cell, DataFormatter formatter, FormulaEvaluator evaluator) {
		if (cell == null || cell.getCellType() == CellType.BLANK) {
			return null;
		}
		String value;
		if (cell.getCellType() == CellType.NUMERIC) {
			double d = cell.getNumericCellValue();
			value = (d == Math.rint(d) && !Double.isInfinite(d)) ? String.valueOf((long) d) : String.valueOf(d);
		} else {
			value = formatter.formatCellValue(cell, evaluator);
		}
		value = value == null ? null : value.trim();
		return (value == null || value.isEmpty()) ? null : value;
	}

	/** Total minutes -> hours.minutes (e.g. 90 -> 1.30). */
	private double minutesToHrsMin(int totalMinutes) {
		return (totalMinutes / 60) + ((totalMinutes % 60) / 100.0);
	}

	/** Hours.minutes (e.g. 1.30) -> total minutes. */
	private int hrsMinToMinutes(Double hrs) {
		if (hrs == null) {
			return 0;
		}
		int hours = (int) Math.floor(hrs);
		int mins = (int) Math.round((hrs - hours) * 100);
		return hours * 60 + mins;
	}

	private String formatDate(Date date) {
		return date == null ? null
				: date.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime().format(COMPARISON_FORMATTER);
	}

	private int monthNumberOf(Date date) {
		return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate().getMonthValue();
	}

	private String monthNameOf(Date date) {
		return Month.of(monthNumberOf(date)).getDisplayName(TextStyle.FULL, Locale.ENGLISH);
	}

	private int fiscalYearFor(Month month, String financialYear) {
		String[] parts = financialYear.split("-");
		int startYear = Integer.parseInt(parts[0]);
		return month.getValue() <= 3 ? startYear + 1 : startYear;
	}

	private Date startOfMonth(String monthName, String financialYear) {
		Month month = Month.valueOf(monthName.trim().toUpperCase(Locale.ENGLISH));
		LocalDate first = LocalDate.of(fiscalYearFor(month, financialYear), month, 1);
		return Date.from(first.atStartOfDay(ZoneId.of("UTC")).toInstant());
	}

	private Date endOfMonth(String monthName, String financialYear) {
		Month month = Month.valueOf(monthName.trim().toUpperCase(Locale.ENGLISH));
		LocalDate last = YearMonth.of(fiscalYearFor(month, financialYear), month).atEndOfMonth();
		ZonedDateTime zdt = last.atStartOfDay(ZoneId.of("UTC"));
		return Date.from(zdt.toInstant());
	}
}
