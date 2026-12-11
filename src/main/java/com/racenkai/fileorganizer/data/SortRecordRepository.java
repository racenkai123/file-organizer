package com.racenkai.fileorganizer.data;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SortRecordRepository extends JpaRepository<SortRecord, Long> {

    List<SortRecord> findAllByOrderBySortedAtDesc();

    Optional<SortRecord> findBySessionId(String sessionId);
}
