package com.storex.ss18ex03.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Triggers an ERROR log event to demonstrate real-time Discord webhook alerting.
 */
@RestController
public class DatabaseAlertController {

    private static final Logger log = LoggerFactory.getLogger(DatabaseAlertController.class);

    @GetMapping("/api/db/simulate-error")
    public ResponseEntity<Map<String, String>> simulateDbError() {
        IllegalStateException ex = new IllegalStateException("Connection refused to primary PostgreSQL");
        log.error("Loi DB: Khong the ket noi co so du lieu", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("status", "error_logged", "detail", ex.getMessage()));
    }
}
