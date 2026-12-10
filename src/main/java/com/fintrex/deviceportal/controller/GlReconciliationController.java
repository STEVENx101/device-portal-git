package com.fintrex.deviceportal.controller;

import com.fintrex.deviceportal.dto.User;
import com.fintrex.deviceportal.service.GlReconciliationService;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/gl-reconciliation")
public class GlReconciliationController {

    private static final Logger log = LoggerFactory.getLogger(GlReconciliationController.class);
    private final GlReconciliationService service;

    public GlReconciliationController(GlReconciliationService service) {
        this.service = service;
    }

    @GetMapping("/meta")
    public ResponseEntity<Map<String, Object>> getMetadata() {
        return ResponseEntity.ok(service.getMetadata());
    }

    @GetMapping("/sync-status")
    public ResponseEntity<Map<String, Object>> getSyncStatus() {
        return ResponseEntity.ok(service.getSyncStatus());
    }

    @GetMapping("/upload-status")
    public ResponseEntity<Map<String, Object>> getUploadStatus() {
        return ResponseEntity.ok(service.getUploadStatus());
    }

    @PostMapping("/upload-opening")
    public ResponseEntity<?> uploadOpening(
            @RequestParam("file") MultipartFile file,
            HttpSession session) {
        try {
            User user = (User) session.getAttribute("currentUser");
            String username = user != null ? user.getUsername() : "system";
            return ResponseEntity.accepted().body(service.startOpeningUpload(file, username));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", true, "message", e.getMessage()));
        } catch (Exception e) {
            log.error("Opening balance upload failed", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", true, "message", e.getMessage()));
        }
    }

    @PostMapping("/sync-gl")
    public ResponseEntity<?> syncGl(
            @RequestBody(required = false) Map<String, String> payload,
            HttpSession session) {
        try {
            LocalDate fromDate = parseDate(payload != null ? payload.get("fromDate") : null);
            LocalDate toDate = parseDate(payload != null ? payload.get("toDate") : null);
            User user = (User) session.getAttribute("currentUser");
            String username = user != null ? user.getUsername() : "system";
            return ResponseEntity.accepted().body(service.startGlSync(fromDate, toDate, username));
        } catch (Exception e) {
            log.error("Unable to start GL sync", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", true, "message", e.getMessage()));
        }
    }

    @PostMapping("/report")
    public ResponseEntity<?> getReport(@RequestBody(required = false) Map<String, String> payload) {
        try {
            LocalDate fromDate = parseDate(payload != null ? payload.get("fromDate") : null);
            LocalDate toDate = parseDate(payload != null ? payload.get("toDate") : null);
            String filterMode = payload != null ? payload.getOrDefault("filterMode", "MISMATCH") : "MISMATCH";
            String search = payload != null ? payload.getOrDefault("search", "") : "";
            return ResponseEntity.ok(service.getReconciliationReport(fromDate, toDate, filterMode, search));
        } catch (Exception e) {
            log.error("Failed to load GL reconciliation report", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", true, "message", e.getMessage()));
        }
    }

    @GetMapping("/download")
    public ResponseEntity<byte[]> downloadExcel(
            @RequestParam(value = "fromDate", required = false) String fromDateStr,
            @RequestParam(value = "toDate", required = false) String toDateStr,
            @RequestParam(value = "filterMode", required = false, defaultValue = "MISMATCH") String filterMode,
            @RequestParam(value = "search", required = false, defaultValue = "") String search) {
        LocalDate fromDate = parseDate(fromDateStr);
        LocalDate toDate = parseDate(toDateStr);
        byte[] bytes = service.exportToExcel(fromDate, toDate, filterMode, search);

        String filename = "GL_vs_Portfolio_Crosscheck_" + (toDate != null ? toDate : LocalDate.now()) + ".xlsx";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        headers.setContentDisposition(ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build());
        return new ResponseEntity<>(bytes, headers, HttpStatus.OK);
    }

    private static LocalDate parseDate(String s) {
        if (s == null || s.isBlank()) return null;
        return LocalDate.parse(s.trim());
    }
}
