package com.wks.caseengine.cpp.serviceimpl;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wks.caseengine.cpp.dto.IntersiteSteamTransferMonthlyDTO;
import com.wks.caseengine.cpp.service.IntersiteSteamTransferMonthlyService;
import com.wks.caseengine.cpp.utility.ExcelCells;
import com.wks.caseengine.cpp.utility.ExcelColumns;
import com.wks.caseengine.cpp.utility.ExcelStyles;
import com.wks.caseengine.cpp.utility.FiscalYearMonths;
import com.wks.caseengine.message.vm.AOPMessageVM;

@Service
public class IntersiteSteamTransferMonthlyServiceImpl implements IntersiteSteamTransferMonthlyService {

    private static final Logger logger = LoggerFactory.getLogger(IntersiteSteamTransferMonthlyServiceImpl.class);

    @Autowired
    private JdbcTemplate jdbcTemplate;

    // ── GET ───────────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public AOPMessageVM getIntersiteSteamTransferMonthly(String financialYear) {
        logger.info("[IntersiteSteamTransferMonthly] GET - financialYear: {}", financialYear);
        AOPMessageVM vm = new AOPMessageVM();

        try {
            if (financialYear == null || financialYear.isEmpty()) {
                vm.setCode(400);
                vm.setMessage("financialYear cannot be null or empty");
                vm.setData(new ArrayList<>());
                return vm;
            }

            String sql = "EXEC dbo.CPP_JMD_GetIntersiteSteamTransferMonthly @FinancialYear = ?";

            List<IntersiteSteamTransferMonthlyDTO> dtoList = jdbcTemplate.query(
                    sql,
                    (rs, rowNum) -> mapRowToDto(rs, financialYear),
                    financialYear);

            logger.info("[IntersiteSteamTransferMonthly] GET - {} rows returned", dtoList.size());

            vm.setCode(200);
            vm.setMessage("Success");
            vm.setData(dtoList);

        } catch (Exception e) {
            logger.error("[IntersiteSteamTransferMonthly] GET error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Error: " + e.getMessage());
            vm.setData(new ArrayList<>());
        }

