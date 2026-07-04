package com.medislot.app.repository;

import com.medislot.app.entity.PatientHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PatientHistoryRepository extends JpaRepository<PatientHistory, Long> {
    boolean existsByAppointmentId(Long appointmentId);
    List<PatientHistory> findByPatientIdOrderByVisitedAtDesc(Long patientId);
}
