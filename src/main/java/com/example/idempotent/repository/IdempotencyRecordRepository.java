package com.example.idempotent.repository;

import com.example.idempotent.entity.IdempotencyRecord;
import com.example.idempotent.enums.IdempotencyStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface IdempotencyRecordRepository extends JpaRepository<IdempotencyRecord, Long> {

    Optional<IdempotencyRecord> findByIdempotencyKey(String idempotencyKey);

    boolean existsByIdempotencyKey(String idempotencyKey);

    @Modifying
    @Query("DELETE FROM IdempotencyRecord r WHERE r.expiresAt IS NOT NULL AND r.expiresAt < :now")
    int deleteExpiredRecords(LocalDateTime now);

    @Modifying
    @Query("DELETE FROM IdempotencyRecord r WHERE r.idempotencyKey = :key")
    void deleteByIdempotencyKey(String key);

    long countByStatus(IdempotencyStatus status);
}
