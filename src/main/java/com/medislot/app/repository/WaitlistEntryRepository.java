package com.medislot.app.repository;

import com.medislot.app.entity.WaitlistEntry;
import com.medislot.app.entity.WaitlistStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WaitlistEntryRepository extends JpaRepository<WaitlistEntry, Long> {
    List<WaitlistEntry> findByPatientIdOrderByCreatedAtDesc(Long patientId);
    List<WaitlistEntry> findByDoctorIdAndStatusOrderByCreatedAtAsc(Long doctorId, WaitlistStatus status);
    Optional<WaitlistEntry> findFirstByDoctorIdAndStatusOrderByCreatedAtAsc(Long doctorId, WaitlistStatus status);
    boolean existsByPatientIdAndDoctorIdAndStatus(Long patientId, Long doctorId, WaitlistStatus status);
}
