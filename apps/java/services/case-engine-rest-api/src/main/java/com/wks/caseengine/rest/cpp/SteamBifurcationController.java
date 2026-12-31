package com.wks.caseengine.rest.cpp;

import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.wks.caseengine.cpp.service.SteamBifurcationService;
import com.wks.caseengine.message.vm.AOPMessageVM;

import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("task")
@Slf4j
public class SteamBifurcationController {

    @Autowired
    private SteamBifurcationService steamBifurcationService;

    // GET /task/jmd/steam-bifurcation?plantIds=...&aopYear=...
    @GetMapping("/jmd/steam-bifurcation")
    public ResponseEntity<?> getSteamBifurcation(
            @RequestParam List<UUID> plantIds,
            @RequestParam String aopYear) {
        log.info("[GET /jmd/steam-bifurcation] plantIds: {}, aopYear: {}", plantIds, aopYear);
        try {
            AOPMessageVM result = steamBifurcationService.getSteamBifurcation(plantIds, aopYear);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("[GET /jmd/steam-bifurcation] Error", e);
            AOPMessageVM errorResponse = new AOPMessageVM();
            errorResponse.setCode(500);
            errorResponse.setMessage("Error: " + e.getMessage());
            return ResponseEntity.status(500).body(errorResponse);
        }
    }

    // GET /task/jmd/steam-bifurcation/export?plantIds=...&aopYear=...
    @GetMapping("/jmd/steam-bifurcation/export")
    public ResponseEntity<byte[]> exportSteamBifurcation(
            @RequestParam List<UUID> plantIds,
            @RequestParam String aopYear) {
        log.info("[GET /jmd/steam-bifurcation/export] plantIds: {}, aopYear: {}", plantIds, aopYear);
        try {
            byte[] excelData = steamBifurcationService.exportSteamBifurcation(plantIds, aopYear);

            if (excelData == null) {
                log.error("[GET /jmd/steam-bifurcation/export] Failed to generate Excel file");
                return ResponseEntity.status(500).body(null);
            }

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
            headers.setContentDispositionFormData("attachment", "Steam_Bifurcation_" + aopYear + ".xlsx");

            log.info("[GET /jmd/steam-bifurcation/export] Successfully generated Excel, size: {} bytes",
                    excelData.length);
            return ResponseEntity.ok().headers(headers).body(excelData);

        } catch (Exception e) {
            log.error("[GET /jmd/steam-bifurcation/export] Error exporting Steam Bifurcation", e);
            return ResponseEntity.status(500).body(null);
        }
    }
}
