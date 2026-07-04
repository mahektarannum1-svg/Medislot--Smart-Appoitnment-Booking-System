package com.medislot.app.repository;

import com.medislot.app.entity.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ReviewRepository extends JpaRepository<Review, Long> {
    boolean existsByAppointmentId(Long appointmentId);
    List<Review> findByDoctorIdOrderByCreatedAtDesc(Long doctorId);

    @Query("select coalesce(avg(r.rating), 0) from Review r where r.doctor.id = :doctorId")
    double averageRatingForDoctor(@Param("doctorId") Long doctorId);
}
