package com.wks.caseengine.service;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.wks.caseengine.dto.JobWorkAvgNormsDTO;
import com.wks.caseengine.entity.Plants;
import com.wks.caseengine.entity.Verticals;
import com.wks.caseengine.message.vm.AOPMessageVM;
import com.wks.caseengine.repository.PlantsRepository;
import com.wks.caseengine.repository.SiteRepository;
import com.wks.caseengine.repository.VerticalsRepository;
import com.wks.caseengine.utility.AOPCalculationUtility;
import com.wks.caseengine.utility.Utility;

@Service
public class JobWorkAvgNormsServiceImpl implements JobWorkAvgNormsService {

    @Autowired
    private PlantsRepository plantsRepository;

    @Autowired
    private SiteRepository siteRepository;

    @Autowired
    private VerticalsRepository verticalRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private AOPCalculationUtility aopCalculationUtility;

    @Override
    public AOPMessageVM getJobWorkAvgNormsData(UUID plantId, String aopYear) {
        Plants plants = plantsRepository.findById(plantId)
                .orElseThrow(() -> new RuntimeException("Plant not found with id: " + plantId));
        String verticalName = verticalRepository.findById(plants.getVerticalFKId())
                .orElseThrow(() -> new RuntimeException("Vertical not found with id: " + plants.getVerticalFKId())).getName();
        String siteName = siteRepository.findById(plants.getSiteFkId())
                .orElseThrow(() -> new RuntimeException("Site not found with id: " + plants.getSiteFkId())).getName();

        String procedureName = verticalName + "_" + siteName + "_GetJobWorkAvgNormsData";
        String sql = "EXEC [" + procedureName + "] @PlantId = ?, @AopYear = ?";

        List<JobWorkAvgNormsDTO> list = jdbcTemplate.query(
            sql,
            (rs, rowNum) -> {
                JobWorkAvgNormsDTO dto = new JobWorkAvgNormsDTO();
                String materialIdStr = rs.getString("MaterialId");
                dto.setMaterialId(materialIdStr != null ? UUID.fromString(materialIdStr) : null);
                dto.setSapMatCode(rs.getString("SapMatCode"));
                dto.setMaterialName(rs.getString("MaterialName"));
                dto.setMaterialDisplayName(rs.getString("MaterialDisplayName"));
                dto.setUom(rs.getString("UOM"));

                Object isEditableObj = rs.getObject("isEditable");
                dto.setIsEditable(isEditableObj != null ? rs.getBoolean("isEditable") : true);

                Object isVisibleObj = rs.getObject("isVisible");
                dto.setIsVisible(isVisibleObj != null ? rs.getBoolean("isVisible") : true);

                String plantIdStr = rs.getString("PlantId");
                dto.setPlantId(plantIdStr != null ? UUID.fromString(plantIdStr) : plantId);

                String groupFkIdStr = rs.getString("GroupFkId");
                dto.setGroupFkId(groupFkIdStr != null ? UUID.fromString(groupFkIdStr) : null);
                dto.setGroupName(rs.getString("GroupName"));
                dto.setGroupDisplayName(rs.getString("GroupDisplayName"));

                String txnIdStr = rs.getString("TxnId");
                dto.setTxnId(txnIdStr != null ? UUID.fromString(txnIdStr) : null);
                dto.setAopYear(rs.getString("AopYear"));

                Object valObj = rs.getObject("Value");
                dto.setValue(valObj != null ? rs.getDouble("Value") : null);

                try {
                    dto.setRemarks(rs.getString("Remarks"));
                } catch (Exception e) {
                    dto.setRemarks(null);
                }

                dto.setPlantName(rs.getString("PlantName"));

                return dto;
            },
            plantId.toString(),
            aopYear
        );

        return AOPMessageVM.builder()
            .code(200)
            .message("Job work avg norms data fetched successfully")
            .data(list)
            .build();
    }

