package com.fintrex.deviceportal.controller;

import com.fintrex.deviceportal.dto.User;
import com.fintrex.deviceportal.service.PortfolioDpdAnalysisService;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/portfolio-dpd-analysis")
public class PortfolioDpdAnalysisController {

    private static final Logger log = LoggerFactory.getLogger(PortfolioDpdAnalysisController.class);
    private final PortfolioDpdAnalysisService service;

    public PortfolioDpdAnalysisController(PortfolioDpdAnalysisService service) {
        this.service = service;
    }

    @GetMapping("/metadata")
    public ResponseEntity<?> getMetadata() {
        try {
            return ResponseEntity.ok(service.getMetadata());
        } catch (Exception e) {
            log.error("Failed to load Portfolio DPD Analysis metadata", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", true, "message", e.getMessage()));
        }
    }

    @GetMapping("/data")
    public ResponseEntity<?> getData(
            @RequestParam(value = "asAtDate", required = false) String asAtDate,
            @RequestParam(value = "compareMode", required = false, defaultValue = "NONE") String compareMode,
            @RequestParam(value = "scope", required = false, defaultValue = "ALL") String scope,
            @RequestParam(value = "products", required = false) List<String> products,
            HttpSession session) {
        try {
            User user = (User) session.getAttribute("currentUser");
            String username = user != null ? user.getUsername() : "system";
            return ResponseEntity.ok(service.getAnalysis(asAtDate, compareMode, scope, products, username));
        } catch (Exception e) {
            log.error("Failed to load Portfolio DPD Analysis data", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", true, "message", e.getMessage()));
        }
    }

    @GetMapping("/export")
    public ResponseEntity<?> exportExcel(
            @RequestParam(value = "asAtDate", required = false) String asAtDate,
            @RequestParam(value = "compareMode", required = false, defaultValue = "NONE") String compareMode,
            @RequestParam(value = "scope", required = false, defaultValue = "ALL") String scope,
            @RequestParam(value = "products", required = false) List<String> products,
            HttpSession session) {
        try {
            User user = (User) session.getAttribute("currentUser");
            String username = user != null ? user.getUsername() : "system";
            byte[] bytes = service.exportExcel(asAtDate, compareMode, scope, products, username);
            String filename = "Portfolio_DPD_Analysis_" + (asAtDate != null && !asAtDate.isBlank() ? asAtDate : "Latest") + ".xlsx";

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
            headers.setContentDisposition(ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build());
            return new ResponseEntity<>(bytes, headers, HttpStatus.OK);
        } catch (Exception e) {
            log.error("Failed to export Portfolio DPD Analysis Excel", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", true, "message", e.getMessage()));
        }
    }
}
