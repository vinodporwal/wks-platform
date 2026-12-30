package com.wks.caseengine.cpp.dto;

import java.math.BigDecimal;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

/**
 * DTO for the Steam Bifurcation output grid (JMD OutputReport).
 *
 * <p>Mapped from the result set of stored procedure {@code dbo.CPP_GetSteamBifurcation},
 * whose columns are read by name:
 * <pre>
 *   id, cppPlantId, cppPlantName, cppPlantDisplayName, plantCode,
 *   assetId, assetName, assetType, steamType,
 *   linkedPowerAssetId, linkedPowerAssetName, linkedPowerAssetCode,
 *   {Mon}_FreeSteamMT, {Mon}_FiredSteamMT, {Mon}_TotalGenerationMT
 *   (for each of 12 months Apr→Mar)
 * </pre>
 */
@Data
public class SteamBifurcationDTO {

    private Long id;

    @JsonProperty("cppPlantId")
    private UUID cppPlantId;

    private String cppPlantName;

    private String cppPlantDisplayName;

    private String plantCode;

    @JsonProperty("assetId")
    private UUID assetId;

    private String assetName;

    private String assetType;

    private String steamType;

    @JsonProperty("linkedPowerAssetId")
    private UUID linkedPowerAssetId;

    private String linkedPowerAssetName;

    private String linkedPowerAssetCode;

    // ── April ──────────────────────────────────────────────────────────────────
    private BigDecimal aprFreeSteamMT;
    private BigDecimal aprFiredSteamMT;
    private BigDecimal aprTotalGenerationMT;

    // ── May ────────────────────────────────────────────────────────────────────
    private BigDecimal mayFreeSteamMT;
    private BigDecimal mayFiredSteamMT;
    private BigDecimal mayTotalGenerationMT;

    // ── June ───────────────────────────────────────────────────────────────────
    private BigDecimal junFreeSteamMT;
    private BigDecimal junFiredSteamMT;
    private BigDecimal junTotalGenerationMT;

    // ── July ───────────────────────────────────────────────────────────────────
    private BigDecimal julFreeSteamMT;
    private BigDecimal julFiredSteamMT;
    private BigDecimal julTotalGenerationMT;

    // ── August ─────────────────────────────────────────────────────────────────
    private BigDecimal augFreeSteamMT;
    private BigDecimal augFiredSteamMT;
    private BigDecimal augTotalGenerationMT;

    // ── September ──────────────────────────────────────────────────────────────
    private BigDecimal sepFreeSteamMT;
    private BigDecimal sepFiredSteamMT;
    private BigDecimal sepTotalGenerationMT;

    // ── October ────────────────────────────────────────────────────────────────
    private BigDecimal octFreeSteamMT;
    private BigDecimal octFiredSteamMT;
    private BigDecimal octTotalGenerationMT;

    // ── November ───────────────────────────────────────────────────────────────
    private BigDecimal novFreeSteamMT;
    private BigDecimal novFiredSteamMT;
    private BigDecimal novTotalGenerationMT;

    // ── December ───────────────────────────────────────────────────────────────
    private BigDecimal decFreeSteamMT;
    private BigDecimal decFiredSteamMT;
    private BigDecimal decTotalGenerationMT;

    // ── January ────────────────────────────────────────────────────────────────
    private BigDecimal janFreeSteamMT;
    private BigDecimal janFiredSteamMT;
    private BigDecimal janTotalGenerationMT;

    // ── February ───────────────────────────────────────────────────────────────
    private BigDecimal febFreeSteamMT;
    private BigDecimal febFiredSteamMT;
    private BigDecimal febTotalGenerationMT;

    // ── March ──────────────────────────────────────────────────────────────────
    private BigDecimal marFreeSteamMT;
    private BigDecimal marFiredSteamMT;
    private BigDecimal marTotalGenerationMT;
}
