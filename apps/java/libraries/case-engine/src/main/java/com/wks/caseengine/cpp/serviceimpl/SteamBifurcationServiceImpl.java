package com.wks.caseengine.cpp.serviceimpl;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wks.caseengine.cpp.dto.SteamBifurcationDTO;
import com.wks.caseengine.cpp.service.SteamBifurcationService;
import com.wks.caseengine.cpp.utility.ExcelStyles;
import com.wks.caseengine.message.vm.AOPMessageVM;

@Service
public class SteamBifurcationServiceImpl implements SteamBifurcationService {

    private static final Logger logger = LoggerFactory.getLogger(SteamBifurcationServiceImpl.class);

    @Autowired
    private JdbcTemplate jdbcTemplate;

    // ── GET ───────────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public AOPMessageVM getSteamBifurcation(List<UUID> plantIds, String aopYear) {
        logger.info("[SteamBifurcation] GET - plantIds: {}, aopYear: {}", plantIds, aopYear);
        AOPMessageVM vm = new AOPMessageVM();

        try {
            if (plantIds == null || plantIds.isEmpty()) {
                vm.setCode(400);
                vm.setMessage("plantIds cannot be null or empty");
                vm.setData(new ArrayList<>());
                return vm;
            }

            if (aopYear == null || aopYear.isEmpty()) {
                vm.setCode(400);
                vm.setMessage("aopYear cannot be null or empty");
                vm.setData(new ArrayList<>());
                return vm;
            }

            String plantIdsCsv = plantIds.stream()
                    .map(UUID::toString)
                    .collect(Collectors.joining(","));

            logger.info("Executing stored procedure dbo.CPP_GetSteamBifurcation for plantIds: {}, aopYear: {}",
                    plantIdsCsv, aopYear);

            String sql = "EXEC dbo.CPP_GetSteamBifurcation @CPPPlantIds = ?, @FinancialYear = ?";

            List<SteamBifurcationDTO> dtoList = jdbcTemplate.query(sql,
                    (rs, rowNum) -> mapRowToDto(rs),
                    plantIdsCsv, aopYear);

            logger.info("[SteamBifurcation] GET - SP returned {} records", dtoList.size());

            vm.setCode(200);
            vm.setMessage("Success");
            vm.setData(dtoList);

        } catch (Exception e) {
            logger.error("[SteamBifurcation] GET error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Error: " + e.getMessage());
            vm.setData(new ArrayList<>());
        }

