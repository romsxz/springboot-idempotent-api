package com.example.idempotent.controller;

import com.example.idempotent.dto.response.ApiResponse;
import com.example.idempotent.dto.response.IdempotencyRecordResponse;
import com.example.idempotent.service.IdempotencyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/idempotency")
@RequiredArgsConstructor
@Tag(name = "Idempotency", description = "Debugging & audit endpoints to inspect idempotency records")
public class IdempotencyController {

    private final IdempotencyService idempotencyService;

    @GetMapping("/{key}")
    @Operation(
        summary = "Inspect an idempotency record",
        description = """
            Returns the stored idempotency record for a given key.
            Useful for debugging and understanding the idempotency lifecycle:

            - **IN_PROGRESS**: Original request is still being processed
            - **COMPLETED**: Request succeeded — cached response will be returned for replays
            - **FAILED**: Request failed — next request with this key will be reprocessed
            """
    )
    @ApiResponses(value = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Record found"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No record found for this key")
    })
    public ResponseEntity<ApiResponse<IdempotencyRecordResponse>> getRecord(@PathVariable String key) {
        return ResponseEntity.ok(
                ApiResponse.success("Idempotency record retrieved", idempotencyService.getRecordByKey(key)));
    }

    @DeleteMapping("/expired")
    @Operation(
        summary = "Clean up expired idempotency records",
        description = "Removes all idempotency records whose expiry time has passed. Run this periodically in production (e.g. scheduled job)."
    )
    public ResponseEntity<ApiResponse<String>> cleanupExpired() {
        int deleted = idempotencyService.cleanupExpiredRecords();
        return ResponseEntity.ok(ApiResponse.success("Cleanup complete", deleted + " expired records removed"));
    }
}