    @Override
    @Transactional
    public AOPMessageVM saveJobWorkAvgNormsData(List<JobWorkAvgNormsDTO> dtoList) {
        String userName = Utility.getUserName();
        if (userName == null || userName.trim().isEmpty()) {
            userName = "System";
        }

        UUID plantId = null;
        String aopYear = null;

        if (dtoList != null) {
            for (JobWorkAvgNormsDTO dto : dtoList) {
                if (dto.getMaterialId() == null || dto.getAopYear() == null) {
                    continue;
                }
                if (plantId == null && dto.getPlantId() != null) {
                    plantId = dto.getPlantId();
                }
                if (aopYear == null) {
                    aopYear = dto.getAopYear();
                }

                String checkSql = "SELECT COUNT(*) FROM [JobWorkAvgNormsTransaction] WHERE MaterialSelectionFkId = ? AND aopYear = ?";
                Integer count = jdbcTemplate.queryForObject(
                    checkSql,
                    Integer.class,
                    dto.getMaterialId().toString(),
                    dto.getAopYear()
                );

                if (count != null && count > 0) {
                    String updateSql = "UPDATE [JobWorkAvgNormsTransaction] SET [Value] = ?, [Remarks] = ?, UpdatedAt = GETDATE(), UpdatedBy = ? WHERE MaterialSelectionFkId = ? AND aopYear = ?";
                    jdbcTemplate.update(
                        updateSql,
                        dto.getValue(),
                        dto.getRemarks(),
                        userName,
                        dto.getMaterialId().toString(),
                        dto.getAopYear()
                    );
                } else {
                    String insertSql = "INSERT INTO [JobWorkAvgNormsTransaction] (UUID, MaterialSelectionFkId, [Value], [Remarks], aopYear, CreatedAt, CreatedBy) VALUES (?, ?, ?, ?, ?, GETDATE(), ?)";
                    jdbcTemplate.update(
                        insertSql,
                        UUID.randomUUID().toString(),
                        dto.getMaterialId().toString(),
                        dto.getValue(),
                        dto.getRemarks(),
                        dto.getAopYear(),
                        userName
                    );
                }
            }
        }

        if (plantId != null && aopYear != null) {
            Plants plant = plantsRepository.findById(plantId).orElse(null);
            if (plant != null && plant.getVerticalFKId() != null) {
                Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).orElse(null);
                if (vertical != null) {
                    String dependentScreen = aopCalculationUtility.resolveDependentScreen("configuration", vertical.getName());
                    aopCalculationUtility.enableCalculateButton(plantId.toString(), aopYear, dependentScreen);
                }
            }
        }

