package com.wks.caseengine.service;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.Calendar;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.wks.caseengine.dto.PlantCapacitiesTranscationDTO;
import com.wks.caseengine.dto.RefineryShutdownDTO;
import com.wks.caseengine.dto.RefinerySlowdownTranscationDTO;
import com.wks.caseengine.dto.PlantsDTO;
import com.wks.caseengine.dto.ProfitCenterDTO;
import com.wks.caseengine.dto.NormsMaterialDropdownDTO;
import com.wks.caseengine.dto.ThroughputNormsDTO;
import com.wks.caseengine.dto.JwUnitDTO;
import com.wks.caseengine.dto.LabCostDTO;
import com.wks.caseengine.dto.FixedBedAndLabCostDTO;
import com.wks.caseengine.dto.FixedBedCostCenterDropdownDTO;
import com.wks.caseengine.dto.SitesDTO;
import com.wks.caseengine.dto.UomDropdownDTO;
import com.wks.caseengine.dto.VerticalsDTO;
import com.wks.caseengine.entity.NormAttributeTransactions;
import com.wks.caseengine.entity.Plants;
import com.wks.caseengine.entity.Sites;
import com.wks.caseengine.entity.Verticals;
import com.wks.caseengine.message.vm.AOPMessageVM;
import com.wks.caseengine.repository.NormAttributeTransactionsRepository;
import com.wks.caseengine.repository.PlantsRepository;
import com.wks.caseengine.repository.SiteRepository;
import com.wks.caseengine.repository.VerticalsRepository;
import com.wks.caseengine.utility.Utility;

@Service
public class RefineryAopBudgetServiceImpl implements RefineryAopBudgetService {
    
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private VerticalsService verticalsService;

    @Autowired
    private PlantsRepository plantsRepository;

    @Autowired
    private VerticalsRepository verticalsRepository;

    @Autowired
    private SiteRepository sitesRepository;

    @Autowired
    private NormAttributeTransactionsRepository normAttributeTransactionsRepository;

