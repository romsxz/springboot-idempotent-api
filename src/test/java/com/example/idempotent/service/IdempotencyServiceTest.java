package com.example.idempotent.service;

import com.example.idempotent.dto.response.IdempotencyRecordResponse;
import com.example.idempotent.entity.IdempotencyRecord;
import com.example.idempotent.enums.IdempotencyStatus;
import com.example.idempotent.exception.ResourceNotFoundException;
import com.example.idempotent.repository.IdempotencyRecordRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("IdempotencyService Unit Tests")
class IdempotencyServiceTest {

    @Mock
    private IdempotencyRecordRepository repository;

    @InjectMocks
    private IdempotencyService idempotencyService;

    private static final String TEST_KEY = "test-idempotency-key-uuid-1234";
    private IdempotencyRecord sampleRecord;

    @BeforeEach
    void setUp() {
        sampleRecord = IdempotencyRecord.builder()
                .id(1L)
                .idempotencyKey(TEST_KEY)
                .requestMethod("POST")
                .requestPath("/api/v1/payments")
                .status(IdempotencyStatus.COMPLETED)
                .responseBody("{\"success\":true,\"message\":\"Payment created\"}")
                .httpStatus(201)
                .expiresAt(LocalDateTime.now().plusHours(24))
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("findByKey - with existing key should return Optional with record")
    void findByKey_withExistingKey_shouldReturnRecord() {
        // Arrange
        when(repository.findByIdempotencyKey(TEST_KEY)).thenReturn(Optional.of(sampleRecord));

        // Act
        Optional<IdempotencyRecord> result = idempotencyService.findByKey(TEST_KEY);

        // Assert
        assertThat(result).isPresent();
        assertThat(result.get().getIdempotencyKey()).isEqualTo(TEST_KEY);
        assertThat(result.get().getStatus()).isEqualTo(IdempotencyStatus.COMPLETED);

        verify(repository, times(1)).findByIdempotencyKey(TEST_KEY);
    }

    @Test
    @DisplayName("findByKey - with non-existent key should return empty Optional")
    void findByKey_withNonExistentKey_shouldReturnEmpty() {
        // Arrange
        when(repository.findByIdempotencyKey("unknown-key")).thenReturn(Optional.empty());

        // Act
        Optional<IdempotencyRecord> result = idempotencyService.findByKey("unknown-key");

        // Assert
        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("createInProgress - should persist record with IN_PROGRESS status")
    void createInProgress_shouldCreateInProgressRecord() {
        // Arrange
        IdempotencyRecord inProgressRecord = IdempotencyRecord.builder()
                .id(1L)
                .idempotencyKey(TEST_KEY)
                .requestMethod("POST")
                .requestPath("/api/v1/payments")
                .status(IdempotencyStatus.IN_PROGRESS)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        when(repository.save(any(IdempotencyRecord.class))).thenReturn(inProgressRecord);

        // Act
        IdempotencyRecord result = idempotencyService.createInProgress(TEST_KEY, "POST", "/api/v1/payments", 24);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(IdempotencyStatus.IN_PROGRESS);

        ArgumentCaptor<IdempotencyRecord> captor = ArgumentCaptor.forClass(IdempotencyRecord.class);
        verify(repository, times(1)).save(captor.capture());

        IdempotencyRecord captured = captor.getValue();
        assertThat(captured.getIdempotencyKey()).isEqualTo(TEST_KEY);
        assertThat(captured.getStatus()).isEqualTo(IdempotencyStatus.IN_PROGRESS);
        assertThat(captured.getRequestMethod()).isEqualTo("POST");
        assertThat(captured.getRequestPath()).isEqualTo("/api/v1/payments");
        assertThat(captured.getExpiresAt()).isAfter(LocalDateTime.now());
    }

    @Test
    @DisplayName("markCompleted - should update status to COMPLETED and cache response")
    void markCompleted_shouldUpdateStatusAndCacheResponse() {
        // Arrange
        IdempotencyRecord inProgressRecord = IdempotencyRecord.builder()
                .id(1L).idempotencyKey(TEST_KEY).status(IdempotencyStatus.IN_PROGRESS)
                .createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now())
                .build();

        IdempotencyRecord completedRecord = IdempotencyRecord.builder()
                .id(1L).idempotencyKey(TEST_KEY).status(IdempotencyStatus.COMPLETED)
                .responseBody("{\"success\":true}").httpStatus(201)
                .createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now())
                .build();

        when(repository.findByIdempotencyKey(TEST_KEY)).thenReturn(Optional.of(inProgressRecord));
        when(repository.save(any(IdempotencyRecord.class))).thenReturn(completedRecord);

        // Act
        IdempotencyRecord result = idempotencyService.markCompleted(TEST_KEY, "{\"success\":true}", 201);

        // Assert
        assertThat(result.getStatus()).isEqualTo(IdempotencyStatus.COMPLETED);
        assertThat(result.getHttpStatus()).isEqualTo(201);

        ArgumentCaptor<IdempotencyRecord> captor = ArgumentCaptor.forClass(IdempotencyRecord.class);
        verify(repository, times(1)).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(IdempotencyStatus.COMPLETED);
        assertThat(captor.getValue().getResponseBody()).isEqualTo("{\"success\":true}");
    }