        return AOPMessageVM.builder()
            .code(200)
            .message("Job work avg norms values saved successfully")
            .build();
    }

    @Override
    public byte[] exportJobWorkAvgNormsExcel(UUID plantId, String aopYear) {
        return exportJobWorkAvgNormsExcel(plantId, aopYear, false, null);
    }

    @Override
    public byte[] exportJobWorkAvgNormsExcel(UUID plantId, String aopYear, boolean isAfterSave, List<JobWorkAvgNormsDTO> dtoList) {

        boolean isJobWorkAvgWithRemarks = isJobWorkAvgWithRemarks(plantId);

        if(isJobWorkAvgWithRemarks) { 
            return exportJobWorkAvgNormsWithRemarksExcel(plantId, aopYear, isAfterSave, dtoList);
        }

        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Job Work Avg Norms");

            // Header Font & Style
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.BLACK.getIndex());

            CellStyle headerStyle = workbook.createCellStyle();
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setBorderTop(BorderStyle.THIN);
            headerStyle.setBorderBottom(BorderStyle.THIN);
            headerStyle.setBorderLeft(BorderStyle.THIN);
            headerStyle.setBorderRight(BorderStyle.THIN);

            // Grey Locked Data Cell Style (for Unit, SAP MAT Code, Description, Material Group, Group Name, Status, Error Description)
            CellStyle greyLockedStyle = workbook.createCellStyle();
            greyLockedStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            greyLockedStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            greyLockedStyle.setLocked(true);
            greyLockedStyle.setBorderTop(BorderStyle.THIN);
            greyLockedStyle.setBorderBottom(BorderStyle.THIN);
            greyLockedStyle.setBorderLeft(BorderStyle.THIN);
            greyLockedStyle.setBorderRight(BorderStyle.THIN);

            // White Editable Data Cell Style (for JW Avg Norms)
            CellStyle whiteEditableStyle = workbook.createCellStyle();
            whiteEditableStyle.setFillForegroundColor(IndexedColors.WHITE.getIndex());
            whiteEditableStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            whiteEditableStyle.setLocked(false);
            whiteEditableStyle.setAlignment(HorizontalAlignment.RIGHT);
            whiteEditableStyle.setBorderTop(BorderStyle.THIN);
            whiteEditableStyle.setBorderBottom(BorderStyle.THIN);
            whiteEditableStyle.setBorderLeft(BorderStyle.THIN);
            whiteEditableStyle.setBorderRight(BorderStyle.THIN);

            // Headers with UOM
            List<String> headerNames = new ArrayList<>(Arrays.asList(
                "Unit",
                "SAP MAT Code",
                "Cat-Chem Material Description",
                "UOM",
                "JW Avg Norms",
                "Material Group",
                "Group Name"
            ));

            if (isAfterSave) {
                headerNames.add("Status");
                headerNames.add("Error Description");
            }

            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < headerNames.size(); i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headerNames.get(i));
                cell.setCellStyle(headerStyle);
            }

            // Fetch data if not provided
            if (!isAfterSave || dtoList == null) {
                AOPMessageVM response = getJobWorkAvgNormsData(plantId, aopYear);
                @SuppressWarnings("unchecked")
                List<JobWorkAvgNormsDTO> list = (List<JobWorkAvgNormsDTO>) response.getData();
                dtoList = list;
            }

            int rowIdx = 1;
            if (dtoList != null) {
                for (JobWorkAvgNormsDTO dto : dtoList) {
                    Row row = sheet.createRow(rowIdx++);

                    // 0: Unit (Grey & Locked)
                    Cell c0 = row.createCell(0);
                    c0.setCellValue(dto.getPlantName() != null ? dto.getPlantName() : "");
                    c0.setCellStyle(greyLockedStyle);

                    // 1: SAP MAT Code (Grey & Locked)
                    Cell c1 = row.createCell(1);
                    c1.setCellValue(dto.getSapMatCode() != null ? dto.getSapMatCode() : "");
                    c1.setCellStyle(greyLockedStyle);

                    // 2: Cat-Chem Material Description (Grey & Locked)
                    Cell c2 = row.createCell(2);
                    c2.setCellValue(dto.getMaterialDisplayName() != null ? dto.getMaterialDisplayName() : (dto.getMaterialName() != null ? dto.getMaterialName() : ""));
                    c2.setCellStyle(greyLockedStyle);

                    // 3: UOM (Grey & Locked)
                    Cell c3 = row.createCell(3);
                    c3.setCellValue(dto.getUom() != null ? dto.getUom() : "");
                    c3.setCellStyle(greyLockedStyle);

                    // 4: JW Avg Norms (White & Editable)
                    Cell c4 = row.createCell(4);
                    if (dto.getValue() != null) {
                        c4.setCellValue(dto.getValue());
                    } else {
                        c4.setCellValue("");
                    }
                    c4.setCellStyle(whiteEditableStyle);

                    // 5: Material Group (Grey & Locked)
                    boolean hasGroup = dto.getGroupFkId() != null || (dto.getGroupDisplayName() != null && !dto.getGroupDisplayName().trim().isEmpty());
                    Cell c5 = row.createCell(5);
                    c5.setCellValue(hasGroup ? "YES" : "NO");
                    c5.setCellStyle(greyLockedStyle);

                    // 6: Group Name (Grey & Locked)
                    Cell c6 = row.createCell(6);
                    c6.setCellValue(dto.getGroupDisplayName() != null ? dto.getGroupDisplayName() : "");
                    c6.setCellStyle(greyLockedStyle);

                    // If after save, add Status and Error Description
                    if (isAfterSave) {
                        Cell c7 = row.createCell(7);
                        String statusStr = dto.getSaveStatus() != null ? dto.getSaveStatus() : (dto.getStatus() != null ? dto.getStatus() : "");
                        c7.setCellValue(statusStr);
                        c7.setCellStyle(greyLockedStyle);

                        Cell c8 = row.createCell(8);
                        String errStr = dto.getErrDescription() != null ? dto.getErrDescription() : (dto.getErrorDescription() != null ? dto.getErrorDescription() : "");
                        c8.setCellValue(errStr);
                        c8.setCellStyle(greyLockedStyle);
                    }
                }
            }

            for (int i = 0; i < headerNames.size(); i++) {
                sheet.autoSizeColumn(i);
            }

            if (!isAfterSave) {
                // Protect sheet with empty password so locked cells cannot be edited, but unlocked cells (JW Avg Norms) can
                sheet.protectSheet("");
            }

            workbook.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Failed to export Job Work Avg Norms excel: " + e.getMessage(), e);
        }
    }

    @Override
    @Transactional
    public AOPMessageVM importJobWorkAvgNormsExcel(UUID plantId, String aopYear, MultipartFile file) {

        boolean isJobWorkAvgWithRemarks = isJobWorkAvgWithRemarks(plantId);

        if(isJobWorkAvgWithRemarks) { 
            return importJobWorkAvgNormsWithRemarksExcel(plantId, aopYear, file);
        }

        if (file == null || file.isEmpty()) {
            return AOPMessageVM.builder()
                .code(400)
                .message("Please select an Excel file to import.")
                .build();
        }

        try (InputStream is = file.getInputStream(); Workbook workbook = WorkbookFactory.create(is)) {
            Sheet sheet = workbook.getSheetAt(0);
            if (sheet == null || sheet.getPhysicalNumberOfRows() == 0) {
                return AOPMessageVM.builder()
                    .code(400)
                    .message("The Excel file has no sheets or rows.")
                    .build();
            }

            // Fetch existing master records to map by SAP MAT Code
            AOPMessageVM response = getJobWorkAvgNormsData(plantId, aopYear);
            @SuppressWarnings("unchecked")
            List<JobWorkAvgNormsDTO> existingList = (List<JobWorkAvgNormsDTO>) response.getData();

            Map<String, JobWorkAvgNormsDTO> matCodeMap = new HashMap<>();
            if (existingList != null) {
                for (JobWorkAvgNormsDTO dto : existingList) {
                    if (dto.getSapMatCode() != null) {
                        matCodeMap.put(dto.getSapMatCode().trim().toLowerCase(), dto);
                    }
                }
            }

            List<JobWorkAvgNormsDTO> importedList = new ArrayList<>();
            List<JobWorkAvgNormsDTO> toSaveList = new ArrayList<>();
            List<JobWorkAvgNormsDTO> failedList = new ArrayList<>();

            // Identify column indices dynamically from header row (Row 0)
            int unitCol = 0;
            int sapMatCol = 1;
            int descCol = 2;
            int uomCol = 3;
            int valCol = 4;
            int matGroupCol = 5;
            int groupNameCol = 6;

            Row headerRow = sheet.getRow(0);
            if (headerRow != null) {
                int totalCols = headerRow.getLastCellNum();
                for (int c = 0; c < totalCols; c++) {
                    String h = getCellValueAsString(headerRow.getCell(c));
                    if (h != null) {
                        String hClean = h.trim().toLowerCase();
                        if (hClean.contains("sap") && hClean.contains("mat")) {
                            sapMatCol = c;
                        } else if (hClean.contains("cat-chem") || hClean.contains("description")) {
                            descCol = c;
                        } else if (hClean.equals("uom")) {
                            uomCol = c;
                        } else if (hClean.contains("jw") || (hClean.contains("avg") && hClean.contains("norm"))) {
                            valCol = c;
                        } else if (hClean.contains("material group")) {
                            matGroupCol = c;
                        } else if (hClean.contains("group name")) {
                            groupNameCol = c;
                        } else if (hClean.equals("unit")) {
                            unitCol = c;
                        }
                    }
                }
            }

            int lastRow = sheet.getLastRowNum();
            for (int r = 1; r <= lastRow; r++) {
                Row row = sheet.getRow(r);
                if (row == null) continue;

                // Column: Unit
                String plantName = getCellValueAsString(row.getCell(unitCol));
                // Column: SAP MAT Code
                String sapMatCode = getCellValueAsString(row.getCell(sapMatCol));
                // Column: Material Description
                String matDescription = getCellValueAsString(row.getCell(descCol));
                // Column: UOM
                String uom = uomCol >= 0 ? getCellValueAsString(row.getCell(uomCol)) : null;
                // Column: Material Group
                String materialGroup = matGroupCol >= 0 ? getCellValueAsString(row.getCell(matGroupCol)) : null;
                // Column: Group Name
                String groupName = groupNameCol >= 0 ? getCellValueAsString(row.getCell(groupNameCol)) : null;

                // Check if the entire row is blank
                Cell valCell = row.getCell(valCol);
                String valStr = getCellValueAsString(valCell);
                if ((sapMatCode == null || sapMatCode.trim().isEmpty())
                        && (matDescription == null || matDescription.trim().isEmpty())
                        && (valStr == null || valStr.trim().isEmpty())) {
                    continue;
                }

                JobWorkAvgNormsDTO dto = new JobWorkAvgNormsDTO();
                dto.setPlantName(plantName);
                dto.setSapMatCode(sapMatCode);
                dto.setMaterialDisplayName(matDescription);
                dto.setUom(uom);
                dto.setGroupDisplayName(groupName);
                dto.setAopYear(aopYear);

                // Match with master data by SAP MAT Code
                JobWorkAvgNormsDTO matchDto = sapMatCode != null ? matCodeMap.get(sapMatCode.trim().toLowerCase()) : null;

                if (matchDto == null) {
                    dto.setSaveStatus("Failed");
                    dto.setStatus("Failed");
                    dto.setErrDescription("SAP MAT Code '" + (sapMatCode != null ? sapMatCode : "") + "' not found in master data for plant.");
                    dto.setErrorDescription(dto.getErrDescription());
                    failedList.add(dto);
                    importedList.add(dto);
                    continue;
                }

                // Copy master attributes
                dto.setMaterialId(matchDto.getMaterialId());
                dto.setPlantId(matchDto.getPlantId());
                dto.setPlantName(matchDto.getPlantName());
                dto.setGroupFkId(matchDto.getGroupFkId());
                dto.setGroupDisplayName(matchDto.getGroupDisplayName());
                dto.setMaterialDisplayName(matchDto.getMaterialDisplayName());
                if (dto.getUom() == null || dto.getUom().trim().isEmpty()) {
                    dto.setUom(matchDto.getUom());
                }
                dto.setRemarks(matchDto.getRemarks());

                // Number Validation on Column 3: JW Avg Norms
                Double value = null;
                String errorMsg = null;

                if (valCell != null && valCell.getCellType() != CellType.BLANK) {
                    if (valCell.getCellType() == CellType.NUMERIC) {
                        value = valCell.getNumericCellValue();
                        if (value < 0) {
                            errorMsg = "JW Avg Norms value cannot be negative.";
                        }
                    } else if (valCell.getCellType() == CellType.STRING) {
                        String str = valCell.getStringCellValue().trim();
                        if (!str.isEmpty()) {
                            try {
                                value = Double.parseDouble(str);
                                if (value < 0) {
                                    errorMsg = "JW Avg Norms value cannot be negative.";
                                }
                            } catch (NumberFormatException nfe) {
                                errorMsg = "Invalid number format for JW Avg Norms: '" + str + "'";
                            }
                        }
                    } else if (valCell.getCellType() == CellType.FORMULA) {
                        try {
                            value = valCell.getNumericCellValue();
                            if (value < 0) {
                                errorMsg = "JW Avg Norms value cannot be negative.";
                            }
                        } catch (Exception e) {
                            try {
                                String formulaStr = valCell.getStringCellValue().trim();
                                value = Double.parseDouble(formulaStr);
                                if (value < 0) {
                                    errorMsg = "JW Avg Norms value cannot be negative.";
                                }
                            } catch (Exception ex) {
                                errorMsg = "Invalid formula value for JW Avg Norms.";
                            }
                        }
                    } else {
                        errorMsg = "Invalid cell data format for JW Avg Norms.";
                    }
                }

                dto.setValue(value);

                if (errorMsg != null) {
                    dto.setSaveStatus("Failed");
                    dto.setStatus("Failed");
                    dto.setErrDescription(errorMsg);
                    dto.setErrorDescription(errorMsg);
                    failedList.add(dto);
                } else {
                    dto.setSaveStatus("Success");
                    dto.setStatus("Success");
                    toSaveList.add(dto);
                }

                importedList.add(dto);
            }

            if (importedList.isEmpty()) {
                return AOPMessageVM.builder()
                    .code(400)
                    .message("No records found in Excel file.")
                    .build();
            }

            AOPMessageVM aopMessageVM = new AOPMessageVM();

            if (!failedList.isEmpty()) {
                // Save valid records partially if any exist
                if (!toSaveList.isEmpty()) {
                    saveJobWorkAvgNormsData(toSaveList);
                }

                // Generate Error File with Status and Error Description columns
                byte[] fileByteArray = exportJobWorkAvgNormsExcel(plantId, aopYear, true, importedList);
                String base64File = Base64.getEncoder().encodeToString(fileByteArray);

                aopMessageVM.setData(base64File);
                aopMessageVM.setCode(400);
                aopMessageVM.setMessage("Import failed with " + failedList.size() + " validation errors. Please check the downloaded error file.");
            } else {
                saveJobWorkAvgNormsData(toSaveList);
                aopMessageVM.setCode(200);
                aopMessageVM.setMessage("Successfully imported " + toSaveList.size() + " Job Work Avg Norms records.");
            }

            return aopMessageVM;
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Failed to import Job Work Avg Norms excel: " + e.getMessage(), e);
        }
    }

    @Override
    public byte[] exportJobWorkAvgNormsWithRemarksExcel(UUID plantId, String aopYear, boolean isAfterSave, List<JobWorkAvgNormsDTO> dtoList) {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Job Work Avg Norms");

            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.BLACK.getIndex());

            CellStyle headerStyle = workbook.createCellStyle();
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setBorderTop(BorderStyle.THIN);
            headerStyle.setBorderBottom(BorderStyle.THIN);
            headerStyle.setBorderLeft(BorderStyle.THIN);
            headerStyle.setBorderRight(BorderStyle.THIN);

            CellStyle greyLockedStyle = workbook.createCellStyle();
            greyLockedStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            greyLockedStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            greyLockedStyle.setLocked(true);
            greyLockedStyle.setBorderTop(BorderStyle.THIN);
            greyLockedStyle.setBorderBottom(BorderStyle.THIN);
            greyLockedStyle.setBorderLeft(BorderStyle.THIN);
            greyLockedStyle.setBorderRight(BorderStyle.THIN);

            CellStyle whiteEditableStyle = workbook.createCellStyle();
            whiteEditableStyle.setFillForegroundColor(IndexedColors.WHITE.getIndex());
            whiteEditableStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            whiteEditableStyle.setLocked(false);
            whiteEditableStyle.setAlignment(HorizontalAlignment.RIGHT);
            whiteEditableStyle.setBorderTop(BorderStyle.THIN);
            whiteEditableStyle.setBorderBottom(BorderStyle.THIN);
            whiteEditableStyle.setBorderLeft(BorderStyle.THIN);
            whiteEditableStyle.setBorderRight(BorderStyle.THIN);

            // Remarks: editable text cell (left aligned)
            CellStyle remarksEditableStyle = workbook.createCellStyle();
            remarksEditableStyle.setFillForegroundColor(IndexedColors.WHITE.getIndex());
            remarksEditableStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            remarksEditableStyle.setLocked(false);
            remarksEditableStyle.setAlignment(HorizontalAlignment.LEFT);
            remarksEditableStyle.setBorderTop(BorderStyle.THIN);
            remarksEditableStyle.setBorderBottom(BorderStyle.THIN);
            remarksEditableStyle.setBorderLeft(BorderStyle.THIN);
            remarksEditableStyle.setBorderRight(BorderStyle.THIN);

            List<String> headerNames = new ArrayList<>(Arrays.asList(
                "Unit",
                "SAP MAT Code",
                "Cat-Chem Material Description",
                "UOM",
                "JW Avg Norms",
                "Material Group",
                "Group Name",
                "Remarks"
            ));

            if (isAfterSave) {
                headerNames.add("Status");
                headerNames.add("Error Description");
            }

            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < headerNames.size(); i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headerNames.get(i));
                cell.setCellStyle(headerStyle);
            }

            if (!isAfterSave || dtoList == null) {
                AOPMessageVM response = getJobWorkAvgNormsData(plantId, aopYear);
                @SuppressWarnings("unchecked")
                List<JobWorkAvgNormsDTO> list = (List<JobWorkAvgNormsDTO>) response.getData();
                dtoList = list;
            }

            int rowIdx = 1;
            if (dtoList != null) {
                for (JobWorkAvgNormsDTO dto : dtoList) {
                    Row row = sheet.createRow(rowIdx++);

                    Cell c0 = row.createCell(0);
                    c0.setCellValue(dto.getPlantName() != null ? dto.getPlantName() : "");
                    c0.setCellStyle(greyLockedStyle);

                    Cell c1 = row.createCell(1);
                    c1.setCellValue(dto.getSapMatCode() != null ? dto.getSapMatCode() : "");
                    c1.setCellStyle(greyLockedStyle);

                    Cell c2 = row.createCell(2);
                    c2.setCellValue(dto.getMaterialDisplayName() != null ? dto.getMaterialDisplayName() : (dto.getMaterialName() != null ? dto.getMaterialName() : ""));
                    c2.setCellStyle(greyLockedStyle);

                    Cell c3 = row.createCell(3);
                    c3.setCellValue(dto.getUom() != null ? dto.getUom() : "");
                    c3.setCellStyle(greyLockedStyle);

                    Cell c4 = row.createCell(4);
                    if (dto.getValue() != null) {
                        c4.setCellValue(dto.getValue());
                    } else {
                        c4.setCellValue("");
                    }
                    c4.setCellStyle(whiteEditableStyle);

                    boolean hasGroup = dto.getGroupFkId() != null || (dto.getGroupDisplayName() != null && !dto.getGroupDisplayName().trim().isEmpty());
                    Cell c5 = row.createCell(5);
                    c5.setCellValue(hasGroup ? "YES" : "NO");
                    c5.setCellStyle(greyLockedStyle);

                    Cell c6 = row.createCell(6);
                    c6.setCellValue(dto.getGroupDisplayName() != null ? dto.getGroupDisplayName() : "");
                    c6.setCellStyle(greyLockedStyle);

                    // 7: Remarks (White & Editable)
                    Cell c7 = row.createCell(7);
                    c7.setCellValue(dto.getRemarks() != null ? dto.getRemarks() : "");
                    c7.setCellStyle(remarksEditableStyle);

                    if (isAfterSave) {
                        Cell c8 = row.createCell(8);
                        String statusStr = dto.getSaveStatus() != null ? dto.getSaveStatus() : (dto.getStatus() != null ? dto.getStatus() : "");
                        c8.setCellValue(statusStr);
                        c8.setCellStyle(greyLockedStyle);

                        Cell c9 = row.createCell(9);
                        String errStr = dto.getErrDescription() != null ? dto.getErrDescription() : (dto.getErrorDescription() != null ? dto.getErrorDescription() : "");
                        c9.setCellValue(errStr);
                        c9.setCellStyle(greyLockedStyle);
                    }
                }
            }

            for (int i = 0; i < headerNames.size(); i++) {
                sheet.autoSizeColumn(i);
            }

            if (!isAfterSave) {
                // Locked cells are read-only; JW Avg Norms and Remarks remain editable
                sheet.protectSheet("");
            }

            workbook.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Failed to export Job Work Avg Norms excel with remarks: " + e.getMessage(), e);
        }
    }

    @Override
    @Transactional
    public AOPMessageVM importJobWorkAvgNormsWithRemarksExcel(UUID plantId, String aopYear, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return AOPMessageVM.builder()
                .code(400)
                .message("Please select an Excel file to import.")
                .build();
        }

        try (InputStream is = file.getInputStream(); Workbook workbook = WorkbookFactory.create(is)) {
            Sheet sheet = workbook.getSheetAt(0);
            if (sheet == null || sheet.getPhysicalNumberOfRows() == 0) {
                return AOPMessageVM.builder()
                    .code(400)
                    .message("The Excel file has no sheets or rows.")
                    .build();
            }

            AOPMessageVM response = getJobWorkAvgNormsData(plantId, aopYear);
            @SuppressWarnings("unchecked")
            List<JobWorkAvgNormsDTO> existingList = (List<JobWorkAvgNormsDTO>) response.getData();

            Map<String, JobWorkAvgNormsDTO> matCodeMap = new HashMap<>();
            if (existingList != null) {
                for (JobWorkAvgNormsDTO dto : existingList) {
                    if (dto.getSapMatCode() != null) {
                        matCodeMap.put(dto.getSapMatCode().trim().toLowerCase(), dto);
                    }
                }
            }

            List<JobWorkAvgNormsDTO> importedList = new ArrayList<>();
            List<JobWorkAvgNormsDTO> toSaveList = new ArrayList<>();
            List<JobWorkAvgNormsDTO> failedList = new ArrayList<>();

            int unitCol = 0;
            int sapMatCol = 1;
            int descCol = 2;
            int uomCol = 3;
            int valCol = 4;
            int matGroupCol = 5;
            int groupNameCol = 6;
            int remarksCol = 7;

            Row headerRow = sheet.getRow(0);
            if (headerRow != null) {
                int totalCols = headerRow.getLastCellNum();
                for (int c = 0; c < totalCols; c++) {
                    String h = getCellValueAsString(headerRow.getCell(c));
                    if (h != null) {
                        String hClean = h.trim().toLowerCase();
                        if (hClean.contains("sap") && hClean.contains("mat")) {
                            sapMatCol = c;
                        } else if (hClean.contains("cat-chem") || hClean.contains("description")) {
                            descCol = c;
                        } else if (hClean.equals("uom")) {
                            uomCol = c;
                        } else if (hClean.contains("jw") || (hClean.contains("avg") && hClean.contains("norm"))) {
                            valCol = c;
                        } else if (hClean.contains("material group")) {
                            matGroupCol = c;
                        } else if (hClean.contains("group name")) {
                            groupNameCol = c;
                        } else if (hClean.contains("remark")) {
                            remarksCol = c;
                        } else if (hClean.equals("unit")) {
                            unitCol = c;
                        }
                    }
                }
            }

            int lastRow = sheet.getLastRowNum();
            for (int r = 1; r <= lastRow; r++) {
                Row row = sheet.getRow(r);
                if (row == null) continue;

                String plantName = getCellValueAsString(row.getCell(unitCol));
                String sapMatCode = getCellValueAsString(row.getCell(sapMatCol));
                String matDescription = getCellValueAsString(row.getCell(descCol));
                String uom = getCellValueAsString(row.getCell(uomCol));
                String groupName = getCellValueAsString(row.getCell(groupNameCol));
                String remarks = getCellValueAsString(row.getCell(remarksCol));
                if (remarks != null && remarks.trim().isEmpty()) {
                    remarks = null;
                }

                Cell valCell = row.getCell(valCol);
                String valStr = getCellValueAsString(valCell);
                if ((sapMatCode == null || sapMatCode.trim().isEmpty())
                        && (matDescription == null || matDescription.trim().isEmpty())
                        && (valStr == null || valStr.trim().isEmpty())
                        && remarks == null) {
                    continue;
                }

                JobWorkAvgNormsDTO dto = new JobWorkAvgNormsDTO();
                dto.setPlantName(plantName);
                dto.setSapMatCode(sapMatCode);
                dto.setMaterialDisplayName(matDescription);
                dto.setUom(uom);
                dto.setGroupDisplayName(groupName);
                dto.setRemarks(remarks);
                dto.setAopYear(aopYear);

                JobWorkAvgNormsDTO matchDto = sapMatCode != null ? matCodeMap.get(sapMatCode.trim().toLowerCase()) : null;

                if (matchDto == null) {
                    dto.setSaveStatus("Failed");
                    dto.setStatus("Failed");
                    dto.setErrDescription("SAP MAT Code '" + (sapMatCode != null ? sapMatCode : "") + "' not found in master data for plant.");
                    dto.setErrorDescription(dto.getErrDescription());
                    failedList.add(dto);
                    importedList.add(dto);
                    continue;
                }

                dto.setMaterialId(matchDto.getMaterialId());
                dto.setPlantId(matchDto.getPlantId());
                dto.setPlantName(matchDto.getPlantName());
                dto.setGroupFkId(matchDto.getGroupFkId());
                dto.setGroupDisplayName(matchDto.getGroupDisplayName());
                dto.setMaterialDisplayName(matchDto.getMaterialDisplayName());
                if (dto.getUom() == null || dto.getUom().trim().isEmpty()) {
                    dto.setUom(matchDto.getUom());
                }

                Double value = null;
                String errorMsg = null;

                if (valCell != null && valCell.getCellType() != CellType.BLANK) {
                    if (valCell.getCellType() == CellType.NUMERIC) {
                        value = valCell.getNumericCellValue();
                    } else if (valCell.getCellType() == CellType.STRING) {
                        String str = valCell.getStringCellValue().trim();
                        if (!str.isEmpty()) {
                            try {
                                value = Double.parseDouble(str);
                            } catch (NumberFormatException nfe) {
                                errorMsg = "Invalid number format for JW Avg Norms: '" + str + "'";
                            }
                        }
                    } else if (valCell.getCellType() == CellType.FORMULA) {
                        try {
                            value = valCell.getNumericCellValue();
                        } catch (Exception e) {
                            try {
                                value = Double.parseDouble(valCell.getStringCellValue().trim());
                            } catch (Exception ex) {
                                errorMsg = "Invalid formula value for JW Avg Norms.";
                            }
                        }
                    } else {
                        errorMsg = "Invalid cell data format for JW Avg Norms.";
                    }
                    if (errorMsg == null && value != null && value < 0) {
                        errorMsg = "JW Avg Norms value cannot be negative.";
                    }
                }

                dto.setValue(value);

                if (errorMsg != null) {
                    dto.setSaveStatus("Failed");
                    dto.setStatus("Failed");
                    dto.setErrDescription(errorMsg);
                    dto.setErrorDescription(errorMsg);
                    failedList.add(dto);
                } else {
                    dto.setSaveStatus("Success");
                    dto.setStatus("Success");
                    toSaveList.add(dto);
                }

                importedList.add(dto);
            }

            if (importedList.isEmpty()) {
                return AOPMessageVM.builder()
                    .code(400)
                    .message("No records found in Excel file.")
                    .build();
            }

            AOPMessageVM aopMessageVM = new AOPMessageVM();

            if (!failedList.isEmpty()) {
                if (!toSaveList.isEmpty()) {
                    saveJobWorkAvgNormsData(toSaveList);
                }

                byte[] fileByteArray = exportJobWorkAvgNormsWithRemarksExcel(plantId, aopYear, true, importedList);
                String base64File = Base64.getEncoder().encodeToString(fileByteArray);

                aopMessageVM.setData(base64File);
                aopMessageVM.setCode(400);
                aopMessageVM.setMessage("Import failed with " + failedList.size() + " validation errors. Please check the downloaded error file.");
            } else {
                saveJobWorkAvgNormsData(toSaveList);
                aopMessageVM.setCode(200);
                aopMessageVM.setMessage("Successfully imported " + toSaveList.size() + " Job Work Avg Norms records.");
            }

            return aopMessageVM;
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Failed to import Job Work Avg Norms excel with remarks: " + e.getMessage(), e);
        }
    }

    private String getCellValueAsString(Cell cell) {
        if (cell == null) return null;
        if (cell.getCellType() == CellType.STRING) {
            return cell.getStringCellValue() != null ? cell.getStringCellValue().trim() : null;
        } else if (cell.getCellType() == CellType.NUMERIC) {
            long longVal = (long) cell.getNumericCellValue();
            double doubleVal = cell.getNumericCellValue();
            if (doubleVal == (double) longVal) {
                return String.valueOf(longVal);
            }
            return String.valueOf(doubleVal);
        } else if (cell.getCellType() == CellType.BOOLEAN) {
            return String.valueOf(cell.getBooleanCellValue());
        } else if (cell.getCellType() == CellType.FORMULA) {
            try {
                return cell.getStringCellValue() != null ? cell.getStringCellValue().trim() : null;
            } catch (Exception e) {
                return String.valueOf(cell.getNumericCellValue());
            }
        }
        return null;
    }

    private boolean isJobWorkAvgWithRemarks(UUID plantId) { 
        Plants plants = plantsRepository.findById(plantId).get();
        String verticalName = verticalRepository.findById(plants.getVerticalFKId()).get().getName();
        String siteName = siteRepository.findById(plants.getSiteFkId()).get().getName();

        boolean vgoht = verticalName.equalsIgnoreCase("VGOHT");

        return vgoht;
    }

 }