    @Override
    @Transactional
    public AOPMessageVM getPlantCapacitiesTranscation(String plantId, String aopYear) {
        try {
            String sql = "EXEC Sp_GetPlantCapacitiesTranscation @plantId = ?, @aopYear = ?";

            List<PlantCapacitiesTranscationDTO> data = jdbcTemplate.query(sql, (rs, rowNum) ->
                PlantCapacitiesTranscationDTO.builder()
                    .transactionId(rs.getString("transactionId"))
                    .masterId(rs.getString("masterId"))
                    .siteName(rs.getString("siteName"))
                    .plantName(rs.getString("plantName"))
                    .uom(rs.getString("UOM"))
                    .min(rs.getDouble("min"))
                    .max(rs.getDouble("max"))
                    .remarks(rs.getString("remarks"))
                    .aopYear(rs.getString("aopYear"))
                    .displayOrder(rs.getInt("displayOrder"))
                    .isEditable(rs.getBoolean("isEditable"))
                    .isVisible(rs.getBoolean("isVisible"))
                    .build(), plantId, aopYear);

           AOPMessageVM response = new AOPMessageVM();
           response.setCode(200);
           response.setData(data);
           response.setMessage("Data fetched successfully");
           return response;

        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    @Transactional
    public List<PlantCapacitiesTranscationDTO> savePlantCapacitiesTranscation(List<PlantCapacitiesTranscationDTO> plantCapacitiesTranscationDTOs) {
       
            String updatedBy = Utility.getUserName();
           
            List<PlantCapacitiesTranscationDTO> failedRecords = new ArrayList<>();

            for (PlantCapacitiesTranscationDTO dto : plantCapacitiesTranscationDTOs) {
                minMaxValidation(dto);
                // skip records with failed validations
                if(dto.getSaveStatus() != null && dto.getSaveStatus().equals("Failed")) {
                    failedRecords.add(dto);
                    continue;
                }
                if (dto.getTransactionId() == null) {
                    String insertSql = "INSERT INTO PlantCapacityTransaction (id, masterId, min, max, remarks, plantId, aopYear, modifiedBy, modifiedOn) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
                    jdbcTemplate.update(insertSql,
                        UUID.randomUUID().toString(),
                        dto.getMasterId().toString(),
                        dto.getMin(),
                        dto.getMax(),
                        dto.getRemarks(),
                        dto.getPlantId(),
                        dto.getAopYear(),
                        updatedBy,
                        new Date());
                    continue;
                }

                PlantCapacitiesTranscationDTO existing = fetchExistingPlantCapacitiesRecord(dto.getTransactionId());
                if (existing == null) {  
                    throw new RuntimeException("Record not found");
                }
                validateRemarkChangeForPlantCapacities(existing, dto);

                // skip records with failed validations
                if(dto.getSaveStatus() != null && dto.getSaveStatus().equals("Failed")) {
                    failedRecords.add(dto);
                    continue;
                }
               

                String updateSql = "UPDATE PlantCapacityTransaction " +
                    "SET min = ?, max = ?, remarks = ?, modifiedBy = ?, modifiedOn = ? " +
                    "WHERE id = ?";
                jdbcTemplate.update(updateSql,
                    dto.getMin(),
                    dto.getMax(),
                    dto.getRemarks(),
                    updatedBy,
                    new Date(),
                    dto.getTransactionId());
            }

            return failedRecords;

       
    }

    private PlantCapacitiesTranscationDTO fetchExistingPlantCapacitiesRecord(String transactionId) {
        String sql = "SELECT id, min, max, remarks FROM PlantCapacityTransaction WHERE id = ?";
        List<PlantCapacitiesTranscationDTO> results = jdbcTemplate.query(sql, (rs, rowNum) ->
            PlantCapacitiesTranscationDTO.builder()
                .transactionId(rs.getString("id"))
                .min(rs.getDouble("min"))
                .max(rs.getDouble("max"))
                .remarks(rs.getString("remarks"))
                .build(), transactionId);
        return results.isEmpty() ? null : results.get(0);
    }

    private boolean hasBusinessFieldsChanged(PlantCapacitiesTranscationDTO existing, PlantCapacitiesTranscationDTO incoming) {
        return !Objects.equals(existing.getMin(), incoming.getMin())
            || !Objects.equals(existing.getMax(), incoming.getMax());
    }

    private void validateRemarkChangeForPlantCapacities(PlantCapacitiesTranscationDTO existing, PlantCapacitiesTranscationDTO incoming) {
      
        if (hasBusinessFieldsChanged(existing, incoming)
                && normalise(existing.getRemarks()).equals(normalise(incoming.getRemarks()))) {
            incoming.setSaveStatus("Failed");
            incoming.setErrDescription("Please update remarks");
            return;
        }
       
        return;
    }

    private String normalise(String value) {
        return value == null ? "" : value.trim();
    }

    private void minMaxValidation(PlantCapacitiesTranscationDTO dto) {
        if (dto.getMin() != null && dto.getMax() != null && dto.getMin() > dto.getMax()) {
            dto.setSaveStatus("Failed");
            dto.setErrDescription("Min value cannot be greater than max value");
            return;
        }
        return;
    }

    // ─── Plant Capacities Export ──────────────────────────────────────────────────

    @Override
    @SuppressWarnings("unchecked")
    public byte[] createPlantCapacitiesExcel(String plantId, String aopYear, boolean isAfterSave, List<PlantCapacitiesTranscationDTO> dtoList) {
        try {
            if (!isAfterSave) {
                AOPMessageVM result = getPlantCapacitiesTranscation(plantId, aopYear);
                dtoList = (List<PlantCapacitiesTranscationDTO>) result.getData();
            }

            Workbook workbook = new XSSFWorkbook();
            Sheet sheet = workbook.createSheet("PlantCapacities");
            int currentRow = 0;

            // Columns 0-5 are visible; 6=TransactionId and 7=MasterId are hidden (used on import)
            // When isAfterSave, columns 8=Status and 9=Error Description are appended
            List<String> headers = new ArrayList<>(Arrays.asList("Site", "Plant", "UOM", "Min", "Max", "Remarks", "TransactionId", "MasterId"));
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

            CellStyle greyStyle = Utility.createBorderedLockedStyle(workbook);
            CellStyle editableStyle = Utility.createBorderedUnlockedStyle(workbook);
            CellStyle editableWrapStyle = Utility.createBorderedWrapUnlockedStyle(workbook);

            for (PlantCapacitiesTranscationDTO dto : dtoList) {
                Row row = sheet.createRow(currentRow++);
                boolean isEditable = Boolean.TRUE.equals(dto.getIsEditable());

                // Col 0 – Site (always grey/locked)
                Cell siteCell = row.createCell(0);
                siteCell.setCellValue(dto.getSiteName() != null ? dto.getSiteName() : "");
                siteCell.setCellStyle(greyStyle);

                // Col 1 – Plant (always grey/locked)
                Cell plantCell = row.createCell(1);
                plantCell.setCellValue(dto.getPlantName() != null ? dto.getPlantName() : "");
                plantCell.setCellStyle(greyStyle);

                // Col 2 – UOM (always grey/locked)
                Cell uomCell = row.createCell(2);
                uomCell.setCellValue(dto.getUom() != null ? dto.getUom() : "");
                uomCell.setCellStyle(greyStyle);

                // Col 3 – Min (editable only for editable rows)
                Cell minCell = row.createCell(3);
                minCell.setCellValue(dto.getMin() != null ? String.valueOf(dto.getMin()) : "");
                minCell.setCellStyle(isEditable ? editableStyle : greyStyle);

                // Col 4 – Max (editable only for editable rows)
                Cell maxCell = row.createCell(4);
                maxCell.setCellValue(dto.getMax() != null ? String.valueOf(dto.getMax()) : "");
                maxCell.setCellStyle(isEditable ? editableStyle : greyStyle);

                // Col 5 – Remarks (editable only for editable rows, wrapped)
                Cell remarksCell = row.createCell(5);
                remarksCell.setCellValue(dto.getRemarks() != null ? dto.getRemarks() : "");
                remarksCell.setCellStyle(isEditable ? editableWrapStyle : greyStyle);

                // Col 6 – TransactionId (hidden; present means update on import)
                Cell txnIdCell = row.createCell(6);
                txnIdCell.setCellValue(dto.getTransactionId() != null ? dto.getTransactionId() : "");
                txnIdCell.setCellStyle(greyStyle);

                // Col 7 – MasterId (hidden; used for insert when transactionId is absent)
                Cell masterIdCell = row.createCell(7);
                masterIdCell.setCellValue(dto.getMasterId() != null ? dto.getMasterId() : "");
                masterIdCell.setCellStyle(greyStyle);

                if (isAfterSave) {
                    // Col 8 – Status
                    Cell statusCell = row.createCell(8);
                    statusCell.setCellValue(dto.getSaveStatus() != null ? dto.getSaveStatus() : "");
                    statusCell.setCellStyle(Utility.createBorderedStyle(workbook));

                    // Col 9 – Error Description
                    Cell errCell = row.createCell(9);
                    errCell.setCellValue(dto.getErrDescription() != null ? dto.getErrDescription() : "");
                    errCell.setCellStyle(Utility.createBorderedStyle(workbook));
                }

                row.setHeight((short) -1);
            }

            // Auto-size visible columns; fixed wider width for Remarks and Error Description
            int totalCols = isAfterSave ? 10 : 6;
            for (int col = 0; col < totalCols; col++) {
                if (col == 5 || col == 9) {
                    sheet.setColumnWidth(col, 15000);
                } else {
                    sheet.autoSizeColumn(col);
                }
            }

            // Hide the identifier columns from end-users
            sheet.setColumnHidden(6, true);
            sheet.setColumnHidden(7, true);

            // Protect the sheet so locked/unlocked cell styles are enforced (only for regular export)
            if (!isAfterSave) {
                sheet.protectSheet("");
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

    // ─── Plant Capacities Import – Excel Reader ───────────────────────────────────

    private List<PlantCapacitiesTranscationDTO> readPlantCapacitiesExcel(InputStream inputStream, String plantId, String aopYear) {
        List<PlantCapacitiesTranscationDTO> resultList = new ArrayList<>();

        try (Workbook workbook = new XSSFWorkbook(inputStream)) {
            Sheet sheet = workbook.getSheetAt(0);
            Iterator<Row> rowIterator = sheet.iterator();

            if (rowIterator.hasNext()) rowIterator.next(); // Skip header row

            while (rowIterator.hasNext()) {
                Row row = rowIterator.next();

                // Skip completely empty rows (check visible columns 0-5)
                boolean isEmpty = true;
                for (int col = 0; col <= 5; col++) {
                    Cell cell = row.getCell(col);
                    if (cell != null) {
                        cell.setCellType(CellType.STRING);
                        if (!cell.getStringCellValue().trim().isEmpty()) {
                            isEmpty = false;
                            break;
                        }
                    }
                }
                if (isEmpty) continue;

                PlantCapacitiesTranscationDTO dto = new PlantCapacitiesTranscationDTO();
                try {

                    // col 0 - site name
                    Cell siteNameCell = row.getCell(0);
                    if (siteNameCell != null) {
                        siteNameCell.setCellType(CellType.STRING);
                        String siteName = siteNameCell.getStringCellValue().trim();
                        dto.setSiteName(siteName.isEmpty() ? null : siteName);
                    }

                    // col 1 - plant name
                    Cell plantNameCell = row.getCell(1);
                    if (plantNameCell != null) {
                        plantNameCell.setCellType(CellType.STRING);
                        String plantName = plantNameCell.getStringCellValue().trim();
                        dto.setPlantName(plantName.isEmpty() ? null : plantName);
                    }

                    // col 2 - uom
                    Cell uomCell = row.getCell(2);
                    if (uomCell != null) {
                        uomCell.setCellType(CellType.STRING);
                        String uom = uomCell.getStringCellValue().trim();
                        dto.setUom(uom.isEmpty() ? null : uom);
                    }

                    // Col 3 – Min
                    Cell minCell = row.getCell(3);
                    if (minCell != null) {
                        minCell.setCellType(CellType.STRING);
                        String minStr = minCell.getStringCellValue().trim();
                        dto.setMin(minStr.isEmpty() ? null : Double.parseDouble(minStr));
                    }

                    // Col 4 – Max
                    Cell maxCell = row.getCell(4);
                    if (maxCell != null) {
                        maxCell.setCellType(CellType.STRING);
                        String maxStr = maxCell.getStringCellValue().trim();
                        dto.setMax(maxStr.isEmpty() ? null : Double.parseDouble(maxStr));
                    }

                    // Col 5 – Remarks
                    Cell remarksCell = row.getCell(5);
                    if (remarksCell != null) {
                        remarksCell.setCellType(CellType.STRING);
                        dto.setRemarks(remarksCell.getStringCellValue().trim());
                    }

                    // Col 6 – TransactionId (hidden; present → update, absent → insert)
                    Cell txnIdCell = row.getCell(6);
                    if (txnIdCell != null) {
                        txnIdCell.setCellType(CellType.STRING);
                        String txnId = txnIdCell.getStringCellValue().trim();
                        dto.setTransactionId(txnId.isEmpty() ? null : txnId);
                    }

                    // Col 7 – MasterId (hidden; required for insert)
                    Cell masterIdCell = row.getCell(7);
                    if (masterIdCell != null) {
                        masterIdCell.setCellType(CellType.STRING);
                        String masterId = masterIdCell.getStringCellValue().trim();
                        dto.setMasterId(masterId.isEmpty() ? null : masterId);
                    }

                    dto.setPlantId(plantId);
                    dto.setAopYear(aopYear);

                } catch (Exception e) {
                    e.printStackTrace();
                }

                resultList.add(dto);
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to read Plant Capacities Excel", e);
        }
        return resultList;
    }

    // ─── Plant Capacities Import – API ───────────────────────────────────────────

    @Override
    @Transactional
    public AOPMessageVM importPlantCapacitiesExcel(String plantId, String aopYear, MultipartFile file) {
        if (file.isEmpty() || !file.getOriginalFilename().endsWith(".xlsx")) {
            throw new IllegalArgumentException("Invalid or empty Excel file.");
        }

        List<PlantCapacitiesTranscationDTO> failedRecords = new ArrayList<>();
        try {
            List<PlantCapacitiesTranscationDTO> data = readPlantCapacitiesExcel(file.getInputStream(), plantId, aopYear);
            failedRecords = savePlantCapacitiesTranscation(data);

            AOPMessageVM aopMessageVM = new AOPMessageVM();
            if (!failedRecords.isEmpty()) {
                byte[] fileByteArray = createPlantCapacitiesExcel(plantId, aopYear, true, failedRecords);
                String base64File = java.util.Base64.getEncoder().encodeToString(fileByteArray);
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
            throw new RuntimeException("Failed to import Plant Capacities data", ex);
        }
    }


    @Override
    public VerticalsDTO getDropDownData(String plantId) {

        Plants plants = plantsRepository.findById(UUID.fromString(plantId))
                .orElseThrow(() -> new RuntimeException("Plant not found for id: " + plantId));
        String verticalId = plants.getVerticalFKId().toString();

        String sql = "EXEC Crude_GetRefineryMaintenanceDropdown @VerticalId = ?";

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, verticalId);

        Map<String, SitesDTO> sitesMap = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            String siteFkId = row.get("Site_FK_Id").toString();
            String siteName = (String) row.get("SiteName");
            String plantFkId = row.get("Plant_FK_Id").toString();
            String plantName = (String) row.get("PlantName");

            SitesDTO site = sitesMap.computeIfAbsent(siteFkId, k ->
                    SitesDTO.builder()
                            .id(siteFkId)
                            .name(siteName)
                            .plants(new ArrayList<>())
                            .build());

            site.getPlants().add(PlantsDTO.builder()
                    .id(plantFkId)
                    .name(plantName)
                    .siteFkId(siteFkId)
                    .build());
        }

        return VerticalsDTO.builder()
                .id(verticalId)
                .sites(new ArrayList<>(sitesMap.values()))
                .build();
    }

    @Override
    @Transactional
    public AOPMessageVM getRefineryShutdownData(String plantId, String aopYear) {
        try {

            Plants plants = plantsRepository.findById(UUID.fromString(plantId)).orElseThrow(() -> new RuntimeException("Plant not found for id: " + plantId));
            Verticals verticals = verticalsRepository.findById(plants.getVerticalFKId()).orElseThrow(() -> new RuntimeException("Vertical not found for id: " + plants.getVerticalFKId()));

            String procedureName =  verticals.getName() + "_GetRefineryShutdownTranscation";
            String sql = "EXEC "+ procedureName + " @plantId = ?, @aopYear = ?";

            List<RefineryShutdownDTO> data = jdbcTemplate.query(sql, (rs, rowNum) ->
                RefineryShutdownDTO.builder()
                    .id(rs.getString("id"))
                    .siteFkId(rs.getString("siteFkId"))
                    .plantFkId(rs.getString("plantFkId"))
                    .siteName(rs.getString("siteName"))
                    .plantName(rs.getString("plantName"))
                    .sdTotalDurationDays(rs.getInt("sdTotalDurationDays"))
                    .dateOfCommencement(rs.getDate("dateOfCommencement"))
                    .remark(rs.getString("remark"))
                    .plantId(rs.getString("plantId"))
                    .aopYear(rs.getString("aopYear"))
                    .isEditable(rs.getBoolean("isEditable"))
                    .isVisible(rs.getBoolean("isVisible"))
                    .build(), plantId, aopYear);

                AOPMessageVM response = new AOPMessageVM();
                response.setCode(200);
                response.setData(data);
                response.setMessage("Data fetched successfully");
                return response;

        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    @Transactional
    public List<RefineryShutdownDTO> saveRefineryShutdownData(List<RefineryShutdownDTO> refineryShutdownDTOs) {

            String updatedBy = Utility.getUserName();
           
            List<RefineryShutdownDTO> failedRecords = new ArrayList<>();

            for (RefineryShutdownDTO dto : refineryShutdownDTOs) {

                // skip records with failed validations in readRefineryShutdownExcel method
                if(dto.getSaveStatus() != null && dto.getSaveStatus().equals("Failed")) {
                    failedRecords.add(dto);
                    continue;
                }
                
                if (dto.getId() == null) {
                    String insertSql = "INSERT INTO RefineryShutdownTranscation (id, SiteFkId, PlantFkId, SDTotalDurationDays, DateOfCommencement, Remark, PlantId, AopYear, ModifiedBy, ModifiedOn, IsEditable, IsVisible) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
                    jdbcTemplate.update(insertSql,
                        UUID.randomUUID().toString(),
                        dto.getSiteFkId().toString(),
                        dto.getPlantFkId().toString(),
                        dto.getSdTotalDurationDays(),
                        dto.getDateOfCommencement(),
                        dto.getRemark(),
                        dto.getPlantId(),
                        dto.getAopYear(),
                        updatedBy,
                        new Date(),
                        Boolean.TRUE,
                        Boolean.TRUE
                        );
                    continue;
                }

                RefineryShutdownDTO existing = fetchExistingRefineryShutdownRecord(dto.getId());
                if (existing == null) {  
                    throw new RuntimeException("Record not found");
                }
                validateRemarkChangeForRefineryShutdown(existing, dto);

                // skip records with failed remark validation
                if(dto.getSaveStatus() != null && dto.getSaveStatus().equals("Failed")) {
                    failedRecords.add(dto);
                    continue;
                }
               

                String updateSql = "UPDATE RefineryShutdownTranscation " +
                    "SET SiteFkId = ?, PlantFkId = ?, SDTotalDurationDays = ?, DateOfCommencement = ?, Remark = ?, ModifiedBy = ?, ModifiedOn = ? " +
                    "WHERE id = ?";
                jdbcTemplate.update(updateSql,
                    dto.getSiteFkId().toString(),
                    dto.getPlantFkId().toString(),
                    dto.getSdTotalDurationDays(),
                    dto.getDateOfCommencement(),
                    dto.getRemark(),
                    updatedBy,
                    new Date(),
                    dto.getId());
            }

            return failedRecords;

       
    }

    private RefineryShutdownDTO fetchExistingRefineryShutdownRecord(String id) {
        String sql = "SELECT id, SiteFkId, PlantFkId, SDTotalDurationDays, DateOfCommencement, Remark, PlantId, AopYear, ModifiedBy, ModifiedOn, IsEditable, IsVisible FROM RefineryShutdownTranscation WHERE id = ?";
        List<RefineryShutdownDTO> results = jdbcTemplate.query(sql, (rs, rowNum) ->
            RefineryShutdownDTO.builder()
                .id(rs.getString("id"))
                .siteFkId(rs.getString("siteFkId"))
                .plantFkId(rs.getString("plantFkId"))
                .sdTotalDurationDays(rs.getInt("sdTotalDurationDays"))
                .dateOfCommencement(rs.getDate("dateOfCommencement"))
                .remark(rs.getString("remark"))
                .build(), id);
        return results.isEmpty() ? null : results.get(0);
    }


    private void validateRemarkChangeForRefineryShutdown(RefineryShutdownDTO existing, RefineryShutdownDTO incoming) {

        boolean hasBusinessFieldsChanged = !Objects.equals(existing.getSdTotalDurationDays(), incoming.getSdTotalDurationDays())
            || !Objects.equals(existing.getDateOfCommencement(), incoming.getDateOfCommencement());

        if (hasBusinessFieldsChanged && normalise(existing.getRemark()).equals(normalise(incoming.getRemark()))) {
            incoming.setSaveStatus("Failed");
            incoming.setErrorMessage("Please update remark");
            return;
        }
        return;
    }

    private void validatePlantAndSiteName(RefineryShutdownDTO dto, VerticalsDTO vertical) {

        String plantName = dto.getPlantName();
        String siteName = dto.getSiteName();

        // Names are absent in Excel-import path; skip name-based validation in that case
        if (plantName == null || plantName.isBlank() || siteName == null || siteName.isBlank()) {
            dto.setSaveStatus("Failed");
            dto.setErrorMessage("Plant and site names are required");
            return;
        }

       // fetch siteId from database if not present in dto ( for add new record)
        if(dto.getSiteFkId() == null) {
        List<String> siteIds = jdbcTemplate.queryForList(
                "SELECT id FROM Sites WHERE DisplayName = ?", String.class, siteName);
        if (siteIds.isEmpty()) {
            dto.setSaveStatus("Failed");
            dto.setErrorMessage("Site not found: " + siteName);
            return;
        }
        String siteId = siteIds.get(0);

        dto.setSiteFkId(siteId);

    }

    // fetch plantId from database if not present in dto ( for add new record)
      if(dto.getPlantFkId() == null) {
        List<String> plantIds = jdbcTemplate.queryForList(
                "SELECT id FROM Plants WHERE DisplayName = ?", String.class, plantName);
        if (plantIds.isEmpty()) {
            dto.setSaveStatus("Failed");
            dto.setErrorMessage("Plant not found: " + plantName);
            return;
        }
        String plantId = plantIds.get(0);

        dto.setPlantFkId(plantId);
    }

        // Validate that the site belongs to the selected vertical
        SitesDTO matchedSite = vertical.getSites().stream()
                .filter(s -> s.getId() != null && s.getId().equalsIgnoreCase(dto.getSiteFkId()))
                .findFirst()
                .orElse(null);

        if (matchedSite == null) {
            dto.setSaveStatus("Failed");
            dto.setErrorMessage("Site '" + siteName + "' does not belong to the selected vertical");
            return;
        }

        // Validate that the plant belongs specifically to the matched site.
        // A plant from a different site is rejected even if it exists elsewhere in the vertical.
        boolean plantBelongsToSite = matchedSite.getPlants().stream()
                .anyMatch(p -> p.getId() != null && p.getId().equalsIgnoreCase(dto.getPlantFkId()));

        if (!plantBelongsToSite) {
            dto.setSaveStatus("Failed");
            dto.setErrorMessage("Plant '" + plantName + "' does not belong to site '" + siteName + "'");
        }
    }

    // ─── Refinery Shutdown Export ─────────────────────────────────────────────────

    @Override
    @SuppressWarnings("unchecked")
    public byte[] createRefineryShutdownExcel(String plantId, String aopYear, boolean isAfterSave, List<RefineryShutdownDTO> dtoList) {
        try {
            if (!isAfterSave) {
                AOPMessageVM result = getRefineryShutdownData(plantId, aopYear);
                dtoList = (List<RefineryShutdownDTO>) result.getData();
            }

            Workbook workbook = new XSSFWorkbook();
            Sheet sheet = workbook.createSheet("RefineryShutdown");
            int currentRow = 0;

            // Columns 0-4 are visible; 5=Id, 6=SiteFkId, 7=PlantFkId are hidden (used on import)
            // When isAfterSave, columns 8=Status and 9=Error Description are appended
            List<String> headers = new ArrayList<>(Arrays.asList(
                    "Site", "Plant", "SD Total duration in days",
                    "Date of Commencement", "Purpose of Shutdown", "Id", "SiteFkId", "PlantFkId"));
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

            CellStyle greyStyle = Utility.createBorderedLockedStyle(workbook);
            CellStyle editableStyle = Utility.createBorderedUnlockedStyle(workbook);
            CellStyle editableWrapStyle = Utility.createBorderedWrapUnlockedStyle(workbook);

            SimpleDateFormat sdf = new SimpleDateFormat("dd-MM-yyyy");

            for (RefineryShutdownDTO dto : dtoList) {
                Row row = sheet.createRow(currentRow++);
                boolean isEditable = Boolean.TRUE.equals(dto.getIsEditable());

                // Col 0 – Site (always locked)
                Cell siteCell = row.createCell(0);
                siteCell.setCellValue(dto.getSiteName() != null ? dto.getSiteName() : "");
                siteCell.setCellStyle(greyStyle);

                // Col 1 – Plant (always locked)
                Cell plantCell = row.createCell(1);
                plantCell.setCellValue(dto.getPlantName() != null ? dto.getPlantName() : "");
                plantCell.setCellStyle(greyStyle);

                // Col 2 – SD Total duration in days
                Cell sdCell = row.createCell(2);
                sdCell.setCellValue(dto.getSdTotalDurationDays() != null ? String.valueOf(dto.getSdTotalDurationDays()) : "");
                sdCell.setCellStyle(isEditable ? editableStyle : greyStyle);

                // Col 3 – Date of Commencement
                Cell dateCell = row.createCell(3);
                dateCell.setCellValue(dto.getDateOfCommencement() != null ? sdf.format(dto.getDateOfCommencement()) : "");
                dateCell.setCellStyle(isEditable ? editableStyle : greyStyle);

                // Col 4 – Purpose of Shutdown (remark, wrapped)
                Cell remarkCell = row.createCell(4);
                remarkCell.setCellValue(dto.getRemark() != null ? dto.getRemark() : "");
                remarkCell.setCellStyle(isEditable ? editableWrapStyle : greyStyle);

                // Col 5 – Id (hidden; present means update on import)
                Cell idCell = row.createCell(5);
                idCell.setCellValue(dto.getId() != null ? dto.getId() : "");
                idCell.setCellStyle(greyStyle);

                // Col 6 – SiteFkId (hidden)
                Cell siteFkIdCell = row.createCell(6);
                siteFkIdCell.setCellValue(dto.getSiteFkId() != null ? dto.getSiteFkId() : "");
                siteFkIdCell.setCellStyle(greyStyle);

                // Col 7 – PlantFkId (hidden)
                Cell plantFkIdCell = row.createCell(7);
                plantFkIdCell.setCellValue(dto.getPlantFkId() != null ? dto.getPlantFkId() : "");
                plantFkIdCell.setCellStyle(greyStyle);

                if (isAfterSave) {
                    // Col 8 – Status
                    Cell statusCell = row.createCell(8);
                    statusCell.setCellValue(dto.getSaveStatus() != null ? dto.getSaveStatus() : "");
                    statusCell.setCellStyle(Utility.createBorderedStyle(workbook));

                    // Col 9 – Error Description
                    Cell errCell = row.createCell(9);
                    errCell.setCellValue(dto.getErrorMessage() != null ? dto.getErrorMessage() : "");
                    errCell.setCellStyle(Utility.createBorderedStyle(workbook));
                }

                row.setHeight((short) -1);
            }

            // Auto-size visible columns; fixed wider width for Purpose of Shutdown and Error Description
            int totalCols = isAfterSave ? 10 : 5;
            for (int col = 0; col < totalCols; col++) {
                if (col == 4 || col == 9) {
                    sheet.setColumnWidth(col, 15000);
                } else {
                    sheet.autoSizeColumn(col);
                }
            }

            // Hide the identifier columns from end-users
            sheet.setColumnHidden(5, true);
            sheet.setColumnHidden(6, true);
            sheet.setColumnHidden(7, true);

            // Protect the sheet so locked/unlocked cell styles are enforced (only for regular export)
            if (!isAfterSave) {
             //   sheet.protectSheet("");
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

    // ─── Refinery Shutdown Import – Excel Reader ──────────────────────────────────

    private List<RefineryShutdownDTO> readRefineryShutdownExcel(InputStream inputStream, String plantId, String aopYear) {
        List<RefineryShutdownDTO> resultList = new ArrayList<>();
        SimpleDateFormat sdf = new SimpleDateFormat("dd-MM-yyyy");

        VerticalsDTO verticalDto = getDropDownData(plantId);

        try (Workbook workbook = new XSSFWorkbook(inputStream)) {
            Sheet sheet = workbook.getSheetAt(0);
            Iterator<Row> rowIterator = sheet.iterator();

            if (rowIterator.hasNext()) rowIterator.next(); // Skip header row

            while (rowIterator.hasNext()) {
                Row row = rowIterator.next();

                // Skip completely empty rows (check visible columns 0-4).
                // Col 3 (Date of Commencement) is intentionally checked without converting its
                // type so that Excel-native NUMERIC date cells are not corrupted before the
                // field-level handler below can read them properly.
                boolean isEmpty = true;
                for (int col = 0; col <= 4; col++) {
                    Cell cell = row.getCell(col);
                    if (cell != null) {
                        if (col == 3) {
                            CellType ct = cell.getCellType();
                            if (ct == CellType.NUMERIC
                                    || (ct == CellType.STRING && !cell.getStringCellValue().trim().isEmpty())) {
                                isEmpty = false;
                                break;
                            }
                        } else {
                            cell.setCellType(CellType.STRING);
                            if (!cell.getStringCellValue().trim().isEmpty()) {
                                isEmpty = false;
                                break;
                            }
                        }
                    }
                }
                if (isEmpty) continue;

                RefineryShutdownDTO dto = new RefineryShutdownDTO();
                try {
// Col 0 – Site
                    Cell siteCell = row.getCell(0);
                    if (siteCell != null) {
                        siteCell.setCellType(CellType.STRING);
                        String siteStr = siteCell.getStringCellValue().trim();
                        dto.setSiteName(siteStr.isEmpty() ? null : siteStr);
                    }
                    
                    // Col 1 – Plant
                    Cell plantCell = row.getCell(1);
                    if (plantCell != null) {
                        plantCell.setCellType(CellType.STRING);
                        String plantStr = plantCell.getStringCellValue().trim();
                        dto.setPlantName(plantStr.isEmpty() ? null : plantStr);
                    }

                    // Col 2 – SD Total duration in days
                    Cell sdCell = row.getCell(2);
                    if (sdCell != null) {
                        sdCell.setCellType(CellType.STRING);
                        String sdStr = sdCell.getStringCellValue().trim();
                        if (!sdStr.isEmpty()) {
                            try {
                                double sdDouble = Double.parseDouble(sdStr);
                                if (sdDouble != Math.floor(sdDouble)) {
                                    dto.setSaveStatus("Failed");
                                    dto.setErrorMessage("SD Total Duration Days must be a whole number");
                                } else {
                                    dto.setSdTotalDurationDays((int) sdDouble);
                                }
                            } catch (NumberFormatException e) {
                                dto.setSaveStatus("Failed");
                                dto.setErrorMessage("SD Total Duration Days must be a valid integer");
                            }
                        }
                    }

                    // Col 3 – Date of Commencement
                    
                    Cell dateCell = row.getCell(3);
                    if (dateCell != null) {
                        Date parsedDate = null;
                        String dateError = null;

                        if (dateCell.getCellType() == CellType.NUMERIC
                                && DateUtil.isCellDateFormatted(dateCell)) {
                            // Native Excel date cell – read directly, no string conversion needed.
                            parsedDate = dateCell.getDateCellValue();
                        } else {
                            // Text cell (Google Sheets export or manually typed value).
                            // Try the canonical format first, then common alternatives that Excel
                            // may produce when the user re-saves the sheet.
                            dateCell.setCellType(CellType.STRING);
                            String dateStr = dateCell.getStringCellValue().trim();
                            if (dateStr.isEmpty()) {
                                dateError = "Date of Commencement is required";
                            } else {
                                for (String pattern : Arrays.asList(
                                        "dd-MM-yyyy",
                                        "dd/MM/yyyy",
                                        "M/d/yyyy",
                                        "MM/dd/yyyy",
                                        "d-M-yyyy",
                                        "yyyy-MM-dd")) {
                                    SimpleDateFormat fmt = new SimpleDateFormat(pattern);
                                    fmt.setLenient(false);
                                    try {
                                        parsedDate = fmt.parse(dateStr);
                                        break;
                                    } catch (ParseException ignored) {
                                        // try next format
                                    }
                                }
                                if (parsedDate == null) {
                                    dateError = "Date of Commencement must be a valid date";
                                }
                            }
                        }

                        if (parsedDate != null) {
                            dto.setDateOfCommencement(parsedDate);
                        } else {
                            dto.setSaveStatus("Failed");
                            dto.setErrorMessage(dateError != null ? dateError : "Date of Commencement is required");
                        }
                    }

                    // Cross-field validation: SD Total Duration Days must not exceed the
                    // remaining days in the month of the Date of Commencement.
                    // Remaining Days = Total Days in Month − Day of Month
                    if (dto.getDateOfCommencement() != null
                            && dto.getSdTotalDurationDays() != null
                            && !"Failed".equals(dto.getSaveStatus())) {
                        Calendar cal = Calendar.getInstance();
                        cal.setTime(dto.getDateOfCommencement());
                        int dayOfMonth   = cal.get(Calendar.DAY_OF_MONTH);
                        int daysInMonth  = cal.getActualMaximum(Calendar.DAY_OF_MONTH);
                        int remainingDays = daysInMonth - dayOfMonth;
                        if (dto.getSdTotalDurationDays() > remainingDays) {
                            dto.setSaveStatus("Failed");
                            dto.setErrorMessage(
                                "SD Total Duration Days (" + dto.getSdTotalDurationDays()
                                + ") exceeds the remaining days in the commencement month ("
                                + remainingDays + " days remaining)");
                        }
                    }

                    // Col 4 – Purpose of Shutdown (remark)
                    Cell remarkCell = row.getCell(4);
                    if (remarkCell != null) {
                        remarkCell.setCellType(CellType.STRING);
                        dto.setRemark(remarkCell.getStringCellValue().trim());
                    }

                    // Col 5 – Id (hidden; present → update, absent → insert)
                    Cell idCell = row.getCell(5);
                    if (idCell != null) {
                        idCell.setCellType(CellType.STRING);
                        String id = idCell.getStringCellValue().trim();
                        dto.setId(id.isEmpty() ? null : id);
                    }

                    // Col 6 – SiteFkId (hidden)
                    Cell siteFkIdCell = row.getCell(6);
                    if (siteFkIdCell != null) {
                        siteFkIdCell.setCellType(CellType.STRING);
                        String siteFkId = siteFkIdCell.getStringCellValue().trim();
                        dto.setSiteFkId(siteFkId.isEmpty() ? null : siteFkId);
                    }

                    // Col 7 – PlantFkId (hidden)
                    Cell plantFkIdCell = row.getCell(7);
                    if (plantFkIdCell != null) {
                        plantFkIdCell.setCellType(CellType.STRING);
                        String plantFkId = plantFkIdCell.getStringCellValue().trim();
                        dto.setPlantFkId(plantFkId.isEmpty() ? null : plantFkId);
                    }

                    dto.setPlantId(plantId);
                    dto.setAopYear(aopYear);

                } catch (Exception e) {
                    e.printStackTrace();
                }

              
                    validatePlantAndSiteName(dto, verticalDto);
                

                resultList.add(dto);
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to read Refinery Shutdown Excel", e);
        }
        return resultList;
    }

    // ─── Refinery Shutdown Import – API ──────────────────────────────────────────

    @Override
    @Transactional
    public AOPMessageVM importRefineryShutdownExcel(String plantId, String aopYear, MultipartFile file) {
        if (file.isEmpty() || !file.getOriginalFilename().endsWith(".xlsx")) {
            throw new IllegalArgumentException("Invalid or empty Excel file.");
        }

        List<RefineryShutdownDTO> failedRecords = new ArrayList<>();
        try {
            List<RefineryShutdownDTO> data = readRefineryShutdownExcel(file.getInputStream(), plantId, aopYear);
            failedRecords = saveRefineryShutdownData(data);

            AOPMessageVM aopMessageVM = new AOPMessageVM();
            if (!failedRecords.isEmpty()) {
                byte[] fileByteArray = createRefineryShutdownExcel(plantId, aopYear, true, failedRecords);
                String base64File = java.util.Base64.getEncoder().encodeToString(fileByteArray);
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
            throw new RuntimeException("Failed to import Refinery Shutdown data", ex);
        }
    }

    @Override
    public AOPMessageVM deleteRefineryShutdownData(String id) {
        try {
            String sql = "DELETE FROM RefineryShutdownTranscation WHERE id = ?";
            jdbcTemplate.update(sql, id);
            AOPMessageVM response = new AOPMessageVM();
            response.setCode(200);
            response.setMessage("Data deleted successfully");
            return response;
        } catch (Exception e) {
            throw new RuntimeException("Failed to delete refinery shutdown data", e);
        }
    }

    @Override
    @Transactional
    public AOPMessageVM getRefinerySlowdownData(String plantId, String aopYear) {
        try {

            Plants plants = plantsRepository.findById(UUID.fromString(plantId)).orElseThrow(() -> new RuntimeException("Plant not found for id: " + plantId));
            Verticals verticals = verticalsRepository.findById(plants.getVerticalFKId()).orElseThrow(() -> new RuntimeException("Vertical not found for id: " + plants.getVerticalFKId()));

            String procedureName =  verticals.getName() + "_GetRefinerySlowdownTranscation";
            String sql = "EXEC "+ procedureName + " @plantId = ?, @aopYear = ?";

            List<RefinerySlowdownTranscationDTO> data = jdbcTemplate.query(sql, (rs, rowNum) ->
                RefinerySlowdownTranscationDTO.builder()
                    .id(rs.getString("id"))
                    .siteFkId(rs.getString("siteFkId"))
                    .siteName(rs.getString("siteName"))
                    .plantFkId(rs.getString("plantFkId"))
                    .plantName(rs.getString("plantName"))
                    .tentativeDurationDays(rs.getInt("tentativeDurationDays"))
                    .throughputDuringTheSlowdown(
                        rs.getObject("throughputDuringTheSlowdown", Double.class)
                    )                    .throughputUom(rs.getString("throughputUom"))
                    .tentativeMonth(rs.getInt("tentativeMonth"))
                    .remark(rs.getString("remark"))
                    .plantId(rs.getString("plantId"))
                    .aopYear(rs.getString("aopYear"))
                    .isEditable(rs.getBoolean("isEditable"))
                    .isVisible(rs.getBoolean("isVisible"))
                    .build(), plantId, aopYear);

                AOPMessageVM response = new AOPMessageVM();
                response.setCode(200);
                response.setData(data);
                response.setMessage("Data fetched successfully");
                return response;

        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    @Transactional
    public List<RefinerySlowdownTranscationDTO> saveRefinerySlowdownData(List<RefinerySlowdownTranscationDTO> refinerySlowdownDTOs) {

            String updatedBy = Utility.getUserName();
           
            List<RefinerySlowdownTranscationDTO> failedRecords = new ArrayList<>();

            for (RefinerySlowdownTranscationDTO dto : refinerySlowdownDTOs) {

                if(dto.getSaveStatus() != null && dto.getSaveStatus().equals("Failed")) {
                    failedRecords.add(dto);
                    continue;
                }
                
                if (dto.getId() == null) {
                    String insertSql = "INSERT INTO RefinerySlowdownTransacation (id, SiteFkId, PlantFkId, TentativeDurationDays, ThroughputDuringTheSlowdown, ThroughputUom, TentativeMonth, Remark, PlantId, AopYear, ModifiedBy, ModifiedOn, IsEditable, IsVisible) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
                    jdbcTemplate.update(insertSql,
                        UUID.randomUUID().toString(),
                        dto.getSiteFkId().toString(),
                        dto.getPlantFkId().toString(),
                        dto.getTentativeDurationDays(),
                        dto.getThroughputDuringTheSlowdown(),
                        dto.getThroughputUom(),
                        dto.getTentativeMonth(),
                        dto.getRemark(),
                        dto.getPlantId(),
                        dto.getAopYear(),
                        updatedBy,
                        new Date(),
                        Boolean.TRUE,
                        Boolean.TRUE
                        );
                    continue;
                }

                RefinerySlowdownTranscationDTO existing = fetchExistingRefinerySlowdownData(dto.getId());
                if (existing == null) {  
                    throw new RuntimeException("Record not found");
                }
                validateRemarkChangeForRefinerySlowdown(existing, dto);

                // skip records with failed remark validation
                if(dto.getSaveStatus() != null && dto.getSaveStatus().equals("Failed")) {
                    failedRecords.add(dto);
                    continue;
                }
               

                String updateSql = "UPDATE RefinerySlowdownTransacation " +
                    "SET SiteFkId = ?, PlantFkId = ?, TentativeDurationDays = ?, ThroughputDuringTheSlowdown = ?, ThroughputUom = ?, TentativeMonth = ?, Remark = ?, ModifiedBy = ?, ModifiedOn = ? " +
                    "WHERE id = ?";
                jdbcTemplate.update(updateSql,
                    dto.getSiteFkId().toString(),
                    dto.getPlantFkId().toString(),
                    dto.getTentativeDurationDays(),
                    dto.getThroughputDuringTheSlowdown(),
                    dto.getThroughputUom(),
                    dto.getTentativeMonth(),
                    dto.getRemark(),
                    updatedBy,
                    new Date(),
                    dto.getId());
            }

            return failedRecords;

       
    }

    private RefinerySlowdownTranscationDTO fetchExistingRefinerySlowdownData(String id) {
        String sql = "SELECT id, SiteFkId, PlantFkId, TentativeDurationDays, ThroughputDuringTheSlowdown, ThroughputUom, TentativeMonth, Remark, PlantId, AopYear, ModifiedBy, ModifiedOn, IsEditable, IsVisible FROM RefinerySlowdownTransacation WHERE id = ?";
        List<RefinerySlowdownTranscationDTO> results = jdbcTemplate.query(sql, (rs, rowNum) ->
            RefinerySlowdownTranscationDTO.builder()
                .id(rs.getString("id"))
                .siteFkId(rs.getString("siteFkId"))
                .plantFkId(rs.getString("plantFkId"))
                .tentativeDurationDays(rs.getInt("tentativeDurationDays"))
                .throughputDuringTheSlowdown(rs.getDouble("throughputDuringTheSlowdown"))
                .throughputUom(rs.getString("throughputUom"))
                .tentativeMonth(rs.getInt("tentativeMonth"))
                .remark(rs.getString("remark"))
                .plantId(rs.getString("plantId"))
                .aopYear(rs.getString("aopYear"))
                .modifiedBy(rs.getString("modifiedBy"))
                .modifiedOn(rs.getDate("modifiedOn"))
                .isEditable(rs.getBoolean("isEditable"))
                .isVisible(rs.getBoolean("isVisible"))
                .build(), id);
        return results.isEmpty() ? null : results.get(0);
    }

    private void validateRemarkChangeForRefinerySlowdown(RefinerySlowdownTranscationDTO existing, RefinerySlowdownTranscationDTO incoming) {

        boolean hasBusinessFieldsChanged = !Objects.equals(existing.getTentativeDurationDays(), incoming.getTentativeDurationDays())
            || !Objects.equals(existing.getThroughputDuringTheSlowdown(), incoming.getThroughputDuringTheSlowdown())
            || !Objects.equals(existing.getTentativeMonth(), incoming.getTentativeMonth());

        if (hasBusinessFieldsChanged && normalise(existing.getRemark()).equals(normalise(incoming.getRemark()))) {
            incoming.setSaveStatus("Failed");
            incoming.setErrorMessage("Please update remark");
            return;
        }
        return;
    }

    // ─── Refinery Slowdown Export ─────────────────────────────────────────────────

    @Override
    @SuppressWarnings("unchecked")
    public byte[] createRefinerySlowdownExcel(String plantId, String aopYear, boolean isAfterSave, List<RefinerySlowdownTranscationDTO> dtoList) {
        try {
            if (!isAfterSave) {
                AOPMessageVM result = getRefinerySlowdownData(plantId, aopYear);
                dtoList = (List<RefinerySlowdownTranscationDTO>) result.getData();
            }

            Workbook workbook = new XSSFWorkbook();
            Sheet sheet = workbook.createSheet("RefinerySlowdown");
            int currentRow = 0;

            // Columns 0-6 are visible; 7=Id, 8=SiteFkId, 9=PlantFkId are hidden (used on import)
            // When isAfterSave, columns 10=Status and 11=Error Description are appended
            List<String> headers = new ArrayList<>(Arrays.asList(
                    "Site", "Plant", "Tentative Duration in days",
                    "Throughput during the Slowdown", "Throughput UOM",
                    "Tentative Month", "Purpose of Slowdown",
                    "Id", "SiteFkId", "PlantFkId"));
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

            CellStyle greyStyle = Utility.createBorderedLockedStyle(workbook);
            CellStyle editableStyle = Utility.createBorderedUnlockedStyle(workbook);
            CellStyle editableWrapStyle = Utility.createBorderedWrapUnlockedStyle(workbook);

            for (RefinerySlowdownTranscationDTO dto : dtoList) {
                Row row = sheet.createRow(currentRow++);
                boolean isEditable = Boolean.TRUE.equals(dto.getIsEditable());

                // Col 0 – Site (always locked)
                Cell siteCell = row.createCell(0);
                siteCell.setCellValue(dto.getSiteName() != null ? dto.getSiteName() : "");
                siteCell.setCellStyle(greyStyle);

                // Col 1 – Plant (always locked)
                Cell plantCell = row.createCell(1);
                plantCell.setCellValue(dto.getPlantName() != null ? dto.getPlantName() : "");
                plantCell.setCellStyle(greyStyle);

                // Col 2 – Tentative Duration in days
                Cell durationCell = row.createCell(2);
                durationCell.setCellValue(dto.getTentativeDurationDays() != null ? String.valueOf(dto.getTentativeDurationDays()) : "");
                durationCell.setCellStyle(isEditable ? editableStyle : greyStyle);

                // Col 3 – Throughput during the Slowdown
                Cell throughputCell = row.createCell(3);
                throughputCell.setCellValue(dto.getThroughputDuringTheSlowdown() != null ? String.valueOf(dto.getThroughputDuringTheSlowdown()) : "");
                throughputCell.setCellStyle(isEditable ? editableStyle : greyStyle);

                // Col 4 – Throughput UOM
                Cell uomCell = row.createCell(4);
                uomCell.setCellValue(dto.getThroughputUom() != null ? dto.getThroughputUom() : "");
                uomCell.setCellStyle(isEditable ? editableStyle : greyStyle);

                // Col 5 – Tentative Month
                Cell monthCell = row.createCell(5);
                String monthName = "";
                if (dto.getTentativeMonth() != null) {
                    monthName = new java.text.DateFormatSymbols().getMonths()[dto.getTentativeMonth() - 1];
                }
                monthCell.setCellValue(monthName);
                monthCell.setCellStyle(isEditable ? editableStyle : greyStyle);

                // Col 6 – Purpose of Slowdown (remark, wrapped)
                Cell remarkCell = row.createCell(6);
                remarkCell.setCellValue(dto.getRemark() != null ? dto.getRemark() : "");
                remarkCell.setCellStyle(isEditable ? editableWrapStyle : greyStyle);

                // Col 7 – Id (hidden; present means update on import)
                Cell idCell = row.createCell(7);
                idCell.setCellValue(dto.getId() != null ? dto.getId() : "");
                idCell.setCellStyle(greyStyle);

                // Col 8 – SiteFkId (hidden)
                Cell siteFkIdCell = row.createCell(8);
                siteFkIdCell.setCellValue(dto.getSiteFkId() != null ? dto.getSiteFkId() : "");
                siteFkIdCell.setCellStyle(greyStyle);

                // Col 9 – PlantFkId (hidden)
                Cell plantFkIdCell = row.createCell(9);
                plantFkIdCell.setCellValue(dto.getPlantFkId() != null ? dto.getPlantFkId() : "");
                plantFkIdCell.setCellStyle(greyStyle);

                if (isAfterSave) {
                    // Col 10 – Status
                    Cell statusCell = row.createCell(10);
                    statusCell.setCellValue(dto.getSaveStatus() != null ? dto.getSaveStatus() : "");
                    statusCell.setCellStyle(Utility.createBorderedStyle(workbook));

                    // Col 11 – Error Description
                    Cell errCell = row.createCell(11);
                    errCell.setCellValue(dto.getErrorMessage() != null ? dto.getErrorMessage() : "");
                    errCell.setCellStyle(Utility.createBorderedStyle(workbook));
                }

                row.setHeight((short) -1);
            }

            // Auto-size visible columns; fixed wider width for Purpose of Slowdown and Error Description
            int totalCols = isAfterSave ? 12 : 7;
            for (int col = 0; col < totalCols; col++) {
                if (col == 6 || col == 11) {
                    sheet.setColumnWidth(col, 15000);
                } else {
                    sheet.autoSizeColumn(col);
                }
            }

            // Hide the identifier columns from end-users
            sheet.setColumnHidden(7, true);
            sheet.setColumnHidden(8, true);
            sheet.setColumnHidden(9, true);

            // Protect the sheet so locked/unlocked cell styles are enforced (only for regular export)
            if (!isAfterSave) {
              //  sheet.protectSheet("");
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

    // ─── Refinery Slowdown Import – Excel Reader ──────────────────────────────────

    private List<RefinerySlowdownTranscationDTO> readRefinerySlowdownExcel(InputStream inputStream, String plantId, String aopYear) {
        List<RefinerySlowdownTranscationDTO> resultList = new ArrayList<>();

        VerticalsDTO verticalDto = getDropDownData(plantId);

        AOPMessageVM uomResponse = getRefineryBudgetUomDropdown(plantId);
        @SuppressWarnings("unchecked")
        List<UomDropdownDTO> validUomList = (List<UomDropdownDTO>) uomResponse.getData();
        // Set<String> validUomNames = validUomList.stream()
        //         .map(UomDropdownDTO::getName)
        //         .collect(Collectors.toSet());

        Set<String> validUomNames = new HashSet<>();

        for (UomDropdownDTO uom : validUomList) {
            if (uom.getName() != null) {
                validUomNames.add(uom.getName());
            }
            if (uom.getDisplayName() != null) {
                validUomNames.add(uom.getDisplayName());
            }
        }

        try (Workbook workbook = new XSSFWorkbook(inputStream)) {
            Sheet sheet = workbook.getSheetAt(0);
            Iterator<Row> rowIterator = sheet.iterator();

            if (rowIterator.hasNext()) rowIterator.next(); // Skip header row

            while (rowIterator.hasNext()) {
                Row row = rowIterator.next();

                // Skip completely empty rows (check visible columns 0-6)
                boolean isEmpty = true;
                for (int col = 0; col <= 6; col++) {
                    Cell cell = row.getCell(col);
                    if (cell != null) {
                        cell.setCellType(CellType.STRING);
                        if (!cell.getStringCellValue().trim().isEmpty()) {
                            isEmpty = false;
                            break;
                        }
                    }
                }
                if (isEmpty) continue;

                RefinerySlowdownTranscationDTO dto = new RefinerySlowdownTranscationDTO();
                try {
                    // Col 0 – Site
                    Cell siteCell = row.getCell(0);
                    if (siteCell != null) {
                        siteCell.setCellType(CellType.STRING);
                        String siteStr = siteCell.getStringCellValue().trim();
                        dto.setSiteName(siteStr.isEmpty() ? null : siteStr);
                    }

                    // Col 1 – Plant
                    Cell plantCell = row.getCell(1);
                    if (plantCell != null) {
                        plantCell.setCellType(CellType.STRING);
                        String plantStr = plantCell.getStringCellValue().trim();
                        dto.setPlantName(plantStr.isEmpty() ? null : plantStr);
                    }

                    // Col 2 – Tentative Duration in days
                    Cell durationCell = row.getCell(2);
                    if (durationCell != null) {
                        durationCell.setCellType(CellType.STRING);
                        String durationStr = durationCell.getStringCellValue().trim();
                        if (!durationStr.isEmpty()) {
                            try {
                                double durationDouble = Double.parseDouble(durationStr);
                                if (durationDouble != Math.floor(durationDouble)) {
                                    dto.setSaveStatus("Failed");
                                    dto.setErrorMessage("Tentative Duration in days must be a whole number");
                                } else {
                                    dto.setTentativeDurationDays((int) durationDouble);
                                }
                            } catch (NumberFormatException e) {
                                dto.setSaveStatus("Failed");
                                dto.setErrorMessage("Tentative Duration in days must be a valid integer");
                            }
                        }
                        else {
                            dto.setSaveStatus("Failed");
                            dto.setErrorMessage("Tentative Duration in days is required");
                        }
                    }

                    // Col 3 – Throughput during the Slowdown (optional)
                    Cell throughputCell = row.getCell(3);
                    if (throughputCell != null) {
                        throughputCell.setCellType(CellType.STRING);
                        String throughputStr = throughputCell.getStringCellValue().trim();
                        if (throughputStr.isEmpty()) {
                            dto.setThroughputDuringTheSlowdown(null);
                        } else {
                            try {
                                dto.setThroughputDuringTheSlowdown(Double.parseDouble(throughputStr));
                            } catch (NumberFormatException e) {
                                dto.setSaveStatus("Failed");
                                dto.setErrorMessage("Throughput during the Slowdown must be a valid number");
                            }
                        }
                    } else {
                        dto.setThroughputDuringTheSlowdown(null);
                    }

                    // Col 4 – Throughput UOM (optional)
                    Cell uomCell = row.getCell(4);
                    if (uomCell != null) {
                        uomCell.setCellType(CellType.STRING);
                        String uomStr = uomCell.getStringCellValue().trim();
                        if (uomStr.isEmpty()) {
                            dto.setThroughputUom(null);
                        } else if (!validUomNames.contains(uomStr)) {
                            dto.setSaveStatus("Failed");
                            dto.setErrorMessage("Throughput UOM '" + uomStr + "' is not a valid UOM value");
                        } else {
                            dto.setThroughputUom(uomStr);
                        }
                    } else {
                        dto.setThroughputUom(null);
                    }

                    // Col 5 – Tentative Month
                    Cell monthCell = row.getCell(5);
                    if (monthCell == null || monthCell.getCellType() == CellType.BLANK) {
                        dto.setSaveStatus("Failed");
                        dto.setErrorMessage("Tentative Month is required");
                    } else {
                        monthCell.setCellType(CellType.STRING);
                        String monthStr = monthCell.getStringCellValue().trim();
                        if (monthStr.isEmpty()) {
                            dto.setSaveStatus("Failed");
                            dto.setErrorMessage("Tentative Month is required");
                        } else {
                            java.util.Map<String, Integer> monthMap = new java.util.LinkedHashMap<>();
                            monthMap.put("january",   1);
                            monthMap.put("february",  2);
                            monthMap.put("march",     3);
                            monthMap.put("april",     4);
                            monthMap.put("may",       5);
                            monthMap.put("june",      6);
                            monthMap.put("july",      7);
                            monthMap.put("august",    8);
                            monthMap.put("september", 9);
                            monthMap.put("october",  10);
                            monthMap.put("november", 11);
                            monthMap.put("december", 12);
                            Integer monthInt = monthMap.get(monthStr.toLowerCase());
                            if (monthInt == null) {
                                dto.setSaveStatus("Failed");
                                dto.setErrorMessage("Tentative Month must be a valid month name (e.g. January)");
                            } else {
                                dto.setTentativeMonth(monthInt);
                            }
                        }
                    }

                    // Col 6 – Purpose of Slowdown (remark)
                    Cell remarkCell = row.getCell(6);
                    if (remarkCell != null) {
                        remarkCell.setCellType(CellType.STRING);
                        dto.setRemark(remarkCell.getStringCellValue().trim());
                    }

                    // Col 7 – Id (hidden; present → update, absent → insert)
                    Cell idCell = row.getCell(7);
                    if (idCell != null) {
                        idCell.setCellType(CellType.STRING);
                        String id = idCell.getStringCellValue().trim();
                        dto.setId(id.isEmpty() ? null : id);
                    }

                    // Col 8 – SiteFkId (hidden)
                    Cell siteFkIdCell = row.getCell(8);
                    if (siteFkIdCell != null) {
                        siteFkIdCell.setCellType(CellType.STRING);
                        String siteFkId = siteFkIdCell.getStringCellValue().trim();
                        dto.setSiteFkId(siteFkId.isEmpty() ? null : siteFkId);
                    }

                    // Col 9 – PlantFkId (hidden)
                    Cell plantFkIdCell = row.getCell(9);
                    if (plantFkIdCell != null) {
                        plantFkIdCell.setCellType(CellType.STRING);
                        String plantFkId = plantFkIdCell.getStringCellValue().trim();
                        dto.setPlantFkId(plantFkId.isEmpty() ? null : plantFkId);
                    }

                    dto.setAopYear(aopYear);
                    dto.setPlantId(plantId);

                } catch (Exception e) {
                    e.printStackTrace();
                }

                validatePlantAndSiteNameForSlowdown(dto, verticalDto);

                resultList.add(dto);
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to read Refinery Slowdown Excel", e);
        }
        return resultList;
    }

    private void validatePlantAndSiteNameForSlowdown(RefinerySlowdownTranscationDTO dto, VerticalsDTO vertical) {

        String plantName = dto.getPlantName();
        String siteName = dto.getSiteName();

        if (plantName == null || plantName.isBlank() || siteName == null || siteName.isBlank()) {
            dto.setSaveStatus("Failed");
            dto.setErrorMessage("Plant and site names are required");
            return;
        }

        if (dto.getSiteFkId() == null) {
            List<String> siteIds = jdbcTemplate.queryForList(
                    "SELECT id FROM Sites WHERE DisplayName = ?", String.class, siteName);
            if (siteIds.isEmpty()) {
                dto.setSaveStatus("Failed");
                dto.setErrorMessage("Site not found: " + siteName);
                return;
            }
            dto.setSiteFkId(siteIds.get(0));
        }

        if (dto.getPlantFkId() == null) {
            List<String> plantIds = jdbcTemplate.queryForList(
                    "SELECT id FROM Plants WHERE DisplayName = ?", String.class, plantName);
            if (plantIds.isEmpty()) {
                dto.setSaveStatus("Failed");
                dto.setErrorMessage("Plant not found: " + plantName);
                return;
            }
            dto.setPlantFkId(plantIds.get(0));
        }

        SitesDTO matchedSite = vertical.getSites().stream()
                .filter(s -> s.getId() != null && s.getId().equalsIgnoreCase(dto.getSiteFkId()))
                .findFirst()
                .orElse(null);

        if (matchedSite == null) {
            dto.setSaveStatus("Failed");
            dto.setErrorMessage("Site '" + siteName + "' does not belong to the selected vertical");
            return;
        }

        boolean plantBelongsToSite = matchedSite.getPlants().stream()
                .anyMatch(p -> p.getId() != null && p.getId().equalsIgnoreCase(dto.getPlantFkId()));

        if (!plantBelongsToSite) {
            dto.setSaveStatus("Failed");
            dto.setErrorMessage("Plant '" + plantName + "' does not belong to site '" + siteName + "'");
        }
    }

    // ─── Refinery Slowdown Import – API ──────────────────────────────────────────

    @Override
    @Transactional
    public AOPMessageVM importRefinerySlowdownExcel(String plantId, String aopYear, MultipartFile file) {
        if (file.isEmpty() || !file.getOriginalFilename().endsWith(".xlsx")) {
            throw new IllegalArgumentException("Invalid or empty Excel file.");
        }

        List<RefinerySlowdownTranscationDTO> failedRecords = new ArrayList<>();
        try {
            List<RefinerySlowdownTranscationDTO> data = readRefinerySlowdownExcel(file.getInputStream(), plantId, aopYear);
            failedRecords = saveRefinerySlowdownData(data);

            AOPMessageVM aopMessageVM = new AOPMessageVM();
            if (!failedRecords.isEmpty()) {
                byte[] fileByteArray = createRefinerySlowdownExcel(plantId, aopYear, true, failedRecords);
                String base64File = java.util.Base64.getEncoder().encodeToString(fileByteArray);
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
            throw new RuntimeException("Failed to import Refinery Slowdown data", ex);
        }
    }

    
    @Override
    public AOPMessageVM deleteRefinerySlowdownData(String id) {
        try {  
            String sql = "DELETE FROM RefinerySlowdownTransacation WHERE id = ?";
            jdbcTemplate.update(sql, id);
            AOPMessageVM response = new AOPMessageVM();
            response.setCode(200);
            response.setMessage("Data deleted successfully");
            return response;
        } catch (Exception e) {
            throw new RuntimeException("Failed to delete refinery slowdown data", e);
        }
    }

    @Override
    public AOPMessageVM getRefineryBudgetUomDropdown(String plantId) {
        try {
   Plants plant = plantsRepository.findById(UUID.fromString(plantId)).orElseThrow(() -> new RuntimeException("Plant not found"));

   Verticals vertical = verticalsRepository.findById(plant.getVerticalFKId()).orElseThrow(() -> new RuntimeException("Vertical not found"));

   String procedureName = vertical.getName();

            String sql = "EXEC " + procedureName + "_GetUomDropdown";

            List<UomDropdownDTO> data = jdbcTemplate.query(sql, (rs, rowNum) ->
                UomDropdownDTO.builder().id(rs.getString("id")).name(rs.getString("name")).displayName(rs.getString("displayName")).build());

            AOPMessageVM response = new AOPMessageVM();
            response.setCode(200);
            response.setData(data);
            response.setMessage("Data fetched successfully");
            return response;
        } catch (Exception e) {
            throw new RuntimeException("Failed to fetch UOM dropdown data", e);
        }
    }

    @Override
    public AOPMessageVM getProfitCenterData(String siteId, String aopYear, String siteName) {
        try {
            String sql = "EXEC Sp_ProfitCenter @siteId = ?, @aopyear = ?, @siteName = ?";
            List<ProfitCenterDTO> data = jdbcTemplate.query(sql, (rs, rowNum) ->
                ProfitCenterDTO.builder()
                    .id(rs.getString("Id"))
                    .siteId(rs.getString("SiteId"))
                    .unit(rs.getString("Unit"))
                    .uom(rs.getString("UOM"))
                    .jan(rs.getString("Jan"))
                    .feb(rs.getString("Feb"))
                    .mar(rs.getString("Mar"))
                    .apr(rs.getString("Apr"))
                    .may(rs.getString("May"))
                    .jun(rs.getString("Jun"))
                    .jul(rs.getString("Jul"))
                    .aug(rs.getString("Aug"))
                    .sep(rs.getString("Sep"))
                    .oct(rs.getString("Oct"))
                    .nov(rs.getString("Nov"))
                    .dec(rs.getString("Dec"))
                    .remarks(rs.getString("Remarks"))
                    .build(),
                siteId, aopYear, siteName != null ? siteName : "");

            AOPMessageVM response = new AOPMessageVM();
            response.setCode(200);
            response.setData(data);
            response.setMessage("Data fetched successfully");
            return response;
        } catch (Exception e) {
            throw new RuntimeException("Failed to fetch profit center data", e);
        }
    }

    @Override
    @Transactional
    public List<ProfitCenterDTO> saveProfitCenterData(List<ProfitCenterDTO> profitCenterDTOs, String aopYear, String siteId, String siteName) {
        String updatedBy = Utility.getUserName();
        List<ProfitCenterDTO> failedRecords = new ArrayList<>();

        Map<Integer, java.util.function.Function<ProfitCenterDTO, String>> monthValueGetters = new java.util.LinkedHashMap<>();
        monthValueGetters.put(1,  ProfitCenterDTO::getJan);
        monthValueGetters.put(2,  ProfitCenterDTO::getFeb);
        monthValueGetters.put(3,  ProfitCenterDTO::getMar);
        monthValueGetters.put(4,  ProfitCenterDTO::getApr);
        monthValueGetters.put(5,  ProfitCenterDTO::getMay);
        monthValueGetters.put(6,  ProfitCenterDTO::getJun);
        monthValueGetters.put(7,  ProfitCenterDTO::getJul);
        monthValueGetters.put(8,  ProfitCenterDTO::getAug);
        monthValueGetters.put(9,  ProfitCenterDTO::getSep);
        monthValueGetters.put(10, ProfitCenterDTO::getOct);
        monthValueGetters.put(11, ProfitCenterDTO::getNov);
        monthValueGetters.put(12, ProfitCenterDTO::getDec);

        Map<String, String> unitNameToId = null;
        Set<String> processedUnitIds = new java.util.HashSet<>();

        for (ProfitCenterDTO dto : profitCenterDTOs) {
            try {
                String unitId = (dto.getId() != null && !dto.getId().trim().isEmpty()) ? dto.getId() : null;
                String remarks = dto.getRemarks() != null ? dto.getRemarks() : "";

                // Derive unitId from Unit name when not provided
                if (unitId == null) {
                    if (unitNameToId == null) {
                        unitNameToId = new java.util.HashMap<>();
                        AOPMessageVM unitResp = getProfitCenterUomDropdown(siteId, siteName);
                        if (unitResp != null && unitResp.getData() instanceof List<?>) {
                            for (Object o : (List<?>) unitResp.getData()) {
                                if (o instanceof Map<?, ?>) {
                                    Map<?, ?> m = (Map<?, ?>) o;
                                    Object u = m.get("Unit");
                                    Object i = m.get("Id");
                                    if (u != null && i != null) {
                                        unitNameToId.putIfAbsent(u.toString().trim().toLowerCase(), i.toString());
                                    }
                                }
                            }
                        }
                    }
                    String unitName = dto.getUnit() != null ? dto.getUnit().trim().toLowerCase() : null;
                    unitId = unitName != null ? unitNameToId.get(unitName) : null;
                    if (unitId == null) {
                        dto.setSaveStatus("Failed");
                        dto.setErrorMessage("Invalid Unit");
                        failedRecords.add(dto);
                        continue;
                    }
                    dto.setId(unitId);
                }

                if (!validateUniqueUnitId(unitId, processedUnitIds, dto)) {
                    failedRecords.add(dto);
                    continue;
                }

                for (Map.Entry<Integer, java.util.function.Function<ProfitCenterDTO, String>> entry : monthValueGetters.entrySet()) {
                    int month = entry.getKey();
                    String value = entry.getValue().apply(dto);

                    if (value == null) {
                        continue;
                    }

                    String checkSql = "SELECT COUNT(1) FROM ThroughputProfitTransaction " +
                                      "WHERE Unit_Id = ? AND AOPMonth = ? AND AuditYear = ?";
                    int count = jdbcTemplate.queryForObject(checkSql, Integer.class, unitId, month, aopYear);

                    if (count > 0) {
                        String updateSql = "UPDATE ThroughputProfitTransaction " +
                                           "SET AttributeValue = ?, Remarks = ?, ModifiedOn = GETDATE(), [User] = ? " +
                                           "WHERE Unit_Id = ? AND AOPMonth = ? AND AuditYear = ?";
                        jdbcTemplate.update(updateSql,
                            new java.math.BigDecimal(value),
                            remarks,
                            updatedBy,
                            unitId,
                            month,
                            aopYear);
                    } else {
                        String insertSql = "INSERT INTO ThroughputProfitTransaction " +
                                           "(Id, Unit_Id, AOPMonth, AuditYear, AttributeValue, Remarks, " +
                                           " CreatedOn, ModifiedOn, [User], IsMonthwise) " +
                                           "VALUES (NEWID(), ?, ?, ?, ?, ?, GETDATE(), GETDATE(), ?, 1)";
                        jdbcTemplate.update(insertSql,
                            unitId,
                            month,
                            aopYear,
                            new java.math.BigDecimal(value),
                            remarks,
                            updatedBy);
                    }
                }
            } catch (Exception e) {
                dto.setSaveStatus("Failed");
                dto.setErrorMessage(e.getMessage());
                failedRecords.add(dto);
            }
        }

        return failedRecords;
    }

    /**
     * Returns true if the unitId has not been seen yet in this batch (and registers it).
     * Otherwise marks the dto as Failed and returns false.
     */
    private boolean validateUniqueUnitId(String unitId, Set<String> processedUnitIds, ProfitCenterDTO dto) {
        if (processedUnitIds.add(unitId.trim().toLowerCase())) {
            return true;
        }
        dto.setSaveStatus("Failed");
        dto.setErrorMessage("Duplicate Unit");
        return false;
    }
@Override
    public AOPMessageVM deleteProfitCenterData(String id, String aopYear) { 

        String sql = "DELETE FROM ThroughputProfitTransaction WHERE Unit_Id = ? AND AuditYear = ?";
        jdbcTemplate.update(sql, id, aopYear);
        AOPMessageVM response = new AOPMessageVM();
        response.setCode(200);
        response.setMessage("Data deleted successfully");
        return response;
    }

    @Override
    @SuppressWarnings("unchecked")
    public byte[] createProfitCenterExcel(String siteId, String aopYear, String siteName, boolean isAfterSave, List<ProfitCenterDTO> dtoList) {
        try {
            if (!isAfterSave) {
                AOPMessageVM result = getProfitCenterData(siteId, aopYear, siteName);
                dtoList = (List<ProfitCenterDTO>) result.getData();
            }
            if (dtoList == null) {
                dtoList = new ArrayList<>();
            }

            // Dynamic month headers: April of start year -> March of end year (e.g. 2026-27)
            int startYear = Integer.parseInt(aopYear.substring(0, 4));
            String[] monthNames = { "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec", "Jan", "Feb", "Mar" };
            List<String> headerNames = new ArrayList<>(Arrays.asList("Unit", "UOM"));
            for (int i = 0; i < 12; i++) {
                int yr = i < 9 ? startYear : startYear + 1;
                headerNames.add(monthNames[i] + "-" + String.format("%02d", yr % 100));
            }
            final int statusCol = 14;
            if (isAfterSave) {
                headerNames.add("Status");
                headerNames.add("Error Description");
            }
            final int idCol = headerNames.size();
            headerNames.addAll(Arrays.asList("Id", "SiteId", "Remarks"));
            final int hiddenEnd = headerNames.size() - 1;

            Workbook workbook = new XSSFWorkbook();
            Sheet sheet = workbook.createSheet("ProfitCenter");
            int currentRow = 0;

            CellStyle unlockedStyle = Utility.createBorderedStyle(workbook);
            unlockedStyle.setLocked(false);
            CellStyle lockedStyle = Utility.createBorderedStyle(workbook);
            lockedStyle.setLocked(true);
            CellStyle headerStyle = Utility.createBoldBorderedStyle(workbook);
            headerStyle.setLocked(true);

            Row headerRow = sheet.createRow(currentRow++);
            for (int col = 0; col < headerNames.size(); col++) {
                Cell cell = headerRow.createCell(col);
                cell.setCellValue(headerNames.get(col));
                cell.setCellStyle(headerStyle);
            }

            for (ProfitCenterDTO dto : dtoList) {
                Row row = sheet.createRow(currentRow++);
                String[] texts = { dto.getUnit(), dto.getUom() };
                for (int c = 0; c < 2; c++) {
                    Cell cell = row.createCell(c);
                    cell.setCellValue(texts[c] != null ? texts[c] : "");
                    cell.setCellStyle(unlockedStyle);
                }

                String[] values = {
                    dto.getApr(), dto.getMay(), dto.getJun(), dto.getJul(), dto.getAug(), dto.getSep(),
                    dto.getOct(), dto.getNov(), dto.getDec(), dto.getJan(), dto.getFeb(), dto.getMar()
                };
                for (int m = 0; m < 12; m++) {
                    Cell cell = row.createCell(2 + m);
                    String v = values[m];
                    if (v == null || v.trim().isEmpty()) {
                        cell.setBlank();
                    } else {
                        try {
                            cell.setCellValue(new java.math.BigDecimal(v.trim()).doubleValue());
                        } catch (NumberFormatException nfe) {
                            cell.setCellValue(v);
                        }
                    }
                    cell.setCellStyle(unlockedStyle);
                }

                if (isAfterSave) {
                    Cell statusCell = row.createCell(statusCol);
                    statusCell.setCellValue(dto.getSaveStatus() != null ? dto.getSaveStatus() : "");
                    statusCell.setCellStyle(Utility.createBorderedStyle(workbook));

                    Cell errCell = row.createCell(statusCol + 1);
                    errCell.setCellValue(dto.getErrorMessage() != null ? dto.getErrorMessage() : "");
                    errCell.setCellStyle(unlockedStyle);
                }

                String[] hidden = { dto.getId(), dto.getSiteId() != null ? dto.getSiteId() : siteId, dto.getRemarks() };
                for (int h = 0; h < hidden.length; h++) {
                    Cell cell = row.createCell(idCol + h);
                    cell.setCellValue(hidden[h] != null ? hidden[h] : "");
                    cell.setCellStyle(lockedStyle);
                }
            }

            for (int col = 0; col < idCol; col++) {
                if (!(isAfterSave && col == statusCol)) {
                    sheet.setDefaultColumnStyle(col, unlockedStyle);
                }
            }
            for (int col = 0; col < headerNames.size(); col++) {
                if (col < idCol || col > hiddenEnd) {
                    sheet.autoSizeColumn(col);
                }
            }
            for (int col = idCol; col <= hiddenEnd; col++) {
                sheet.setColumnHidden(col, true);
            }
            org.apache.poi.xssf.usermodel.XSSFSheet xssfSheet = (org.apache.poi.xssf.usermodel.XSSFSheet) sheet;
            xssfSheet.lockFormatColumns(true);
            xssfSheet.lockFormatRows(false);
            xssfSheet.lockInsertRows(false);
            xssfSheet.lockDeleteRows(false);
            xssfSheet.protectSheet("");

            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            workbook.write(outputStream);
            workbook.close();
            return outputStream.toByteArray();
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public List<ProfitCenterDTO> readProfitCenterExcel(InputStream inputStream, String aopYear) {
        List<ProfitCenterDTO> resultList = new ArrayList<>();
        try (Workbook workbook = new XSSFWorkbook(inputStream)) {
            Sheet sheet = workbook.getSheetAt(0);
            Iterator<Row> rowIterator = sheet.iterator();
            int idCol = 14, siteIdCol = 15, remarksCol = 16;
            if (rowIterator.hasNext()) {
                Row header = rowIterator.next();
                for (int c = 0; c < header.getLastCellNum(); c++) {
                    String h = fbReadString(header.getCell(c));
                    if (h == null) {
                        continue;
                    }
                    switch (h) {
                        case "Id": idCol = c; break;
                        case "SiteId": siteIdCol = c; break;
                        case "Remarks": remarksCol = c; break;
                        default: break;
                    }
                }
            }
            while (rowIterator.hasNext()) {
                Row row = rowIterator.next();
                ProfitCenterDTO dto = new ProfitCenterDTO();
                try {
                    dto.setUnit(fbReadString(row.getCell(0)));
                    dto.setUom(fbReadString(row.getCell(1)));
                    dto.setId(fbReadString(row.getCell(idCol)));
                    dto.setSiteId(fbReadString(row.getCell(siteIdCol)));
                    dto.setRemarks(fbReadString(row.getCell(remarksCol)));
                    dto.setAopYear(aopYear);
                    if (dto.getUnit() == null && dto.getId() == null) {
                        continue; // blank row
                    }
                    dto.setApr(tnReadMonthValue(row.getCell(2)));
                    dto.setMay(tnReadMonthValue(row.getCell(3)));
                    dto.setJun(tnReadMonthValue(row.getCell(4)));
                    dto.setJul(tnReadMonthValue(row.getCell(5)));
                    dto.setAug(tnReadMonthValue(row.getCell(6)));
                    dto.setSep(tnReadMonthValue(row.getCell(7)));
                    dto.setOct(tnReadMonthValue(row.getCell(8)));
                    dto.setNov(tnReadMonthValue(row.getCell(9)));
                    dto.setDec(tnReadMonthValue(row.getCell(10)));
                    dto.setJan(tnReadMonthValue(row.getCell(11)));
                    dto.setFeb(tnReadMonthValue(row.getCell(12)));
                    dto.setMar(tnReadMonthValue(row.getCell(13)));
                } catch (Exception e) {
                    dto.setSaveStatus("Failed");
                    dto.setErrorMessage(e.getMessage() != null ? e.getMessage() : "Failed to read row");
                }
                resultList.add(dto);
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to read Profit Center Excel", e);
        }
        return resultList;
    }

    @Override
    @Transactional
    public AOPMessageVM importProfitCenterExcel(String siteId, String aopYear, String siteName, MultipartFile file) {
        if (file.isEmpty() || file.getOriginalFilename() == null || !file.getOriginalFilename().endsWith(".xlsx")) {
            throw new IllegalArgumentException("Invalid or empty Excel file.");
        }
        try {
            List<ProfitCenterDTO> data = readProfitCenterExcel(file.getInputStream(), aopYear);
            List<ProfitCenterDTO> failedRecords = new ArrayList<>();

            List<ProfitCenterDTO> validRecords = new ArrayList<>();
            for (ProfitCenterDTO dto : data) {
                if ("Failed".equals(dto.getSaveStatus())) {
                    failedRecords.add(dto);
                    continue;
                }
                validRecords.add(dto);
            }
            // Single batch call so duplicate unitIds across the file are detected
            failedRecords.addAll(saveProfitCenterData(validRecords, aopYear, siteId, siteName));

            AOPMessageVM aopMessageVM = new AOPMessageVM();
            if (!failedRecords.isEmpty()) {
                byte[] fileByteArray = createProfitCenterExcel(siteId, aopYear, null, true, failedRecords);
                aopMessageVM.setData(Base64.getEncoder().encodeToString(fileByteArray));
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
            throw new RuntimeException("Failed to import Profit Center data", ex);
        }
    }

    @Override
    public AOPMessageVM getProfitCenterUomDropdown(String siteId, String siteName) {
        try {
            String sql = "EXEC Sp_GetProfitCenterUomDropdown @siteId = ?, @siteName = ?";
            List<Map<String, Object>> data = jdbcTemplate.queryForList(sql, siteId, siteName != null ? siteName : "");

            AOPMessageVM response = new AOPMessageVM();
            response.setCode(200);
            response.setData(data);
            response.setMessage("Data fetched successfully");
            return response;
        } catch (Exception e) {
            throw new RuntimeException("Failed to fetch profit center UOM dropdown data", e);
        }
    }


    @Override
    public AOPMessageVM getThroughputNorms(String siteName, String aopYear) {
        try {
            String effectiveSiteName = (siteName != null && !siteName.trim().isEmpty()) ? siteName : "SEZ";
            String sql = "EXEC Sp_GetThroughputNorms @siteName = ?, @AOPYear = ?";

            List<ThroughputNormsDTO> data = jdbcTemplate.query(sql, (rs, rowNum) ->
                ThroughputNormsDTO.builder()
                    .id(rs.getString("Id"))
                    .materialId(rs.getString("Id"))
                    .unit(rs.getString("Unit"))
                    .unitId(rs.getString("UnitId"))
                    .materialCode(rs.getString("MaterialCode"))
                    .materialCodeDecription(rs.getString("MaterialCodeDecription"))
                    .displayName(rs.getString("DisplayName"))
                    .uom(rs.getString("UOM"))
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
                    .remarks(rs.getString("Remarks"))
                    .build(),
                effectiveSiteName, aopYear);

            AOPMessageVM response = new AOPMessageVM();
            response.setCode(200);
            response.setData(data);
            response.setMessage("Data fetched successfully");
            return response;
        } catch (Exception e) {
            throw new RuntimeException("Failed to fetch throughput norms data", e);
        }
    }

    @Override
    @Transactional
    public List<ThroughputNormsDTO> saveThroughputNorms(List<ThroughputNormsDTO> throughputNormsDTOs, String aopYear, String siteId, String siteName) {
        String updatedBy = Utility.getUserName();
        List<ThroughputNormsDTO> failedRecords = new ArrayList<>();

        Map<Integer, java.util.function.Function<ThroughputNormsDTO, String>> monthValueGetters = new java.util.LinkedHashMap<>();
        monthValueGetters.put(4,  ThroughputNormsDTO::getApr);
        monthValueGetters.put(5,  ThroughputNormsDTO::getMay);
        monthValueGetters.put(6,  ThroughputNormsDTO::getJun);
        monthValueGetters.put(7,  ThroughputNormsDTO::getJul);
        monthValueGetters.put(8,  ThroughputNormsDTO::getAug);
        monthValueGetters.put(9,  ThroughputNormsDTO::getSep);
        monthValueGetters.put(10, ThroughputNormsDTO::getOct);
        monthValueGetters.put(11, ThroughputNormsDTO::getNov);
        monthValueGetters.put(12, ThroughputNormsDTO::getDec);
        monthValueGetters.put(1,  ThroughputNormsDTO::getJan);
        monthValueGetters.put(2,  ThroughputNormsDTO::getFeb);
        monthValueGetters.put(3,  ThroughputNormsDTO::getMar);

        Map<String, String> unitNameToId = null;
        Map<String, String> materialCodeToId = null;
        List<Object[]> resolvedRows = new ArrayList<>();

        for (ThroughputNormsDTO dto : throughputNormsDTOs) {
            try {
                String originalId = dto.getId();
                String materialId = (dto.getMaterialId() != null && !dto.getMaterialId().trim().isEmpty())
                    ? dto.getMaterialId()
                    : null;
                String unitId = (dto.getUnitId() != null && !dto.getUnitId().trim().isEmpty())
                    ? dto.getUnitId()
                    : null;
                String remarks = dto.getRemarks() != null ? dto.getRemarks() : "";

                // Derive unitId from Unit name when not provided
                if (unitId == null) {
                    if (unitNameToId == null) {
                        unitNameToId = new java.util.HashMap<>();
                        AOPMessageVM unitResp = getProfitCenterUomDropdown(siteId, siteName);
                        if (unitResp != null && unitResp.getData() instanceof List<?>) {
                            for (Object o : (List<?>) unitResp.getData()) {
                                if (o instanceof Map<?, ?>) {
                                    Map<?, ?> m = (Map<?, ?>) o;
                                    Object u = m.get("Unit");
                                    Object i = m.get("Id");
                                    if (u != null && i != null) {
                                        unitNameToId.putIfAbsent(u.toString().trim().toLowerCase(), i.toString());
                                    }
                                }
                            }
                        }
                    }
                    String unitName = dto.getUnit() != null ? dto.getUnit().trim().toLowerCase() : null;
                    unitId = unitName != null ? unitNameToId.get(unitName) : null;
                    if (unitId == null) {
                        dto.setSaveStatus("Failed");
                        dto.setErrorMessage("Invalid Unit");
                        failedRecords.add(dto);
                        continue;
                    }
                    dto.setUnitId(unitId);
                }

                // Derive materialId from MaterialCode when not provided
                if (materialId == null) {
                    String code = dto.getMaterialCode() != null ? dto.getMaterialCode().trim() : "";
                    if (!code.isEmpty()) {
                        if (materialCodeToId == null) {
                            materialCodeToId = new java.util.HashMap<>();
                            AOPMessageVM matResp = getNormsMaterialDropdown(null);
                            if (matResp != null && matResp.getData() instanceof List<?>) {
                                for (Object o : (List<?>) matResp.getData()) {
                                    if (o instanceof NormsMaterialDropdownDTO) {
                                        NormsMaterialDropdownDTO m = (NormsMaterialDropdownDTO) o;
                                        if (m.getUnit() != null && m.getMaterialId() != null) {
                                            materialCodeToId.putIfAbsent(m.getUnit().trim().toLowerCase(), m.getMaterialId());
                                        }
                                    }
                                }
                            }
                        }
                        materialId = materialCodeToId.get(code.toLowerCase());
                        if (materialId == null) {
                            dto.setSaveStatus("Failed");
                            dto.setErrorMessage("Invalid Material Code");
                            failedRecords.add(dto);
                            continue;
                        }
                        dto.setMaterialId(materialId);
                    } else {
                        materialId = dto.getId();
                    }
                }

                if (materialId == null) {
                    dto.setSaveStatus("Failed");
                    dto.setErrorMessage("Invalid Material Code");
                    failedRecords.add(dto);
                    continue;
                }

                resolvedRows.add(new Object[] { dto, unitId, materialId });
            } catch (Exception e) {
                dto.setSaveStatus("Failed");
                dto.setErrorMessage(e.getMessage());
                failedRecords.add(dto);
            }
        }

        // Validate uniqueness of (unitId + materialId) across the whole request:
        // if a combination is duplicated, none of the DTOs carrying it are saved.
        Set<String> duplicateKeys = findDuplicateThroughputNormKeys(resolvedRows);

        for (Object[] row : resolvedRows) {
            ThroughputNormsDTO dto = (ThroughputNormsDTO) row[0];
            String unitId = (String) row[1];
            String materialId = (String) row[2];
            try {
                String originalId = dto.getId();
                String remarks = dto.getRemarks() != null ? dto.getRemarks() : "";

                boolean isExistingRecord = (originalId != null && !originalId.trim().isEmpty()
                    && !originalId.startsWith("new_row_") && !originalId.startsWith("row_"));

                String compositeKey = buildThroughputNormKey(unitId, materialId);
                if (duplicateKeys.contains(compositeKey)) {
                    dto.setSaveStatus("Failed");
                    dto.setErrorMessage("Duplicate Unit and Material combination.");
                    failedRecords.add(dto);
                    continue;
                }
                // For new rows (or rows whose material is being changed) the combination must not already exist
                if (!isExistingRecord || !materialId.equalsIgnoreCase(originalId.trim())) {
                    Integer existing = jdbcTemplate.queryForObject(
                        "SELECT COUNT(1) FROM ThroughputNormsTransaction WHERE Material_Id = ? AND Unit_Id = ? AND AuditYear = ?",
                        Integer.class, materialId, unitId, aopYear);
                    if (existing != null && existing > 0) {
                        dto.setSaveStatus("Failed");
                        dto.setErrorMessage("Duplicate Unit and Material combination already exists.");
                        failedRecords.add(dto);
                        continue;
                    }
                }

                for (Map.Entry<Integer, java.util.function.Function<ThroughputNormsDTO, String>> entry : monthValueGetters.entrySet()) {
                    int month = entry.getKey();
                    String value = entry.getValue().apply(dto);

                    if (value == null) {
                        continue;
                    }

                    // Condition 1: If original id is available, update the existing record by id
                    if (isExistingRecord) {
                        String checkByIdSql = "SELECT COUNT(1) FROM ThroughputNormsTransaction " +
                                              "WHERE Material_Id = ? AND AOPMonth = ? AND AuditYear = ?";
                        int countById = jdbcTemplate.queryForObject(checkByIdSql, Integer.class, originalId, month, aopYear);

                        if (countById > 0) {
                            String updateSql = "UPDATE ThroughputNormsTransaction " +
                                               "SET Material_Id = ?, Unit_Id = ?, AttributeValue = ?, Remarks = ?, ModifiedOn = GETDATE(), [User] = ? " +
                                               "WHERE Material_Id = ? AND AOPMonth = ? AND AuditYear = ?";
                            jdbcTemplate.update(updateSql,
                                materialId,
                                unitId,
                                new java.math.BigDecimal(value),
                                remarks,
                                updatedBy,
                                originalId,
                                month,
                                aopYear);
                            continue;
                        }
                    }

                    // Condition 2: If id is NULL/new, check if (Material_Id + Unit_Id + Month + Year) exists to UPDATE, else INSERT
                    String checkSql = "SELECT COUNT(1) FROM ThroughputNormsTransaction " +
                                      "WHERE Material_Id = ? AND AOPMonth = ? AND AuditYear = ? AND Unit_Id = ?";
                    int count = jdbcTemplate.queryForObject(checkSql, Integer.class, materialId, month, aopYear, unitId);

                    if (count > 0) {
                        String updateSql = "UPDATE ThroughputNormsTransaction " +
                                           "SET AttributeValue = ?, Remarks = ?, ModifiedOn = GETDATE(), [User] = ? " +
                                           "WHERE Material_Id = ? AND AOPMonth = ? AND AuditYear = ? AND Unit_Id = ?";
                        jdbcTemplate.update(updateSql,
                            new java.math.BigDecimal(value),
                            remarks,
                            updatedBy,
                            materialId,
                            month,
                            aopYear,
                            unitId);
                    } else {
                        String insertSql = "INSERT INTO ThroughputNormsTransaction " +
                                           "(Id, Material_Id, Unit_Id, AOPMonth, AuditYear, AttributeValue, Remarks, " +
                                           " CreatedOn, ModifiedOn, [User], IsMonthwise) " +
                                           "VALUES (NEWID(), ?, ?, ?, ?, ?, ?, GETDATE(), GETDATE(), ?, 1)";
                        jdbcTemplate.update(insertSql,
                            materialId,
                            unitId,
                            month,
                            aopYear,
                            new java.math.BigDecimal(value),
                            remarks,
                            updatedBy);
                    }
                }
            } catch (Exception e) {
                dto.setSaveStatus("Failed");
                dto.setErrorMessage(e.getMessage());
                failedRecords.add(dto);
            }
        }

        return failedRecords;
    }

    private String buildThroughputNormKey(String unitId, String materialId) {
        return unitId.trim().toLowerCase() + "|" + materialId.trim().toLowerCase();
    }

    /**
     * Returns the (unitId|materialId) keys that occur more than once.
     * Each row is {ThroughputNormsDTO dto, String unitId, String materialId}.
     */
    private Set<String> findDuplicateThroughputNormKeys(List<Object[]> resolvedRows) {
        Set<String> seen = new HashSet<>();
        Set<String> duplicates = new HashSet<>();
        for (Object[] row : resolvedRows) {
            String key = buildThroughputNormKey((String) row[1], (String) row[2]);
            if (!seen.add(key)) {
                duplicates.add(key);
            }
        }
        return duplicates;
    }

    public AOPMessageVM deleteThroughputNorms(String materialId, String unitId, String aopYear) {
        String sql = "DELETE FROM ThroughputNormsTransaction WHERE Material_Id = ? AND Unit_Id = ? AND AuditYear = ?";
        jdbcTemplate.update(sql, materialId, unitId, aopYear);
        AOPMessageVM response = new AOPMessageVM();
        response.setCode(200);
        response.setMessage("Data deleted successfully");
        return response;
    }

    @Override
    public AOPMessageVM getNormsMaterialDropdown(String siteName) {
        try {
            String effectiveSiteName = (siteName != null && !siteName.trim().isEmpty()) ? siteName : "SEZ";
            String sql = "EXEC Sp_GetNormsMaterialDropdown @siteName = ?";

            List<NormsMaterialDropdownDTO> data = jdbcTemplate.query(sql, (rs, rowNum) ->
                NormsMaterialDropdownDTO.builder()
                    .materialId(rs.getString("MaterialId"))
                    .unit(rs.getString("Unit"))
                    .displayName(rs.getString("DisplayName"))
                    .uom(rs.getString("UOM"))
                    .build(),
                effectiveSiteName);

            AOPMessageVM response = new AOPMessageVM();
            response.setCode(200);
            response.setData(data);
            response.setMessage("Data fetched successfully");
            return response;
        } catch (Exception e) {
            throw new RuntimeException("Failed to fetch norms material dropdown data", e);
        }
    }

    @Override
    public AOPMessageVM getJwUnit(String siteId, String aopYear) {
        try {
            String sql = "EXEC dbo.sp_GetJwUnitData @SiteId = ?, @AOPYear = ?";

            List<JwUnitDTO> data = jdbcTemplate.query(sql, (rs, rowNum) ->
                JwUnitDTO.builder()
                    .id(rs.getString("id"))
                    .normParameterFkId(rs.getString("normParameterFkId"))
                    .siteFkId(rs.getString("siteFkId"))
                    .aopYear(rs.getString("aopYear"))
                    .normParameterTypeName(rs.getString("normParameterTypeName"))
                    .normParameterTypeDisplayName(rs.getString("normParameterTypeDisplayName"))
                    .productName(rs.getString("productName"))
                    .displayName(rs.getString("displayName"))
                    .uom(rs.getString("UOM"))
                    .sequenceOrder(rs.getObject("sequenceOrder") != null ? rs.getInt("sequenceOrder") : null)
                    .april(rs.getObject("april") != null ? rs.getDouble("april") : 0.0)
                    .may(rs.getObject("may") != null ? rs.getDouble("may") : 0.0)
                    .june(rs.getObject("june") != null ? rs.getDouble("june") : 0.0)
                    .july(rs.getObject("july") != null ? rs.getDouble("july") : 0.0)
                    .aug(rs.getObject("aug") != null ? rs.getDouble("aug") : 0.0)
                    .sep(rs.getObject("sep") != null ? rs.getDouble("sep") : 0.0)
                    .oct(rs.getObject("oct") != null ? rs.getDouble("oct") : 0.0)
                    .nov(rs.getObject("nov") != null ? rs.getDouble("nov") : 0.0)
                    .dec(rs.getObject("dec") != null ? rs.getDouble("dec") : 0.0)
                    .jan(rs.getObject("jan") != null ? rs.getDouble("jan") : 0.0)
                    .feb(rs.getObject("feb") != null ? rs.getDouble("feb") : 0.0)
                    .march(rs.getObject("march") != null ? rs.getDouble("march") : 0.0)
                    .avgNorms(rs.getObject("avgNorms") != null ? rs.getDouble("avgNorms") : 0.0)
                    .remarks(rs.getString("remarks"))
                    .isEditable(rs.getObject("isEditable") != null ? rs.getBoolean("isEditable") : true)
                    .isVisible(rs.getObject("isVisible") != null ? rs.getBoolean("isVisible") : true)
                    .build(),
                siteId, aopYear);

            AOPMessageVM response = new AOPMessageVM();
            response.setCode(200);
            response.setData(data);
            response.setMessage("Data fetched successfully");
            return response;
        } catch (Exception e) {
            throw new RuntimeException("Failed to fetch JW Unit data", e);
        }
    }

    @Override
    @Transactional
    public List<JwUnitDTO> saveJwUnit(List<JwUnitDTO> jwUnitDTOs, String aopYear) {
        String updatedBy = Utility.getUserName();
        List<JwUnitDTO> failedRecords = new ArrayList<>();

        for (JwUnitDTO dto : jwUnitDTOs) {
            try {
                String normParamId = dto.getNormParameterFkId() != null ? dto.getNormParameterFkId() : dto.getId();
                String siteId = dto.getSiteFkId();
                String year = (aopYear != null && !aopYear.isEmpty()) ? aopYear : dto.getAopYear();

                if (normParamId == null || siteId == null || year == null) {
                    continue;
                }

                String checkSql = "SELECT COUNT(1) FROM dbo.JwUnitTransactionData " +
                                  "WHERE NormParameter_FK_Id = ? AND Site_FK_Id = ? AND AOPYear = ?";
                int count = jdbcTemplate.queryForObject(checkSql, Integer.class, normParamId, siteId, year);

                if (count > 0) {
                    String updateSql = "UPDATE dbo.JwUnitTransactionData " +
                                       "SET April = ?, May = ?, June = ?, July = ?, Aug = ?, Sep = ?, Oct = ?, Nov = ?, Dec = ?, Jan = ?, Feb = ?, March = ?, " +
                                       "Remarks = ?, UpdatedDate = GETDATE(), UpdatedBy = ? " +
                                       "WHERE NormParameter_FK_Id = ? AND Site_FK_Id = ? AND AOPYear = ?";
                    jdbcTemplate.update(updateSql,
                        dto.getApril(), dto.getMay(), dto.getJune(), dto.getJuly(),
                        dto.getAug(), dto.getSep(), dto.getOct(), dto.getNov(),
                        dto.getDec(), dto.getJan(), dto.getFeb(), dto.getMarch(),
                        dto.getRemarks(), updatedBy,
                        normParamId, siteId, year);
                } else {
                    String insertSql = "INSERT INTO dbo.JwUnitTransactionData " +
                                       "(Id, NormParameter_FK_Id, Site_FK_Id, April, May, June, July, Aug, Sep, Oct, Nov, Dec, Jan, Feb, March, " +
                                       "Remarks, AOPYear, CreatedDate, UpdatedDate, UpdatedBy) " +
                                       "VALUES (NEWID(), ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, GETDATE(), GETDATE(), ?)";
                    jdbcTemplate.update(insertSql,
                        normParamId, siteId,
                        dto.getApril(), dto.getMay(), dto.getJune(), dto.getJuly(),
                        dto.getAug(), dto.getSep(), dto.getOct(), dto.getNov(),
                        dto.getDec(), dto.getJan(), dto.getFeb(), dto.getMarch(),
                        dto.getRemarks(), year, updatedBy);
                }
            } catch (Exception e) {
                dto.setSaveStatus("Failed");
                dto.setErrorMessage(e.getMessage());
                failedRecords.add(dto);
            }
        }
        return failedRecords;
    }

    @Override
    public AOPMessageVM getFixedBedAndLabCostData(String aopYear) {
        try {
            String sql = "EXEC dbo.SP_GetFixedBedAndLabCostData @AopYear = ?";

            List<FixedBedAndLabCostDTO> data = jdbcTemplate.query(sql, (rs, rowNum) -> {
                String id = rs.getString("Id");
                String costCenterMasterId = rs.getString("CostCenterMasterId");
                String materialMasterId = rs.getString("MaterialMasterId");

                return FixedBedAndLabCostDTO.builder()
                    .id(id != null ? id : (costCenterMasterId + "_" + (materialMasterId != null ? materialMasterId : "")))
                    .costCenterMasterId(costCenterMasterId)
                    .materialMasterId(materialMasterId)
                    .costCenterDescription(rs.getString("CostCenterDescription"))
                    .material(rs.getString("Material"))
                    .uom(rs.getString("UOM"))
                    .aopYear(aopYear)
                    .apr(rs.getObject("Apr") != null ? rs.getDouble("Apr") : 0.0)
                    .may(rs.getObject("May") != null ? rs.getDouble("May") : 0.0)
                    .jun(rs.getObject("Jun") != null ? rs.getDouble("Jun") : 0.0)
                    .jul(rs.getObject("Jul") != null ? rs.getDouble("Jul") : 0.0)
                    .aug(rs.getObject("Aug") != null ? rs.getDouble("Aug") : 0.0)
                    .sep(rs.getObject("Sep") != null ? rs.getDouble("Sep") : 0.0)
                    .oct(rs.getObject("Oct") != null ? rs.getDouble("Oct") : 0.0)
                    .nov(rs.getObject("Nov") != null ? rs.getDouble("Nov") : 0.0)
                    .dec(rs.getObject("Dec") != null ? rs.getDouble("Dec") : 0.0)
                    .jan(rs.getObject("Jan") != null ? rs.getDouble("Jan") : 0.0)
                    .feb(rs.getObject("Feb") != null ? rs.getDouble("Feb") : 0.0)
                    .mar(rs.getObject("Mar") != null ? rs.getDouble("Mar") : 0.0)
                    .remarks(rs.getString("Remarks"))
                    .build();
            }, aopYear);

            AOPMessageVM response = new AOPMessageVM();
            response.setCode(200);
            response.setData(data);
            response.setMessage("Data fetched successfully");
            return response;
        } catch (Exception e) {
            throw new RuntimeException("Failed to fetch Fixed Bed and Lab Cost data", e);
        }
    }

    @Override
    public AOPMessageVM getFixedBedCostCentersDropdowns() {
        return getFBSCCostCenterDropdown();
    }

    @Override
    public AOPMessageVM getFBSCCostCenterDropdown() {
        try {
            String sql = "EXEC dbo.Sp_GetFBSCCostCenterDropdown";

            List<Map<String, Object>> data = jdbcTemplate.queryForList(sql);

            AOPMessageVM response = new AOPMessageVM();
            response.setCode(200);
            response.setData(data);
            response.setMessage("Cost Center dropdown fetched successfully");
            return response;
        } catch (Exception e) {
            throw new RuntimeException("Failed to fetch Cost Center dropdown data", e);
        }
    }

    @Override
    public AOPMessageVM getFBSCMaterialDropdown() {
        try {
            String sql = "EXEC dbo.Sp_GetFBSCMaterialDropdown";

            List<Map<String, Object>> data = jdbcTemplate.queryForList(sql);

            AOPMessageVM response = new AOPMessageVM();
            response.setCode(200);
            response.setData(data);
            response.setMessage("Material dropdown fetched successfully");
            return response;
        } catch (Exception e) {
            throw new RuntimeException("Failed to fetch Material dropdown data", e);
        }
    }

    @Override
    @Transactional
    public List<FixedBedAndLabCostDTO> saveFixedBedAndLabCostData(List<FixedBedAndLabCostDTO> dtos, String aopYear) {
        String updatedBy = Utility.getUserName();
        List<FixedBedAndLabCostDTO> failedRecords = new ArrayList<>();
        Set<String> processedKeys = new HashSet<>();

        for (FixedBedAndLabCostDTO dto : dtos) {
            try {
                String costCenterMasterId = dto.getCostCenterMasterId() != null && !dto.getCostCenterMasterId().isEmpty() && !dto.getCostCenterMasterId().startsWith("new_row_")
                    ? dto.getCostCenterMasterId()
                    : null;
                String materialMasterId = dto.getMaterialMasterId() != null && !dto.getMaterialMasterId().isEmpty() && !dto.getMaterialMasterId().startsWith("new_row_")
                    ? dto.getMaterialMasterId()
                    : null;
                String year = (aopYear != null && !aopYear.isEmpty()) ? aopYear : dto.getAopYear();

                if (year == null) {
                    continue;
                }

                // If costCenterMasterId is missing, look up by description
                if (costCenterMasterId == null || costCenterMasterId.isEmpty()) {
                    String desc = dto.getCostCenterDescription();
                    if (desc != null && !desc.isEmpty()) {
                        List<String> existingIds = jdbcTemplate.queryForList(
                            "SELECT TOP 1 CAST(Id AS VARCHAR(50)) FROM dbo.FBSCCostCenterMaster WHERE CostCenterDescription = ? OR CostCenter = ?",
                            String.class, desc, desc
                        );
                        if (!existingIds.isEmpty()) {
                            costCenterMasterId = existingIds.get(0);
                        }
                        else {
                            dto.setSaveStatus("Failed");
                            dto.setErrorMessage("Invalid Cost Center Description.");
                            failedRecords.add(dto);
                            continue;
                        }
                    }
                }

                // If materialMasterId is missing, look up by material name
                if (materialMasterId == null || materialMasterId.isEmpty()) {
                    String mat = dto.getMaterial();
                    if (mat != null && !mat.isEmpty()) {
                        List<String> existingMatIds = jdbcTemplate.queryForList(
                            "SELECT TOP 1 CAST(Id AS VARCHAR(50)) FROM dbo.FBSCMaterialMaster WHERE Material = ?",
                            String.class, mat
                        );
                        if (!existingMatIds.isEmpty()) {
                            materialMasterId = existingMatIds.get(0);
                        }
                        else {
                            dto.setSaveStatus("Failed");
                            dto.setErrorMessage("Invalid Material.");
                            failedRecords.add(dto);
                            continue;
                        }
                    }
                }

                if (costCenterMasterId == null || costCenterMasterId.isEmpty()) {
                    dto.setSaveStatus("Failed");
                    dto.setErrorMessage("Cost Center Description is required.");
                    failedRecords.add(dto);
                    continue;
                }

                if (materialMasterId == null || materialMasterId.isEmpty()) {
                    dto.setSaveStatus("Failed");
                    dto.setErrorMessage("Material is required.");
                    failedRecords.add(dto);
                    continue;
                }

                String id = dto.getId();
                boolean isExistingId = (id != null && !id.trim().isEmpty()
                    && !id.startsWith("new_row_") && !id.contains("_"));

                String validationError = validateUniqueCostCenterMaterial(
                    processedKeys, costCenterMasterId, materialMasterId, year, isExistingId ? id : null);
                if (validationError != null) {
                    dto.setSaveStatus("Failed");
                    dto.setErrorMessage(validationError);
                    failedRecords.add(dto);
                    continue;
                }

                // Condition 1: If existing Id is provided, update the record by Id directly
                if (isExistingId) {
                    String checkByIdSql = "SELECT COUNT(1) FROM dbo.FixedBedAndLabCostTransaction WHERE Id = ?";
                    int countById = jdbcTemplate.queryForObject(checkByIdSql, Integer.class, id);

                    if (countById > 0) {
                        String updateSql = "UPDATE dbo.FixedBedAndLabCostTransaction " +
                                           "SET CostCenterMasterId = ?, MaterialMasterId = ?, Apr = ?, May = ?, Jun = ?, Jul = ?, Aug = ?, Sep = ?, Oct = ?, Nov = ?, Dec = ?, Jan = ?, Feb = ?, Mar = ?, " +
                                           "Remarks = ?, UpdatedAt = GETDATE(), UpdatedBy = ? " +
                                           "WHERE Id = ?";
                        jdbcTemplate.update(updateSql,
                            costCenterMasterId, materialMasterId,
                            dto.getApr(), dto.getMay(), dto.getJun(), dto.getJul(),
                            dto.getAug(), dto.getSep(), dto.getOct(), dto.getNov(),
                            dto.getDec(), dto.getJan(), dto.getFeb(), dto.getMar(),
                            dto.getRemarks(), updatedBy,
                            id);
                        continue;
                    }
                }

                // Condition 2: Fallback / New record check by (CostCenterMasterId + MaterialMasterId + AopYear)
                String checkSql = "SELECT COUNT(1) FROM dbo.FixedBedAndLabCostTransaction " +
                                  "WHERE CostCenterMasterId = ? AND MaterialMasterId = ? AND AopYear = ?";
                int count = jdbcTemplate.queryForObject(checkSql, Integer.class, costCenterMasterId, materialMasterId, year);

                if (count > 0) {
                    String updateSql = "UPDATE dbo.FixedBedAndLabCostTransaction " +
                                       "SET Apr = ?, May = ?, Jun = ?, Jul = ?, Aug = ?, Sep = ?, Oct = ?, Nov = ?, Dec = ?, Jan = ?, Feb = ?, Mar = ?, " +
                                       "Remarks = ?, UpdatedAt = GETDATE(), UpdatedBy = ? " +
                                       "WHERE CostCenterMasterId = ? AND MaterialMasterId = ? AND AopYear = ?";
                    jdbcTemplate.update(updateSql,
                        dto.getApr(), dto.getMay(), dto.getJun(), dto.getJul(),
                        dto.getAug(), dto.getSep(), dto.getOct(), dto.getNov(),
                        dto.getDec(), dto.getJan(), dto.getFeb(), dto.getMar(),
                        dto.getRemarks(), updatedBy,
                        costCenterMasterId, materialMasterId, year);
                } else {
                    String insertSql = "INSERT INTO dbo.FixedBedAndLabCostTransaction " +
                                       "(Id, CostCenterMasterId, MaterialMasterId, AopYear, Apr, May, Jun, Jul, Aug, Sep, Oct, Nov, Dec, Jan, Feb, Mar, " +
                                       "Remarks, CreatedAt, CreatedBy) " +
                                       "VALUES (NEWID(), ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, GETDATE(), ?)";
                    jdbcTemplate.update(insertSql,
                        costCenterMasterId, materialMasterId, year,
                        dto.getApr(), dto.getMay(), dto.getJun(), dto.getJul(),
                        dto.getAug(), dto.getSep(), dto.getOct(), dto.getNov(),
                        dto.getDec(), dto.getJan(), dto.getFeb(), dto.getMar(),
                        dto.getRemarks(), updatedBy);
                }
            } catch (Exception e) {
                dto.setSaveStatus("Failed");
                dto.setErrorMessage(e.getMessage());
                failedRecords.add(dto);
            }
        }
        return failedRecords;
    }

    /**
     * Validates that the (CostCenterMasterId + MaterialMasterId) combination is unique for the year,
     * both within the current batch and (when updating by Id) against other existing rows.
     *
     * @return error message if duplicate, otherwise null
     */
    private String validateUniqueCostCenterMaterial(Set<String> processedKeys, String costCenterMasterId,
            String materialMasterId, String year, String existingId) {
        String key = (costCenterMasterId + "|" + materialMasterId + "|" + year).toLowerCase();
        if (!processedKeys.add(key)) {
            return "Duplicate combination of Cost Center and Material.";
        }
        if (existingId != null) {
            Integer dup = jdbcTemplate.queryForObject(
                "SELECT COUNT(1) FROM dbo.FixedBedAndLabCostTransaction " +
                "WHERE CostCenterMasterId = ? AND MaterialMasterId = ? AND AopYear = ? AND Id <> ?",
                Integer.class, costCenterMasterId, materialMasterId, year, existingId);
            if (dup != null && dup > 0) {
                return "Combination of Cost Center and Material already exists.";
            }
        }
        return null;
    }

    @Override
    @Transactional
    public AOPMessageVM deleteFixedBedAndLabCost(String masterId, String aopYear) {
        try {
            String sql = "DELETE FROM dbo.FixedBedAndLabCostTransaction WHERE (Id = ? OR CostCenterMasterId = ?) AND AopYear = ?";
            int rowsAffected = jdbcTemplate.update(sql, masterId, masterId, aopYear);

            AOPMessageVM response = new AOPMessageVM();
            response.setCode(200);
            response.setMessage(rowsAffected > 0 ? "Record deleted successfully" : "Record not found to delete");
            return response;
        } catch (Exception e) {
            throw new RuntimeException("Failed to delete Fixed Bed and Lab Cost transaction", e);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public byte[] createFixedBedAndLabCostExcel(String aopYear, boolean isAfterSave, List<FixedBedAndLabCostDTO> dtoList) {
        try {
            if (!isAfterSave) {
                AOPMessageVM result = getFixedBedAndLabCostData(aopYear);
                dtoList = (List<FixedBedAndLabCostDTO>) result.getData();
            }
            if (dtoList == null) {
                dtoList = new ArrayList<>();
            }

            // Dynamic month headers: April of start year -> March of end year (e.g. 2026-27)
            int startYear = Integer.parseInt(aopYear.substring(0, 4));
            String[] monthNames = { "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec", "Jan", "Feb", "Mar" };
            List<String> headerNames = new ArrayList<>(Arrays.asList("Cost Center Description", "Material", "UOM"));
            for (int i = 0; i < 12; i++) {
                int yr = i < 9 ? startYear : startYear + 1;
                headerNames.add(monthNames[i] + "-" + String.format("%02d", yr % 100));
            }
            // Visible: Status/Error Description (after save, from col 15); hidden columns are last
            final int statusCol = 15;
            if (isAfterSave) {
                headerNames.add("Status");
                headerNames.add("Error Description");
            }
            final int idCol = headerNames.size();
            headerNames.addAll(Arrays.asList("Id", "CostCenterMasterId", "MaterialMasterId"));
            final int hiddenEnd = headerNames.size() - 1;

            Workbook workbook = new XSSFWorkbook();
            Sheet sheet = workbook.createSheet("FixedBedAndLabCost");
            int currentRow = 0;

            CellStyle unlockedStyle = Utility.createBorderedStyle(workbook);
            unlockedStyle.setLocked(false);
            CellStyle lockedStyle = Utility.createBorderedStyle(workbook);
            lockedStyle.setLocked(true);
            CellStyle headerStyle = Utility.createBoldBorderedStyle(workbook);
            headerStyle.setLocked(true);

            Row headerRow = sheet.createRow(currentRow++);
            for (int col = 0; col < headerNames.size(); col++) {
                Cell cell = headerRow.createCell(col);
                cell.setCellValue(headerNames.get(col));
                cell.setCellStyle(headerStyle);
            }

            for (FixedBedAndLabCostDTO dto : dtoList) {
                Row row = sheet.createRow(currentRow++);
                String[] texts = {
                    dto.getCostCenterDescription(), dto.getMaterial(), dto.getUom()
                };
                for (int c = 0; c < 3; c++) {
                    Cell cell = row.createCell(c);
                    cell.setCellValue(texts[c] != null ? texts[c] : "");
                    cell.setCellStyle(unlockedStyle);
                }

                Double[] values = {
                    dto.getApr(), dto.getMay(), dto.getJun(), dto.getJul(), dto.getAug(), dto.getSep(),
                    dto.getOct(), dto.getNov(), dto.getDec(), dto.getJan(), dto.getFeb(), dto.getMar()
                };
                for (int m = 0; m < 12; m++) {
                    Cell cell = row.createCell(3 + m);
                    cell.setCellValue(values[m] != null ? values[m] : 0.0);
                    cell.setCellStyle(unlockedStyle);
                }

                if (isAfterSave) {
                    Cell statusCell = row.createCell(statusCol);
                    statusCell.setCellValue(dto.getSaveStatus() != null ? dto.getSaveStatus() : "");
                    statusCell.setCellStyle(Utility.createBorderedStyle(workbook));

                    Cell errCell = row.createCell(statusCol + 1);
                    errCell.setCellValue(dto.getErrorMessage() != null ? dto.getErrorMessage() : "");
                    errCell.setCellStyle(unlockedStyle);
                }

                String[] hidden = { dto.getId(), dto.getCostCenterMasterId(), dto.getMaterialMasterId() };
                for (int h = 0; h < hidden.length; h++) {
                    Cell cell = row.createCell(idCol + h);
                    cell.setCellValue(hidden[h] != null ? hidden[h] : "");
                    cell.setCellStyle(lockedStyle);
                }
            }

            // Default unlocked style for editable columns so newly inserted rows are editable
            for (int col = 0; col < idCol; col++) {
                if (!(isAfterSave && col == statusCol)) {
                    sheet.setDefaultColumnStyle(col, unlockedStyle);
                }
            }
            int totalCols = headerNames.size();
            for (int col = 0; col < totalCols; col++) {
                if (col < idCol || col > hiddenEnd) {
                    sheet.autoSizeColumn(col);
                }
            }
            for (int col = idCol; col <= hiddenEnd; col++) {
                sheet.setColumnHidden(col, true);
            }
            // Protect the sheet so locked (hidden) columns cannot be edited and column width/unhide
            // is disallowed (lockFormatColumns(true)); all other cells stay editable
            org.apache.poi.xssf.usermodel.XSSFSheet xssfSheet = (org.apache.poi.xssf.usermodel.XSSFSheet) sheet;
            xssfSheet.lockFormatColumns(true);
            xssfSheet.lockFormatRows(false);
            // Allow users to insert (and delete) rows in the protected sheet
            xssfSheet.lockInsertRows(false);
            xssfSheet.lockDeleteRows(false);
            xssfSheet.protectSheet("");

            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            workbook.write(outputStream);
            workbook.close();
            return outputStream.toByteArray();
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    private String fbReadString(Cell cell) {
        if (cell == null) {
            return null;
        }
        String val;
        if (cell.getCellType() == CellType.NUMERIC) {
            val = new java.text.DecimalFormat("0.##########").format(cell.getNumericCellValue());
        } else {
            cell.setCellType(CellType.STRING);
            val = cell.getStringCellValue();
        }
        val = val == null ? null : val.trim();
        return (val == null || val.isEmpty()) ? null : val;
    }

    private Double fbReadDouble(Cell cell) {
        if (cell == null) {
            return 0.0;
        }
        if (cell.getCellType() == CellType.NUMERIC) {
            return cell.getNumericCellValue();
        }
        if (cell.getCellType() == CellType.BLANK) {
            return 0.0;
        }
        cell.setCellType(CellType.STRING);
        String s = cell.getStringCellValue().trim();
        return s.isEmpty() ? 0.0 : Double.parseDouble(s.replace(",", ""));
    }

    public List<FixedBedAndLabCostDTO> readFixedBedAndLabCostExcel(InputStream inputStream, String aopYear) {
        List<FixedBedAndLabCostDTO> resultList = new ArrayList<>();
        try (Workbook workbook = new XSSFWorkbook(inputStream)) {
            Sheet sheet = workbook.getSheetAt(0);
            Iterator<Row> rowIterator = sheet.iterator();
            // Resolve Id/master-id/remarks columns by header name (position differs with/without Status columns)
            int idCol = 15, ccCol = 16, matCol = 17;
            if (rowIterator.hasNext()) {
                Row header = rowIterator.next();
                for (int c = 0; c < header.getLastCellNum(); c++) {
                    String h = fbReadString(header.getCell(c));
                    if (h == null) {
                        continue;
                    }
                    switch (h) {
                        case "Id": idCol = c; break;
                        case "CostCenterMasterId": ccCol = c; break;
                        case "MaterialMasterId": matCol = c; break;
                        default: break;
                    }
                }
            }
            while (rowIterator.hasNext()) {
                Row row = rowIterator.next();
                FixedBedAndLabCostDTO dto = new FixedBedAndLabCostDTO();
                try {
                    dto.setCostCenterDescription(fbReadString(row.getCell(0)));
                    dto.setMaterial(fbReadString(row.getCell(1)));
                    dto.setUom(fbReadString(row.getCell(2)));
                    if (dto.getCostCenterDescription() == null && dto.getMaterial() == null
                            && fbReadString(row.getCell(idCol)) == null) {
                        continue; // blank row
                    }
                    dto.setApr(fbReadDouble(row.getCell(3)));
                    dto.setMay(fbReadDouble(row.getCell(4)));
                    dto.setJun(fbReadDouble(row.getCell(5)));
                    dto.setJul(fbReadDouble(row.getCell(6)));
                    dto.setAug(fbReadDouble(row.getCell(7)));
                    dto.setSep(fbReadDouble(row.getCell(8)));
                    dto.setOct(fbReadDouble(row.getCell(9)));
                    dto.setNov(fbReadDouble(row.getCell(10)));
                    dto.setDec(fbReadDouble(row.getCell(11)));
                    dto.setJan(fbReadDouble(row.getCell(12)));
                    dto.setFeb(fbReadDouble(row.getCell(13)));
                    dto.setMar(fbReadDouble(row.getCell(14)));
                    dto.setId(fbReadString(row.getCell(idCol)));
                    dto.setAopYear(aopYear);

                    // skip CostCenterMasterId and MaterialMasterId. they are derived from CostCenterDescription and Material in save method.
                   // dto.setCostCenterMasterId(fbReadString(row.getCell(ccCol)));
                   // dto.setMaterialMasterId(fbReadString(row.getCell(matCol)));

    
                } catch (Exception e) {
                    dto.setSaveStatus("Failed");
                    dto.setErrorMessage(e.getMessage() != null ? e.getMessage() : "Failed to read row");
                }
                resultList.add(dto);
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to read Fixed Bed and Lab Cost Excel", e);
        }
        return resultList;
    }

    @Override
    @Transactional
    public AOPMessageVM importFixedBedAndLabCostExcel(String aopYear, MultipartFile file) {
        if (file.isEmpty() || file.getOriginalFilename() == null || !file.getOriginalFilename().endsWith(".xlsx")) {
            throw new IllegalArgumentException("Invalid or empty Excel file.");
        }
        try {
            List<FixedBedAndLabCostDTO> data = readFixedBedAndLabCostExcel(file.getInputStream(), aopYear);
            List<FixedBedAndLabCostDTO> failedRecords = new ArrayList<>();

            List<FixedBedAndLabCostDTO> validRecords = new ArrayList<>();
            for (FixedBedAndLabCostDTO dto : data) {
                if ("Failed".equals(dto.getSaveStatus())) {
                    failedRecords.add(dto);
                } else {
                    validRecords.add(dto);
                }
            }
            // Single call so duplicate (CostCenter + Material) validation spans the whole file
            failedRecords.addAll(saveFixedBedAndLabCostData(validRecords, aopYear));

            AOPMessageVM aopMessageVM = new AOPMessageVM();
            if (!failedRecords.isEmpty()) {
                byte[] fileByteArray = createFixedBedAndLabCostExcel(aopYear, true, failedRecords);
                aopMessageVM.setData(Base64.getEncoder().encodeToString(fileByteArray));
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
            throw new RuntimeException("Failed to import Fixed Bed and Lab Cost data", ex);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public byte[] createThroughputNormsExcel(String siteName, String aopYear, boolean isAfterSave, List<ThroughputNormsDTO> dtoList) {
        try {
            if (!isAfterSave) {
                AOPMessageVM result = getThroughputNorms(siteName, aopYear);
                dtoList = (List<ThroughputNormsDTO>) result.getData();
            }
            if (dtoList == null) {
                dtoList = new ArrayList<>();
            }

            // Dynamic month headers: April of start year -> March of end year (e.g. 2026-27)
            int startYear = Integer.parseInt(aopYear.substring(0, 4));
            String[] monthNames = { "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec", "Jan", "Feb", "Mar" };
            List<String> headerNames = new ArrayList<>(Arrays.asList("Unit", "Material Code", "UOM"));
            for (int i = 0; i < 12; i++) {
                int yr = i < 9 ? startYear : startYear + 1;
                headerNames.add(monthNames[i] + "-" + String.format("%02d", yr % 100));
            }
            final int statusCol = 15;
            if (isAfterSave) {
                headerNames.add("Status");
                headerNames.add("Error Description");
            }
            final int idCol = headerNames.size();
            headerNames.addAll(Arrays.asList("Id", "MaterialId", "UnitId", "Remarks"));
            final int hiddenEnd = headerNames.size() - 1;

            Workbook workbook = new XSSFWorkbook();
            Sheet sheet = workbook.createSheet("ThroughputNorms");
            int currentRow = 0;

            CellStyle unlockedStyle = Utility.createBorderedStyle(workbook);
            unlockedStyle.setLocked(false);
            CellStyle lockedStyle = Utility.createBorderedStyle(workbook);
            lockedStyle.setLocked(true);
            CellStyle headerStyle = Utility.createBoldBorderedStyle(workbook);
            headerStyle.setLocked(true);

            Row headerRow = sheet.createRow(currentRow++);
            for (int col = 0; col < headerNames.size(); col++) {
                Cell cell = headerRow.createCell(col);
                cell.setCellValue(headerNames.get(col));
                cell.setCellStyle(headerStyle);
            }

            for (ThroughputNormsDTO dto : dtoList) {
                Row row = sheet.createRow(currentRow++);
                String[] texts = { dto.getUnit(), dto.getMaterialCode(), dto.getUom() };
                for (int c = 0; c < 3; c++) {
                    Cell cell = row.createCell(c);
                    cell.setCellValue(texts[c] != null ? texts[c] : "");
                    cell.setCellStyle(unlockedStyle);
                }

                String[] values = {
                    dto.getApr(), dto.getMay(), dto.getJun(), dto.getJul(), dto.getAug(), dto.getSep(),
                    dto.getOct(), dto.getNov(), dto.getDec(), dto.getJan(), dto.getFeb(), dto.getMar()
                };
                for (int m = 0; m < 12; m++) {
                    Cell cell = row.createCell(3 + m);
                    String v = values[m];
                    if (v == null || v.trim().isEmpty()) {
                        cell.setBlank();
                    } else {
                        try {
                            cell.setCellValue(new java.math.BigDecimal(v.trim()).doubleValue());
                        } catch (NumberFormatException nfe) {
                            cell.setCellValue(v);
                        }
                    }
                    cell.setCellStyle(unlockedStyle);
                }

                if (isAfterSave) {
                    Cell statusCell = row.createCell(statusCol);
                    statusCell.setCellValue(dto.getSaveStatus() != null ? dto.getSaveStatus() : "");
                    statusCell.setCellStyle(Utility.createBorderedStyle(workbook));

                    Cell errCell = row.createCell(statusCol + 1);
                    errCell.setCellValue(dto.getErrorMessage() != null ? dto.getErrorMessage() : "");
                    errCell.setCellStyle(unlockedStyle);
                }

                String[] hidden = {
                    dto.getId(),
                    dto.getMaterialId() != null ? dto.getMaterialId() : dto.getId(),
                    dto.getUnitId(),
                    dto.getRemarks()
                };
                for (int h = 0; h < hidden.length; h++) {
                    Cell cell = row.createCell(idCol + h);
                    cell.setCellValue(hidden[h] != null ? hidden[h] : "");
                    cell.setCellStyle(lockedStyle);
                }
            }

            for (int col = 0; col < idCol; col++) {
                if (!(isAfterSave && col == statusCol)) {
                    sheet.setDefaultColumnStyle(col, unlockedStyle);
                }
            }
            for (int col = 0; col < headerNames.size(); col++) {
                if (col < idCol || col > hiddenEnd) {
                    sheet.autoSizeColumn(col);
                }
            }
            for (int col = idCol; col <= hiddenEnd; col++) {
                sheet.setColumnHidden(col, true);
            }
            org.apache.poi.xssf.usermodel.XSSFSheet xssfSheet = (org.apache.poi.xssf.usermodel.XSSFSheet) sheet;
            xssfSheet.lockFormatColumns(true);
            xssfSheet.lockFormatRows(false);
            xssfSheet.lockInsertRows(false);
            xssfSheet.lockDeleteRows(false);
            xssfSheet.protectSheet("");

            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            workbook.write(outputStream);
            workbook.close();
            return outputStream.toByteArray();
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    private String tnReadMonthValue(Cell cell) {
        if (cell == null || cell.getCellType() == CellType.BLANK) {
            return null;
        }
        if (cell.getCellType() == CellType.NUMERIC) {
            return java.math.BigDecimal.valueOf(cell.getNumericCellValue()).toPlainString();
        }
        String s = fbReadString(cell);
        if (s == null) {
            return null;
        }
        String cleaned = s.replace(",", "");
        new java.math.BigDecimal(cleaned); // validate numeric
        return cleaned;
    }

    public List<ThroughputNormsDTO> readThroughputNormsExcel(InputStream inputStream) {
        List<ThroughputNormsDTO> resultList = new ArrayList<>();
        try (Workbook workbook = new XSSFWorkbook(inputStream)) {
            Sheet sheet = workbook.getSheetAt(0);
            Iterator<Row> rowIterator = sheet.iterator();
            int idCol = 15, materialIdCol = 16, unitIdCol = 17, remarksCol = 18;
            if (rowIterator.hasNext()) {
                Row header = rowIterator.next();
                for (int c = 0; c < header.getLastCellNum(); c++) {
                    String h = fbReadString(header.getCell(c));
                    if (h == null) {
                        continue;
                    }
                    switch (h) {
                        case "Id": idCol = c; break;
                        case "MaterialId": materialIdCol = c; break;
                        case "UnitId": unitIdCol = c; break;
                        case "Remarks": remarksCol = c; break;
                        default: break;
                    }
                }
            }
            while (rowIterator.hasNext()) {
                Row row = rowIterator.next();
                ThroughputNormsDTO dto = new ThroughputNormsDTO();
                try {
                    dto.setUnit(fbReadString(row.getCell(0)));
                    dto.setMaterialCode(fbReadString(row.getCell(1)));
                    dto.setUom(fbReadString(row.getCell(2)));
                    dto.setId(fbReadString(row.getCell(idCol)));
                    // skip MaterialId and UnitId. they are derived from MaterialCode and Unit in save method.
                   // dto.setMaterialId(fbReadString(row.getCell(materialIdCol)));
                   // dto.setUnitId(fbReadString(row.getCell(unitIdCol)));
                    dto.setRemarks(fbReadString(row.getCell(remarksCol)));
                    if (dto.getUnit() == null && dto.getMaterialCode() == null && dto.getId() == null
                            && dto.getMaterialId() == null && dto.getUnitId() == null) {
                        continue; // blank row
                    }
                    dto.setApr(tnReadMonthValue(row.getCell(3)));
                    dto.setMay(tnReadMonthValue(row.getCell(4)));
                    dto.setJun(tnReadMonthValue(row.getCell(5)));
                    dto.setJul(tnReadMonthValue(row.getCell(6)));
                    dto.setAug(tnReadMonthValue(row.getCell(7)));
                    dto.setSep(tnReadMonthValue(row.getCell(8)));
                    dto.setOct(tnReadMonthValue(row.getCell(9)));
                    dto.setNov(tnReadMonthValue(row.getCell(10)));
                    dto.setDec(tnReadMonthValue(row.getCell(11)));
                    dto.setJan(tnReadMonthValue(row.getCell(12)));
                    dto.setFeb(tnReadMonthValue(row.getCell(13)));
                    dto.setMar(tnReadMonthValue(row.getCell(14)));
                } catch (Exception e) {
                    dto.setSaveStatus("Failed");
                    dto.setErrorMessage(e.getMessage() != null ? e.getMessage() : "Failed to read row");
                }
                resultList.add(dto);
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to read Throughput Norms Excel", e);
        }
        return resultList;
    }

    @Override
    @Transactional
    public AOPMessageVM importThroughputNormsExcel(String aopYear, String siteId, String siteName, MultipartFile file) {
        if (file.isEmpty() || file.getOriginalFilename() == null || !file.getOriginalFilename().endsWith(".xlsx")) {
            throw new IllegalArgumentException("Invalid or empty Excel file.");
        }
        try {
            List<ThroughputNormsDTO> data = readThroughputNormsExcel(file.getInputStream());
            List<ThroughputNormsDTO> failedRecords = new ArrayList<>();
            List<ThroughputNormsDTO> validRecords = new ArrayList<>();

            for (ThroughputNormsDTO dto : data) {
                if ("Failed".equals(dto.getSaveStatus())) {
                    failedRecords.add(dto);
                    continue;
                }
                boolean hasUnit = dto.getUnitId() != null || dto.getUnit() != null;
                boolean hasMaterial = dto.getMaterialId() != null || dto.getId() != null || dto.getMaterialCode() != null;
                if (!hasUnit || !hasMaterial) {
                    dto.setSaveStatus("Failed");
                    dto.setErrorMessage("Missing Unit or Material Code.");
                    failedRecords.add(dto);
                    continue;
                }
                validRecords.add(dto);
            }
            // Single call so duplicate (unit + material) rows within the file are detected
            if (!validRecords.isEmpty()) {
                failedRecords.addAll(saveThroughputNorms(validRecords, aopYear, siteId, siteName));
            }

            AOPMessageVM aopMessageVM = new AOPMessageVM();
            if (!failedRecords.isEmpty()) {
                byte[] fileByteArray = createThroughputNormsExcel(null, aopYear, true, failedRecords);
                aopMessageVM.setData(Base64.getEncoder().encodeToString(fileByteArray));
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
            throw new RuntimeException("Failed to import Throughput Norms data", ex);
        }
    }

    @Override
    public AOPMessageVM getLabCostData(String aopYear) {
        try {
            String sql = "EXEC dbo.SP_GetLabCostData @AopYear = ?";

            List<LabCostDTO> data = jdbcTemplate.query(sql, (rs, rowNum) -> {
                String id = rs.getString("Id");
                String costCenterMasterId = rs.getString("CostCenterMasterId");

                return LabCostDTO.builder()
                    .id(id != null ? id : costCenterMasterId)
                    .costCenterMasterId(costCenterMasterId)
                    .costCenterDescription(rs.getString("CostCenterDescription"))
                    .aopYear(aopYear)
                    .apr(rs.getObject("Apr") != null ? rs.getDouble("Apr") : 0.0)
                    .may(rs.getObject("May") != null ? rs.getDouble("May") : 0.0)
                    .jun(rs.getObject("Jun") != null ? rs.getDouble("Jun") : 0.0)
                    .jul(rs.getObject("Jul") != null ? rs.getDouble("Jul") : 0.0)
                    .aug(rs.getObject("Aug") != null ? rs.getDouble("Aug") : 0.0)
                    .sep(rs.getObject("Sep") != null ? rs.getDouble("Sep") : 0.0)
                    .oct(rs.getObject("Oct") != null ? rs.getDouble("Oct") : 0.0)
                    .nov(rs.getObject("Nov") != null ? rs.getDouble("Nov") : 0.0)
                    .dec(rs.getObject("Dec") != null ? rs.getDouble("Dec") : 0.0)
                    .jan(rs.getObject("Jan") != null ? rs.getDouble("Jan") : 0.0)
                    .feb(rs.getObject("Feb") != null ? rs.getDouble("Feb") : 0.0)
                    .mar(rs.getObject("Mar") != null ? rs.getDouble("Mar") : 0.0)
                    .remarks(rs.getString("Remarks"))
                    .build();
            }, aopYear);

            AOPMessageVM response = new AOPMessageVM();
            response.setCode(200);
            response.setData(data);
            response.setMessage("Data fetched successfully");
            return response;
        } catch (Exception e) {
            throw new RuntimeException("Failed to fetch Lab Cost data", e);
        }
    }

    @Override
    @Transactional
    public List<LabCostDTO> saveLabCostData(List<LabCostDTO> dtos, String aopYear) {
        String updatedBy = Utility.getUserName();
        List<LabCostDTO> failedRecords = new ArrayList<>();
        Set<String> processedCostCenterMasterIds = new HashSet<>();

        for (LabCostDTO dto : dtos) {
            try {
                String costCenterMasterId = dto.getCostCenterMasterId() != null && !dto.getCostCenterMasterId().isEmpty() && !dto.getCostCenterMasterId().startsWith("new_row_")
                    ? dto.getCostCenterMasterId()
                    : null;
                String year = (aopYear != null && !aopYear.isEmpty()) ? aopYear : dto.getAopYear();

                if (year == null) {
                    continue;
                }

                // If costCenterMasterId is missing, look up by description
                if (costCenterMasterId == null || costCenterMasterId.isEmpty()) {
                    String desc = dto.getCostCenterDescription();
                    if (desc != null && !desc.isEmpty()) {
                        List<String> existingIds = jdbcTemplate.queryForList(
                            "SELECT TOP 1 CAST(Id AS VARCHAR(50)) FROM dbo.FBSCCostCenterMaster WHERE CostCenterDescription = ? OR CostCenter = ?",
                            String.class, desc, desc
                        );
                        if (!existingIds.isEmpty()) {
                            costCenterMasterId = existingIds.get(0);
                        }
                        else {
                            dto.setSaveStatus("Failed");
                            dto.setErrorMessage("Invalid Cost Center Description.");
                            failedRecords.add(dto);
                            continue;
                        }
                    }
                }

                if (costCenterMasterId == null || costCenterMasterId.isEmpty()) {
                    dto.setSaveStatus("Failed");
                    dto.setErrorMessage("Cost Center Description is required.");
                    failedRecords.add(dto);
                    continue;
                }

                // costCenterMasterId must be unique within the request; skip duplicates
                if (!validateUniqueLabCostCenterMasterId(dto, costCenterMasterId, processedCostCenterMasterIds, failedRecords)) {
                    continue;
                }

                String id = dto.getId();
                boolean isExistingId = (id != null && !id.trim().isEmpty()
                    && !id.startsWith("new_row_") && !id.contains("_"));

                // Condition 1: If existing Id is provided, update the record by Id directly
                if (isExistingId) {
                    String checkByIdSql = "SELECT COUNT(1) FROM dbo.LabCostTransaction WHERE Id = ?";
                    int countById = jdbcTemplate.queryForObject(checkByIdSql, Integer.class, id);

                    if (countById > 0) {
                        String updateSql = "UPDATE dbo.LabCostTransaction " +
                                           "SET CostCenterMasterId = ?, Apr = ?, May = ?, Jun = ?, Jul = ?, Aug = ?, Sep = ?, Oct = ?, Nov = ?, Dec = ?, Jan = ?, Feb = ?, Mar = ?, " +
                                           "Remarks = ?, UpdatedAt = GETDATE(), UpdatedBy = ? " +
                                           "WHERE Id = ?";
                        jdbcTemplate.update(updateSql,
                            costCenterMasterId,
                            dto.getApr(), dto.getMay(), dto.getJun(), dto.getJul(),
                            dto.getAug(), dto.getSep(), dto.getOct(), dto.getNov(),
                            dto.getDec(), dto.getJan(), dto.getFeb(), dto.getMar(),
                            dto.getRemarks(), updatedBy,
                            id);
                        continue;
                    }
                }

                // Condition 2: Fallback / New record check by (CostCenterMasterId + AopYear)
                String checkSql = "SELECT COUNT(1) FROM dbo.LabCostTransaction " +
                                  "WHERE CostCenterMasterId = ? AND AopYear = ?";
                int count = jdbcTemplate.queryForObject(checkSql, Integer.class, costCenterMasterId, year);

                if (count > 0) {
                    String updateSql = "UPDATE dbo.LabCostTransaction " +
                                       "SET Apr = ?, May = ?, Jun = ?, Jul = ?, Aug = ?, Sep = ?, Oct = ?, Nov = ?, Dec = ?, Jan = ?, Feb = ?, Mar = ?, " +
                                       "Remarks = ?, UpdatedAt = GETDATE(), UpdatedBy = ? " +
                                       "WHERE CostCenterMasterId = ? AND AopYear = ?";
                    jdbcTemplate.update(updateSql,
                        dto.getApr(), dto.getMay(), dto.getJun(), dto.getJul(),
                        dto.getAug(), dto.getSep(), dto.getOct(), dto.getNov(),
                        dto.getDec(), dto.getJan(), dto.getFeb(), dto.getMar(),
                        dto.getRemarks(), updatedBy,
                        costCenterMasterId, year);
                } else {
                    String insertSql = "INSERT INTO dbo.LabCostTransaction " +
                                       "(Id, CostCenterMasterId, AopYear, Apr, May, Jun, Jul, Aug, Sep, Oct, Nov, Dec, Jan, Feb, Mar, " +
                                       "Remarks, CreatedAt, CreatedBy) " +
                                       "VALUES (NEWID(), ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, GETDATE(), ?)";
                    jdbcTemplate.update(insertSql,
                        costCenterMasterId, year,
                        dto.getApr(), dto.getMay(), dto.getJun(), dto.getJul(),
                        dto.getAug(), dto.getSep(), dto.getOct(), dto.getNov(),
                        dto.getDec(), dto.getJan(), dto.getFeb(), dto.getMar(),
                        dto.getRemarks(), updatedBy);
                }
            } catch (Exception e) {
                dto.setSaveStatus("Failed");
                dto.setErrorMessage(e.getMessage());
                failedRecords.add(dto);
            }
        }
        return failedRecords;
    }

    /**
     * Validates that the costCenterMasterId has not already been processed in the current request.
     * If it is a duplicate, the dto is marked as failed and added to failedRecords.
     *
     * @return true if the id is unique (and is now registered), false if it is a duplicate
     */
    private boolean validateUniqueLabCostCenterMasterId(LabCostDTO dto, String costCenterMasterId,
            Set<String> processedIds, List<LabCostDTO> failedRecords) {
        String key = costCenterMasterId.trim().toLowerCase();
        if (!processedIds.add(key)) {
            dto.setSaveStatus("Failed");
            dto.setErrorMessage("Duplicate Cost Center Master Id: " + costCenterMasterId);
            failedRecords.add(dto);
            return false;
        }
        return true;
    }

    @Override
    @SuppressWarnings("unchecked")
    public byte[] createLabCostExcel(String aopYear, boolean isAfterSave, List<LabCostDTO> dtoList) {
        try {
            if (!isAfterSave) {
                AOPMessageVM result = getLabCostData(aopYear);
                dtoList = (List<LabCostDTO>) result.getData();
            }
            if (dtoList == null) {
                dtoList = new ArrayList<>();
            }

            // Dynamic month headers: April of start year -> March of end year (e.g. 2026-27)
            int startYear = Integer.parseInt(aopYear.substring(0, 4));
            String[] monthNames = { "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec", "Jan", "Feb", "Mar" };
            List<String> headerNames = new ArrayList<>(Arrays.asList("Cost Center Description"));
            for (int i = 0; i < 12; i++) {
                int yr = i < 9 ? startYear : startYear + 1;
                headerNames.add(monthNames[i] + "-" + String.format("%02d", yr % 100));
            }
            final int statusCol = 13;
            if (isAfterSave) {
                headerNames.add("Status");
                headerNames.add("Error Description");
            }
            final int idCol = headerNames.size();
            headerNames.addAll(Arrays.asList("Id", "CostCenterMasterId", "Remarks"));
            final int hiddenEnd = headerNames.size() - 1;

            Workbook workbook = new XSSFWorkbook();
            Sheet sheet = workbook.createSheet("LabCost");
            int currentRow = 0;

            CellStyle unlockedStyle = Utility.createBorderedStyle(workbook);
            unlockedStyle.setLocked(false);
            CellStyle lockedStyle = Utility.createBorderedStyle(workbook);
            lockedStyle.setLocked(true);
            CellStyle headerStyle = Utility.createBoldBorderedStyle(workbook);
            headerStyle.setLocked(true);

            Row headerRow = sheet.createRow(currentRow++);
            for (int col = 0; col < headerNames.size(); col++) {
                Cell cell = headerRow.createCell(col);
                cell.setCellValue(headerNames.get(col));
                cell.setCellStyle(headerStyle);
            }

            for (LabCostDTO dto : dtoList) {
                Row row = sheet.createRow(currentRow++);
                Cell descCell = row.createCell(0);
                descCell.setCellValue(dto.getCostCenterDescription() != null ? dto.getCostCenterDescription() : "");
                descCell.setCellStyle(unlockedStyle);

                Double[] values = {
                    dto.getApr(), dto.getMay(), dto.getJun(), dto.getJul(), dto.getAug(), dto.getSep(),
                    dto.getOct(), dto.getNov(), dto.getDec(), dto.getJan(), dto.getFeb(), dto.getMar()
                };
                for (int m = 0; m < 12; m++) {
                    Cell cell = row.createCell(1 + m);
                    cell.setCellValue(values[m] != null ? values[m] : 0.0);
                    cell.setCellStyle(unlockedStyle);
                }

                if (isAfterSave) {
                    Cell statusCell = row.createCell(statusCol);
                    statusCell.setCellValue(dto.getSaveStatus() != null ? dto.getSaveStatus() : "");
                    statusCell.setCellStyle(Utility.createBorderedStyle(workbook));

                    Cell errCell = row.createCell(statusCol + 1);
                    errCell.setCellValue(dto.getErrorMessage() != null ? dto.getErrorMessage() : "");
                    errCell.setCellStyle(unlockedStyle);
                }

                String[] hidden = { dto.getId(), dto.getCostCenterMasterId(), dto.getRemarks() };
                for (int h = 0; h < hidden.length; h++) {
                    Cell cell = row.createCell(idCol + h);
                    cell.setCellValue(hidden[h] != null ? hidden[h] : "");
                    cell.setCellStyle(lockedStyle);
                }
            }

            for (int col = 0; col < idCol; col++) {
                if (!(isAfterSave && col == statusCol)) {
                    sheet.setDefaultColumnStyle(col, unlockedStyle);
                }
            }
            for (int col = 0; col < headerNames.size(); col++) {
                if (col < idCol || col > hiddenEnd) {
                    sheet.autoSizeColumn(col);
                }
            }
            for (int col = idCol; col <= hiddenEnd; col++) {
                sheet.setColumnHidden(col, true);
            }
            org.apache.poi.xssf.usermodel.XSSFSheet xssfSheet = (org.apache.poi.xssf.usermodel.XSSFSheet) sheet;
            xssfSheet.lockFormatColumns(true);
            xssfSheet.lockFormatRows(false);
            xssfSheet.lockInsertRows(false);
            xssfSheet.lockDeleteRows(false);
            xssfSheet.protectSheet("");

            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            workbook.write(outputStream);
            workbook.close();
            return outputStream.toByteArray();
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public List<LabCostDTO> readLabCostExcel(InputStream inputStream, String aopYear) {
        List<LabCostDTO> resultList = new ArrayList<>();
        try (Workbook workbook = new XSSFWorkbook(inputStream)) {
            Sheet sheet = workbook.getSheetAt(0);
            Iterator<Row> rowIterator = sheet.iterator();
            // Resolve hidden columns by header name (position differs with/without Status columns)
            int idCol = 13, ccCol = 14, remarksCol = 15;
            if (rowIterator.hasNext()) {
                Row header = rowIterator.next();
                for (int c = 0; c < header.getLastCellNum(); c++) {
                    String h = fbReadString(header.getCell(c));
                    if (h == null) {
                        continue;
                    }
                    switch (h) {
                        case "Id": idCol = c; break;
                        case "CostCenterMasterId": ccCol = c; break;
                        case "Remarks": remarksCol = c; break;
                        default: break;
                    }
                }
            }
            while (rowIterator.hasNext()) {
                Row row = rowIterator.next();
                LabCostDTO dto = new LabCostDTO();
                try {
                    dto.setCostCenterDescription(fbReadString(row.getCell(0)));
                    if (dto.getCostCenterDescription() == null && fbReadString(row.getCell(idCol)) == null
                            && fbReadString(row.getCell(ccCol)) == null) {
                        continue; // blank row
                    }
                    dto.setApr(fbReadDouble(row.getCell(1)));
                    dto.setMay(fbReadDouble(row.getCell(2)));
                    dto.setJun(fbReadDouble(row.getCell(3)));
                    dto.setJul(fbReadDouble(row.getCell(4)));
                    dto.setAug(fbReadDouble(row.getCell(5)));
                    dto.setSep(fbReadDouble(row.getCell(6)));
                    dto.setOct(fbReadDouble(row.getCell(7)));
                    dto.setNov(fbReadDouble(row.getCell(8)));
                    dto.setDec(fbReadDouble(row.getCell(9)));
                    dto.setJan(fbReadDouble(row.getCell(10)));
                    dto.setFeb(fbReadDouble(row.getCell(11)));
                    dto.setMar(fbReadDouble(row.getCell(12)));
                    dto.setId(fbReadString(row.getCell(idCol)));
                  //  dto.setCostCenterMasterId(fbReadString(row.getCell(ccCol)));
                    dto.setRemarks(fbReadString(row.getCell(remarksCol)));
                    dto.setAopYear(aopYear);
                } catch (Exception e) {
                    dto.setSaveStatus("Failed");
                    dto.setErrorMessage(e.getMessage() != null ? e.getMessage() : "Failed to read row");
                }
                resultList.add(dto);
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to read Lab Cost Excel", e);
        }
        return resultList;
    }

    @Override
    @Transactional
    public AOPMessageVM importLabCostExcel(String aopYear, MultipartFile file) {
        if (file.isEmpty() || file.getOriginalFilename() == null || !file.getOriginalFilename().endsWith(".xlsx")) {
            throw new IllegalArgumentException("Invalid or empty Excel file.");
        }
        try {
            List<LabCostDTO> data = readLabCostExcel(file.getInputStream(), aopYear);
            List<LabCostDTO> failedRecords = new ArrayList<>();

            List<LabCostDTO> validRecords = new ArrayList<>();
            for (LabCostDTO dto : data) {
                if ("Failed".equals(dto.getSaveStatus())) {
                    failedRecords.add(dto);
                } else {
                    validRecords.add(dto);
                }
            }
            failedRecords.addAll(saveLabCostData(validRecords, aopYear));

            AOPMessageVM aopMessageVM = new AOPMessageVM();
            if (!failedRecords.isEmpty()) {
                byte[] fileByteArray = createLabCostExcel(aopYear, true, failedRecords);
                aopMessageVM.setData(Base64.getEncoder().encodeToString(fileByteArray));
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
            throw new RuntimeException("Failed to import Lab Cost data", ex);
        }
    }

    @Override
    public AOPMessageVM getLabCostCostCenterDropdown() {
        try {
            String sql = "EXEC dbo.Sp_GetLabCostCenterDropdown";

            List<Map<String, Object>> data = jdbcTemplate.queryForList(sql);

            AOPMessageVM response = new AOPMessageVM();
            response.setCode(200);
            response.setData(data);
            response.setMessage("Lab Cost Cost Center dropdown fetched successfully");
            return response;
        } catch (Exception e) {
            throw new RuntimeException("Failed to fetch Lab Cost Cost Center dropdown data", e);
        }
    }

    @Override
    public AOPMessageVM getLabCostMaterialDropdown() {
        try {
            String sql = "EXEC dbo.Sp_GetLabCostMaterialDropdown";

            List<Map<String, Object>> data = jdbcTemplate.queryForList(sql);

            AOPMessageVM response = new AOPMessageVM();
            response.setCode(200);
            response.setData(data);
            response.setMessage("Lab Cost Material dropdown fetched successfully");
            return response;
        } catch (Exception e) {
            throw new RuntimeException("Failed to fetch Lab Cost Material dropdown data", e);
        }
    }

    @Override
    @Transactional
    public AOPMessageVM deleteLabCost(String masterId, String aopYear) {
        try {
            String sql = "DELETE FROM dbo.LabCostTransaction WHERE (Id = ? OR CostCenterMasterId = ?) AND AopYear = ?";
            int rowsAffected = jdbcTemplate.update(sql, masterId, masterId, aopYear);

            AOPMessageVM response = new AOPMessageVM();
            response.setCode(200);
            response.setMessage(rowsAffected > 0 ? "Record deleted successfully" : "Record not found to delete");
            return response;
        } catch (Exception e) {
            throw new RuntimeException("Failed to delete Lab Cost transaction", e);
        }
    }
}