        return vm;
    }

    // ── EXPORT ────────────────────────────────────────────────────────────────

    @Override
    public byte[] exportSteamBifurcation(List<UUID> plantIds, String aopYear) throws IOException {
        logger.info("[SteamBifurcation] EXPORT - plantIds: {}, aopYear: {}", plantIds, aopYear);

        try {
            AOPMessageVM result = getSteamBifurcation(plantIds, aopYear);

            List<SteamBifurcationDTO> dtoList = new ArrayList<>();
            if (result.getData() instanceof List) {
                @SuppressWarnings("unchecked")
                List<SteamBifurcationDTO> data = (List<SteamBifurcationDTO>) result.getData();
                dtoList = data;
            }

            if (dtoList == null || dtoList.isEmpty()) {
                logger.warn("[SteamBifurcation] EXPORT - no data found");
                dtoList = new ArrayList<>();
            }

            return generateExcel(dtoList, aopYear);

        } catch (IOException e) {
            logger.error("[SteamBifurcation] EXPORT IOException: {}", e.getMessage(), e);
            throw e;
        } catch (Exception e) {
            logger.error("[SteamBifurcation] EXPORT error: {}", e.getMessage(), e);
            throw new IOException("Failed to export Steam Bifurcation: " + e.getMessage(), e);
        }
    }

    // ── Mapping ───────────────────────────────────────────────────────────────
    // SP returns: id, cppPlantId, cppPlantName, cppPlantDisplayName, plantCode,
    //   assetId, assetName, assetType, steamType,
    //   linkedPowerAssetId, linkedPowerAssetName, linkedPowerAssetCode,
    //   {Mon}_FreeSteamMT, {Mon}_FiredSteamMT, {Mon}_TotalGenerationMT  (Apr..Mar)

    private SteamBifurcationDTO mapRowToDto(ResultSet rs) throws java.sql.SQLException {
        SteamBifurcationDTO dto = new SteamBifurcationDTO();

        long id = rs.getLong("id");
        dto.setId(rs.wasNull() ? null : id);
        dto.setCppPlantId(toUUIDObj(rs.getString("cppPlantId")));
        dto.setCppPlantName(rs.getString("cppPlantName"));
        dto.setCppPlantDisplayName(rs.getString("cppPlantDisplayName"));
        dto.setPlantCode(rs.getString("plantCode"));
        dto.setAssetId(toUUIDObj(rs.getString("assetId")));
        dto.setAssetName(rs.getString("assetName"));
        dto.setAssetType(rs.getString("assetType"));
        dto.setSteamType(rs.getString("steamType"));
        dto.setLinkedPowerAssetId(toUUIDObj(rs.getString("linkedPowerAssetId")));
        dto.setLinkedPowerAssetName(rs.getString("linkedPowerAssetName"));
        dto.setLinkedPowerAssetCode(rs.getString("linkedPowerAssetCode"));

        // April
        dto.setAprFreeSteamMT(getBigDecimalOrNull(rs, "Apr_FreeSteamMT"));
        dto.setAprFiredSteamMT(getBigDecimalOrNull(rs, "Apr_FiredSteamMT"));
        dto.setAprTotalGenerationMT(getBigDecimalOrNull(rs, "Apr_TotalGenerationMT"));

        // May
        dto.setMayFreeSteamMT(getBigDecimalOrNull(rs, "May_FreeSteamMT"));
        dto.setMayFiredSteamMT(getBigDecimalOrNull(rs, "May_FiredSteamMT"));
        dto.setMayTotalGenerationMT(getBigDecimalOrNull(rs, "May_TotalGenerationMT"));

        // June
        dto.setJunFreeSteamMT(getBigDecimalOrNull(rs, "Jun_FreeSteamMT"));
        dto.setJunFiredSteamMT(getBigDecimalOrNull(rs, "Jun_FiredSteamMT"));
        dto.setJunTotalGenerationMT(getBigDecimalOrNull(rs, "Jun_TotalGenerationMT"));

        // July
        dto.setJulFreeSteamMT(getBigDecimalOrNull(rs, "Jul_FreeSteamMT"));
        dto.setJulFiredSteamMT(getBigDecimalOrNull(rs, "Jul_FiredSteamMT"));
        dto.setJulTotalGenerationMT(getBigDecimalOrNull(rs, "Jul_TotalGenerationMT"));

        // August
        dto.setAugFreeSteamMT(getBigDecimalOrNull(rs, "Aug_FreeSteamMT"));
        dto.setAugFiredSteamMT(getBigDecimalOrNull(rs, "Aug_FiredSteamMT"));
        dto.setAugTotalGenerationMT(getBigDecimalOrNull(rs, "Aug_TotalGenerationMT"));

        // September
        dto.setSepFreeSteamMT(getBigDecimalOrNull(rs, "Sep_FreeSteamMT"));
        dto.setSepFiredSteamMT(getBigDecimalOrNull(rs, "Sep_FiredSteamMT"));
        dto.setSepTotalGenerationMT(getBigDecimalOrNull(rs, "Sep_TotalGenerationMT"));

        // October
        dto.setOctFreeSteamMT(getBigDecimalOrNull(rs, "Oct_FreeSteamMT"));
        dto.setOctFiredSteamMT(getBigDecimalOrNull(rs, "Oct_FiredSteamMT"));
        dto.setOctTotalGenerationMT(getBigDecimalOrNull(rs, "Oct_TotalGenerationMT"));

        // November
        dto.setNovFreeSteamMT(getBigDecimalOrNull(rs, "Nov_FreeSteamMT"));
        dto.setNovFiredSteamMT(getBigDecimalOrNull(rs, "Nov_FiredSteamMT"));
        dto.setNovTotalGenerationMT(getBigDecimalOrNull(rs, "Nov_TotalGenerationMT"));

        // December
        dto.setDecFreeSteamMT(getBigDecimalOrNull(rs, "Dec_FreeSteamMT"));
        dto.setDecFiredSteamMT(getBigDecimalOrNull(rs, "Dec_FiredSteamMT"));
        dto.setDecTotalGenerationMT(getBigDecimalOrNull(rs, "Dec_TotalGenerationMT"));

        // January
        dto.setJanFreeSteamMT(getBigDecimalOrNull(rs, "Jan_FreeSteamMT"));
        dto.setJanFiredSteamMT(getBigDecimalOrNull(rs, "Jan_FiredSteamMT"));
        dto.setJanTotalGenerationMT(getBigDecimalOrNull(rs, "Jan_TotalGenerationMT"));

        // February
        dto.setFebFreeSteamMT(getBigDecimalOrNull(rs, "Feb_FreeSteamMT"));
        dto.setFebFiredSteamMT(getBigDecimalOrNull(rs, "Feb_FiredSteamMT"));
        dto.setFebTotalGenerationMT(getBigDecimalOrNull(rs, "Feb_TotalGenerationMT"));

        // March
        dto.setMarFreeSteamMT(getBigDecimalOrNull(rs, "Mar_FreeSteamMT"));
        dto.setMarFiredSteamMT(getBigDecimalOrNull(rs, "Mar_FiredSteamMT"));
        dto.setMarTotalGenerationMT(getBigDecimalOrNull(rs, "Mar_TotalGenerationMT"));

        return dto;
    }

    private UUID toUUIDObj(String value) {
        if (value == null || value.isEmpty()) return null;
        try {
            return UUID.fromString(value);
        } catch (Exception e) {
            return null;
        }
    }

    private BigDecimal getBigDecimalOrNull(ResultSet rs, String columnLabel) throws java.sql.SQLException {
        return rs.getBigDecimal(columnLabel);
    }

    // ── Excel Generation ──────────────────────────────────────────────────────

    private byte[] generateExcel(List<SteamBifurcationDTO> dtoList, String aopYear) throws IOException {
        Workbook workbook = new XSSFWorkbook();
        Sheet sheet = workbook.createSheet("Steam Bifurcation");

        CellStyle headerStyle = ExcelStyles.createHeaderStyle(workbook);
        CellStyle subHeaderStyle = ExcelStyles.createHeaderStyle(workbook);
        CellStyle dataStyle = ExcelStyles.createDataStyle(workbook);
        // Styles are workbook-scoped: created once here and reused for every
        // numeric cell. Integers use "#,##0" (no decimal separator) and decimals
        // use "#,##0.################" (full precision, no rounding) so values
        // like 37800 render as "37,800" instead of "37,800.".
        CellStyle numberIntStyle = ExcelStyles.createNumericStyle(workbook, "#,##0");
        CellStyle numberDecStyle = ExcelStyles.createNumericStyle(workbook, "#,##0.################");

        String startYearSuffix = aopYear.length() >= 4 ? aopYear.substring(2, 4) : "";
        String endYearSuffix = aopYear.length() >= 7 ? aopYear.substring(5, 7) : "";

        // Month labels in fiscal-year order
        String[] monthLabels = {
            "Apr-" + startYearSuffix, "May-" + startYearSuffix, "Jun-" + startYearSuffix,
            "Jul-" + startYearSuffix, "Aug-" + startYearSuffix, "Sep-" + startYearSuffix,
            "Oct-" + startYearSuffix, "Nov-" + startYearSuffix, "Dec-" + startYearSuffix,
            "Jan-" + endYearSuffix, "Feb-" + endYearSuffix, "Mar-" + endYearSuffix
        };

        // Sub-column labels for each month
        String[] subCols = {"Free Steam", "Fired Steam", "Total Generation"};

        String[] baseHeaders = {
            "CPP Plant", "Plant Code", "Steam Asset", "Asset Type", "Steam Type"
        };
        int baseCount = baseHeaders.length;

        // ── Row 0: top headers (base cols + month group headers) ──
        Row headerRow1 = sheet.createRow(0);
        int col = 0;
        for (String header : baseHeaders) {
            Cell cell = headerRow1.createCell(col);
            cell.setCellValue(header);
            cell.setCellStyle(headerStyle);
            col++;
        }
        for (String month : monthLabels) {
            Cell cell = headerRow1.createCell(col);
            cell.setCellValue(month);
            cell.setCellStyle(headerStyle);
            // Span 3 sub-columns via merge
            sheet.addMergedRegion(new CellRangeAddress(0, 0, col, col + 2));
            col += 3;
        }

        // ── Row 1: sub-column headers ──
        Row headerRow2 = sheet.createRow(1);
        col = 0;
        for (int i = 0; i < baseCount; i++) {
            // Merge rows 0-1 for base columns (already set in row 0)
            sheet.addMergedRegion(new CellRangeAddress(0, 1, col, col));
            Cell cell = headerRow2.createCell(col);
            cell.setCellStyle(subHeaderStyle);
            col++;
        }
        for (int m = 0; m < monthLabels.length; m++) {
            for (String sub : subCols) {
                Cell cell = headerRow2.createCell(col);
                cell.setCellValue(sub);
                cell.setCellStyle(subHeaderStyle);
                col++;
            }
        }

        int totalColumns = col;

        // ── Data rows (starting at row 2) ──
        int rowNum = 2;
        for (SteamBifurcationDTO dto : dtoList) {
            Row row = sheet.createRow(rowNum++);
            col = 0;

            setStringCell(row.createCell(col++), dto.getCppPlantDisplayName(), dataStyle);
            setStringCell(row.createCell(col++), dto.getPlantCode(), dataStyle);
            setStringCell(row.createCell(col++), dto.getAssetName(), dataStyle);
            setStringCell(row.createCell(col++), dto.getAssetType(), dataStyle);
            setStringCell(row.createCell(col++), dto.getSteamType(), dataStyle);

            // April → March: Free Steam | Fired Steam | Total Generation
            setBigDecimalCell(row.createCell(col++), dto.getAprFreeSteamMT(), dataStyle, numberIntStyle, numberDecStyle);
            setBigDecimalCell(row.createCell(col++), dto.getAprFiredSteamMT(), dataStyle, numberIntStyle, numberDecStyle);
            setBigDecimalCell(row.createCell(col++), dto.getAprTotalGenerationMT(), dataStyle, numberIntStyle, numberDecStyle);

            setBigDecimalCell(row.createCell(col++), dto.getMayFreeSteamMT(), dataStyle, numberIntStyle, numberDecStyle);
            setBigDecimalCell(row.createCell(col++), dto.getMayFiredSteamMT(), dataStyle, numberIntStyle, numberDecStyle);
            setBigDecimalCell(row.createCell(col++), dto.getMayTotalGenerationMT(), dataStyle, numberIntStyle, numberDecStyle);

            setBigDecimalCell(row.createCell(col++), dto.getJunFreeSteamMT(), dataStyle, numberIntStyle, numberDecStyle);
            setBigDecimalCell(row.createCell(col++), dto.getJunFiredSteamMT(), dataStyle, numberIntStyle, numberDecStyle);
            setBigDecimalCell(row.createCell(col++), dto.getJunTotalGenerationMT(), dataStyle, numberIntStyle, numberDecStyle);

            setBigDecimalCell(row.createCell(col++), dto.getJulFreeSteamMT(), dataStyle, numberIntStyle, numberDecStyle);
            setBigDecimalCell(row.createCell(col++), dto.getJulFiredSteamMT(), dataStyle, numberIntStyle, numberDecStyle);
            setBigDecimalCell(row.createCell(col++), dto.getJulTotalGenerationMT(), dataStyle, numberIntStyle, numberDecStyle);

            setBigDecimalCell(row.createCell(col++), dto.getAugFreeSteamMT(), dataStyle, numberIntStyle, numberDecStyle);
            setBigDecimalCell(row.createCell(col++), dto.getAugFiredSteamMT(), dataStyle, numberIntStyle, numberDecStyle);
            setBigDecimalCell(row.createCell(col++), dto.getAugTotalGenerationMT(), dataStyle, numberIntStyle, numberDecStyle);

            setBigDecimalCell(row.createCell(col++), dto.getSepFreeSteamMT(), dataStyle, numberIntStyle, numberDecStyle);
            setBigDecimalCell(row.createCell(col++), dto.getSepFiredSteamMT(), dataStyle, numberIntStyle, numberDecStyle);
            setBigDecimalCell(row.createCell(col++), dto.getSepTotalGenerationMT(), dataStyle, numberIntStyle, numberDecStyle);

            setBigDecimalCell(row.createCell(col++), dto.getOctFreeSteamMT(), dataStyle, numberIntStyle, numberDecStyle);
            setBigDecimalCell(row.createCell(col++), dto.getOctFiredSteamMT(), dataStyle, numberIntStyle, numberDecStyle);
            setBigDecimalCell(row.createCell(col++), dto.getOctTotalGenerationMT(), dataStyle, numberIntStyle, numberDecStyle);

            setBigDecimalCell(row.createCell(col++), dto.getNovFreeSteamMT(), dataStyle, numberIntStyle, numberDecStyle);
            setBigDecimalCell(row.createCell(col++), dto.getNovFiredSteamMT(), dataStyle, numberIntStyle, numberDecStyle);
            setBigDecimalCell(row.createCell(col++), dto.getNovTotalGenerationMT(), dataStyle, numberIntStyle, numberDecStyle);

            setBigDecimalCell(row.createCell(col++), dto.getDecFreeSteamMT(), dataStyle, numberIntStyle, numberDecStyle);
            setBigDecimalCell(row.createCell(col++), dto.getDecFiredSteamMT(), dataStyle, numberIntStyle, numberDecStyle);
            setBigDecimalCell(row.createCell(col++), dto.getDecTotalGenerationMT(), dataStyle, numberIntStyle, numberDecStyle);

            setBigDecimalCell(row.createCell(col++), dto.getJanFreeSteamMT(), dataStyle, numberIntStyle, numberDecStyle);
            setBigDecimalCell(row.createCell(col++), dto.getJanFiredSteamMT(), dataStyle, numberIntStyle, numberDecStyle);
            setBigDecimalCell(row.createCell(col++), dto.getJanTotalGenerationMT(), dataStyle, numberIntStyle, numberDecStyle);

            setBigDecimalCell(row.createCell(col++), dto.getFebFreeSteamMT(), dataStyle, numberIntStyle, numberDecStyle);
            setBigDecimalCell(row.createCell(col++), dto.getFebFiredSteamMT(), dataStyle, numberIntStyle, numberDecStyle);
            setBigDecimalCell(row.createCell(col++), dto.getFebTotalGenerationMT(), dataStyle, numberIntStyle, numberDecStyle);

            setBigDecimalCell(row.createCell(col++), dto.getMarFreeSteamMT(), dataStyle, numberIntStyle, numberDecStyle);
            setBigDecimalCell(row.createCell(col++), dto.getMarFiredSteamMT(), dataStyle, numberIntStyle, numberDecStyle);
            setBigDecimalCell(row.createCell(col++), dto.getMarTotalGenerationMT(), dataStyle, numberIntStyle, numberDecStyle);
        }

        for (int i = 0; i < totalColumns; i++) {
            sheet.autoSizeColumn(i);
        }

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        workbook.write(outputStream);
        workbook.close();

        return outputStream.toByteArray();
    }

    private void setStringCell(Cell cell, String value, CellStyle style) {
        cell.setCellStyle(style);
        if (value != null) {
            cell.setCellValue(value);
        }
    }

    private void setBigDecimalCell(Cell cell, BigDecimal value, CellStyle style,
            CellStyle intStyle, CellStyle decStyle) {
        if (value == null) {
            cell.setCellStyle(style);
            return;
        }
        boolean isInteger = value.stripTrailingZeros().scale() <= 0;
        cell.setCellStyle(isInteger ? intStyle : decStyle);
        cell.setCellValue(value.doubleValue());
    }
}