    @Test
    @DisplayName("markCompleted - with non-existent key should throw ResourceNotFoundException")
    void markCompleted_withNonExistentKey_shouldThrowException() {
        // Arrange
        when(repository.findByIdempotencyKey("missing-key")).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> idempotencyService.markCompleted("missing-key", "{}", 200))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("markFailed - should update status to FAILED with error message")
    void markFailed_shouldUpdateStatusToFailed() {
        // Arrange
        IdempotencyRecord inProgressRecord = IdempotencyRecord.builder()
                .id(1L).idempotencyKey(TEST_KEY).status(IdempotencyStatus.IN_PROGRESS)
                .createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now())
                .build();

        IdempotencyRecord failedRecord = IdempotencyRecord.builder()
                .id(1L).idempotencyKey(TEST_KEY).status(IdempotencyStatus.FAILED)
                .errorMessage("Payment gateway timeout").createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now())
                .build();

        when(repository.findByIdempotencyKey(TEST_KEY)).thenReturn(Optional.of(inProgressRecord));
        when(repository.save(any(IdempotencyRecord.class))).thenReturn(failedRecord);

        // Act
        IdempotencyRecord result = idempotencyService.markFailed(TEST_KEY, "Payment gateway timeout");

        // Assert
        assertThat(result.getStatus()).isEqualTo(IdempotencyStatus.FAILED);
        assertThat(result.getErrorMessage()).isEqualTo("Payment gateway timeout");
    }

    @Test
    @DisplayName("getRecordByKey - with existing key should return response DTO")
    void getRecordByKey_withExistingKey_shouldReturnResponse() {
        // Arrange
        when(repository.findByIdempotencyKey(TEST_KEY)).thenReturn(Optional.of(sampleRecord));

        // Act
        IdempotencyRecordResponse response = idempotencyService.getRecordByKey(TEST_KEY);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.getIdempotencyKey()).isEqualTo(TEST_KEY);
        assertThat(response.getStatus()).isEqualTo(IdempotencyStatus.COMPLETED);
        assertThat(response.getHttpStatus()).isEqualTo(201);
    }

    @Test
    @DisplayName("getRecordByKey - with non-existent key should throw ResourceNotFoundException")
    void getRecordByKey_withNonExistentKey_shouldThrowException() {
        // Arrange
        when(repository.findByIdempotencyKey("bad-key")).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> idempotencyService.getRecordByKey("bad-key"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("bad-key");
    }

    @Test
    @DisplayName("cleanupExpiredRecords - should delete expired records and return count")
    void cleanupExpiredRecords_shouldReturnDeletedCount() {
        // Arrange
        when(repository.deleteExpiredRecords(any(LocalDateTime.class))).thenReturn(3);

        // Act
        int deleted = idempotencyService.cleanupExpiredRecords();

        // Assert
        assertThat(deleted).isEqualTo(3);
        verify(repository, times(1)).deleteExpiredRecords(any(LocalDateTime.class));
    }
}
