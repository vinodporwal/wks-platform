package com.wks.caseengine.rest.cpp;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.wks.caseengine.cpp.service.IntersiteSteamTransferMonthlyService;
import com.wks.caseengine.message.vm.AOPMessageVM;

@RestController
@RequestMapping("/task")
public class JMDIntersiteSteamTransferMonthlyController {

    private static final Logger logger = LoggerFactory.getLogger(JMDIntersiteSteamTransferMonthlyController.class);

    @Autowired
    private IntersiteSteamTransferMonthlyService intersiteSteamTransferMonthlyService;

    // ========================================
    // GET INTERSITE STEAM TRANSFER MONTHLY
    // ========================================

    // GET /task/jmd/intersite-steam-transfer-monthly?aopYear=...
    @GetMapping("/jmd/intersite-steam-transfer-monthly")
    public AOPMessageVM getIntersiteSteamTransferMonthly(
            @RequestParam String aopYear) {

        logger.info("[GET /jmd/intersite-steam-transfer-monthly] aopYear: {}", aopYear);

        AOPMessageVM response = intersiteSteamTransferMonthlyService
                .getIntersiteSteamTransferMonthly(aopYear);

        logger.info("[GET /jmd/intersite-steam-transfer-monthly] code: {}, message: {}",
                response.getCode(), response.getMessage());

        return response;
    }

    // ========================================
    // EXPORT INTERSITE STEAM TRANSFER MONTHLY
    // ========================================

    // GET /task/jmd/intersite-steam-transfer-monthly/export?aopYear=...
    @GetMapping("/jmd/intersite-steam-transfer-monthly/export")
    public ResponseEntity<byte[]> exportIntersiteSteamTransferMonthly(
            @RequestParam String aopYear) {

        logger.info("[GET /jmd/intersite-steam-transfer-monthly/export] aopYear: {}", aopYear);

        try {
            byte[] excelData = intersiteSteamTransferMonthlyService
                    .exportIntersiteSteamTransferMonthly(aopYear);

            if (excelData == null || excelData.length == 0) {
                logger.error("[GET /jmd/intersite-steam-transfer-monthly/export] Failed to generate Excel");
                return ResponseEntity.status(500).body(null);
            }

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
            headers.setContentDispositionFormData("attachment",
                    "Intersite_Steam_" + aopYear + ".xlsx");

            logger.info("[GET /jmd/intersite-steam-transfer-monthly/export] Excel generated, {} bytes",
                    excelData.length);

            return ResponseEntity.ok().headers(headers).body(excelData);
        } catch (IOException e) {
            logger.error("[GET /jmd/intersite-steam-transfer-monthly/export] IOException: {}", e.getMessage(), e);
            return ResponseEntity.status(500).body(null);
        } catch (Exception e) {
            logger.error("[GET /jmd/intersite-steam-transfer-monthly/export] Error: {}", e.getMessage(), e);
            return ResponseEntity.status(500).body(null);
        }
    }
}
