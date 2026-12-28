package com.wks.caseengine.cpp.dto;

import java.math.BigDecimal;

import lombok.Data;

/**
 * DTO for the JMD "Intersite Steam" output report.
 *
 * <p>One row per {@code dbo.CPPInterSiteSteamTransferMonthly} record.
 * Month fields are in fiscal-year order (Apr → Mar). {@code *Mt} holds the
 * stored monthly quantity in MT and {@code *Tph} holds the calculated
 * quantity per hour (MT / (days in month * 24)).</p>
 */
@Data
public class IntersiteSteamTransferMonthlyDTO {

    private String id;
    private String fromPlantName;
    private String fromPlantCode;
    private String toPlantName;
    private String toPlantCode;
    private String steamGrade;
    private String uom;
    private String financialYear;

    private BigDecimal aprMt;
    private BigDecimal aprTph;
    private BigDecimal mayMt;
    private BigDecimal mayTph;
    private BigDecimal junMt;
    private BigDecimal junTph;
    private BigDecimal julMt;
    private BigDecimal julTph;
    private BigDecimal augMt;
    private BigDecimal augTph;
    private BigDecimal sepMt;
    private BigDecimal sepTph;
    private BigDecimal octMt;
    private BigDecimal octTph;
    private BigDecimal novMt;
    private BigDecimal novTph;
    private BigDecimal decMt;
    private BigDecimal decTph;
    private BigDecimal janMt;
    private BigDecimal janTph;
    private BigDecimal febMt;
    private BigDecimal febTph;
    private BigDecimal marMt;
    private BigDecimal marTph;
}
