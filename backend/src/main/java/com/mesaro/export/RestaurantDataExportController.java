package com.mesaro.export;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/restaurants/{restaurantId}/exports")
@Tag(name = "Data export", description = "Owner export of restaurant personal data")
public class RestaurantDataExportController {

    private final RestaurantDataExportService exportService;

    public RestaurantDataExportController(RestaurantDataExportService exportService) {
        this.exportService = exportService;
    }

    @GetMapping(value = "/reservations", produces = "text/csv")
    @Operation(summary = "Export reservations", description = "CSV of this restaurant's reservations. Owner only.")
    public ResponseEntity<byte[]> reservations(@PathVariable Long restaurantId) {
        return csv(exportService.reservationsCsv(restaurantId), "reservations.csv");
    }

    @GetMapping(value = "/guests", produces = "text/csv")
    @Operation(summary = "Export guests", description = "CSV of guests derived from this restaurant's reservations. Owner only.")
    public ResponseEntity<byte[]> guests(@PathVariable Long restaurantId) {
        return csv(exportService.guestsCsv(restaurantId), "guests.csv");
    }

    private ResponseEntity<byte[]> csv(byte[] body, String filename) {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(filename, StandardCharsets.UTF_8)
                        .build()
                        .toString())
                .body(body);
    }
}