        return vm;
    }

    // ── EXPORT ────────────────────────────────────────────────────────────────

    @Override
    public byte[] exportIntersiteSteamTransferMonthly(String financialYear) throws IOException {
        logger.info("[IntersiteSteamTransferMonthly] EXPORT - financialYear: {}", financialYear);

        try {
            AOPMessageVM result = getIntersiteSteamTransferMonthly(financialYear);

            List<IntersiteSteamTransferMonthlyDTO> dtoList = new ArrayList<>();
            if (result.getData() instanceof List) {
                @SuppressWarnings("unchecked")
                List<IntersiteSteamTransferMonthlyDTO> data =
                        (List<IntersiteSteamTransferMonthlyDTO>) result.getData();
                dtoList = data;
            }

            return generateExcel(dtoList, financialYear);

        } catch (IOException e) {
            logger.error("[IntersiteSteamTransferMonthly] EXPORT IOException: {}", e.getMessage(), e);
            throw e;
        } catch (Exception e) {
            logger.error("[IntersiteSteamTransferMonthly] EXPORT error: {}", e.getMessage(), e);
            throw new IOException("Failed to export Intersite Steam Transfer: " + e.getMessage(), e);
        }
    }

    // ── Mapping ───────────────────────────────────────────────────────────────
    // SP columns: Id, FromPlantName, FromPlantCode, ToPlantName, ToPlantCode,
    //   SteamGrade, UOM, FinancialYear, then per month (Apr → Mar):
    //   <Mon>Mt (stored MT quantity) and <Mon>Tph (MT / actual hours of month,
    //   calculated in the SP as MT / (days in month * 24)).

    private IntersiteSteamTransferMonthlyDTO mapRowToDto(ResultSet rs, String financialYear)
            throws java.sql.SQLException {
        IntersiteSteamTransferMonthlyDTO dto = new IntersiteSteamTransferMonthlyDTO();

        dto.setId(rs.getString("Id"));
        dto.setFromPlantName(rs.getString("FromPlantName"));
        dto.setFromPlantCode(rs.getString("FromPlantCode"));
        dto.setToPlantName(rs.getString("ToPlantName"));
        dto.setToPlantCode(rs.getString("ToPlantCode"));
        dto.setSteamGrade(rs.getString("SteamGrade"));
        dto.setUom(rs.getString("UOM"));
        dto.setFinancialYear(rs.getString("FinancialYear") != null
                ? rs.getString("FinancialYear") : financialYear);

        BigDecimal[][] monthValues = new BigDecimal[12][2];
        for (int i = 0; i < FiscalYearMonths.MONTH_KEYS.length; i++) {
            String column = Character.toUpperCase(FiscalYearMonths.MONTH_KEYS[i].charAt(0))
                    + FiscalYearMonths.MONTH_KEYS[i].substring(1);
            monthValues[i][0] = rs.getBigDecimal(column + "Mt");
            monthValues[i][1] = rs.getBigDecimal(column + "Tph");
        }
        assignMonthValues(dto, monthValues);

        return dto;
    }

    private void assignMonthValues(IntersiteSteamTransferMonthlyDTO dto, BigDecimal[][] v) {
        dto.setAprMt(v[0][0]);  dto.setAprTph(v[0][1]);
        dto.setMayMt(v[1][0]);  dto.setMayTph(v[1][1]);
        dto.setJunMt(v[2][0]);  dto.setJunTph(v[2][1]);
        dto.setJulMt(v[3][0]);  dto.setJulTph(v[3][1]);
        dto.setAugMt(v[4][0]);  dto.setAugTph(v[4][1]);
        dto.setSepMt(v[5][0]);  dto.setSepTph(v[5][1]);
        dto.setOctMt(v[6][0]);  dto.setOctTph(v[6][1]);
        dto.setNovMt(v[7][0]);  dto.setNovTph(v[7][1]);
        dto.setDecMt(v[8][0]);  dto.setDecTph(v[8][1]);
        dto.setJanMt(v[9][0]);  dto.setJanTph(v[9][1]);
        dto.setFebMt(v[10][0]); dto.setFebTph(v[10][1]);
        dto.setMarMt(v[11][0]); dto.setMarTph(v[11][1]);
    }

    /** Returns {qtyMt, qtyTph} for fiscal month index 0 (Apr) → 11 (Mar). */
    private BigDecimal[] monthValues(IntersiteSteamTransferMonthlyDTO dto, int index) {
        switch (index) {
            case 0:  return new BigDecimal[]{dto.getAprMt(), dto.getAprTph()};
            case 1:  return new BigDecimal[]{dto.getMayMt(), dto.getMayTph()};
            case 2:  return new BigDecimal[]{dto.getJunMt(), dto.getJunTph()};
            case 3:  return new BigDecimal[]{dto.getJulMt(), dto.getJulTph()};
            case 4:  return new BigDecimal[]{dto.getAugMt(), dto.getAugTph()};
            case 5:  return new BigDecimal[]{dto.getSepMt(), dto.getSepTph()};
            case 6:  return new BigDecimal[]{dto.getOctMt(), dto.getOctTph()};
            case 7:  return new BigDecimal[]{dto.getNovMt(), dto.getNovTph()};
            case 8:  return new BigDecimal[]{dto.getDecMt(), dto.getDecTph()};
            case 9:  return new BigDecimal[]{dto.getJanMt(), dto.getJanTph()};
            case 10: return new BigDecimal[]{dto.getFebMt(), dto.getFebTph()};
            case 11: return new BigDecimal[]{dto.getMarMt(), dto.getMarTph()};
            default: return new BigDecimal[]{null, null};
        }
    }

    // ── Excel Generation ──────────────────────────────────────────────────────

    private byte[] generateExcel(List<IntersiteSteamTransferMonthlyDTO> dtoList,
                                 String financialYear) throws IOException {
        Workbook workbook = new XSSFWorkbook();
        Sheet sheet = workbook.createSheet("Intersite Steam");

        CellStyle headerStyle = ExcelStyles.createHeaderStyle(workbook);
        CellStyle dataStyle = ExcelStyles.createDataStyle(workbook);
        CellStyle numericStyle = ExcelStyles.createNumericStyle(workbook, "#,##0.00");

        String[] months = FiscalYearMonths.getMonthHeaders(financialYear);

        String[] baseHeaders = {"From Plant", "From Plant Code", "To Plant", "To Plant Code",
                "Steam Type", "UOM"};

        int rowNum = 0;
        int col = 0;

        Row headerRow = sheet.createRow(rowNum++);
        for (String header : baseHeaders) {
            ExcelCells.setString(headerRow.createCell(col++), header, headerStyle);
        }
        int monthStartCol = col;
        for (String month : months) {
            ExcelCells.setString(headerRow.createCell(col++), month + " Qty (MT)", headerStyle);
            ExcelCells.setString(headerRow.createCell(col++), month + " Qty (TPH)", headerStyle);
        }
        int totalColumns = col;

        for (IntersiteSteamTransferMonthlyDTO dto : dtoList) {
            Row row = sheet.createRow(rowNum++);
            col = 0;

            ExcelCells.setString(row.createCell(col++), dto.getFromPlantName(), dataStyle);
            ExcelCells.setString(row.createCell(col++), dto.getFromPlantCode(), dataStyle);
            ExcelCells.setString(row.createCell(col++), dto.getToPlantName(), dataStyle);
            ExcelCells.setString(row.createCell(col++), dto.getToPlantCode(), dataStyle);
            ExcelCells.setString(row.createCell(col++), dto.getSteamGrade(), dataStyle);
            ExcelCells.setString(row.createCell(col++), dto.getUom(), dataStyle);

            for (int m = 0; m < months.length; m++) {
                BigDecimal[] values = monthValues(dto, m);
                ExcelCells.setBigDecimal(row.createCell(col++), values[0], numericStyle);
                ExcelCells.setBigDecimal(row.createCell(col++), values[1], numericStyle);
            }
        }

        ExcelColumns.autoSize(sheet, totalColumns, -1);

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        workbook.write(outputStream);
        workbook.close();

        return outputStream.toByteArray();
    }
}
