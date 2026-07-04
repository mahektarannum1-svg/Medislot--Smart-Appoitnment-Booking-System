package com.medislot.app.service;

import com.medislot.app.entity.DoctorProfile;
import com.medislot.app.entity.Role;
import com.medislot.app.entity.SlotStatus;
import com.medislot.app.entity.Specialization;
import com.medislot.app.entity.User;
import com.medislot.app.entity.VerificationStatus;
import com.medislot.app.entity.WaitlistStatus;
import com.medislot.app.repository.AppointmentRepository;
import com.medislot.app.repository.DoctorProfileRepository;
import com.medislot.app.repository.PatientHistoryRepository;
import com.medislot.app.repository.PrescriptionRepository;
import com.medislot.app.repository.ReviewRepository;
import com.medislot.app.repository.TimeSlotRepository;
import com.medislot.app.repository.UserRepository;
import com.medislot.app.repository.WaitlistEntryRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PatientServiceTest {

    private final DoctorProfileRepository doctorProfileRepository = mock(DoctorProfileRepository.class);
    private final TimeSlotRepository timeSlotRepository = mock(TimeSlotRepository.class);
    private final AppointmentRepository appointmentRepository = mock(AppointmentRepository.class);
    private final ReviewRepository reviewRepository = mock(ReviewRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final NotificationService notificationService = mock(NotificationService.class);
    private final WaitlistEntryRepository waitlistEntryRepository = mock(WaitlistEntryRepository.class);
    private final PatientHistoryRepository patientHistoryRepository = mock(PatientHistoryRepository.class);
    private final PrescriptionRepository prescriptionRepository = mock(PrescriptionRepository.class);
    private final AuditService auditService = mock(AuditService.class);

    private final PatientService patientService = new PatientService(
            doctorProfileRepository,
            timeSlotRepository,
            appointmentRepository,
            reviewRepository,
            userRepository,
            notificationService,
            waitlistEntryRepository,
            patientHistoryRepository,
            prescriptionRepository,
            auditService
    );

    @Test
    void recommendationsRankDoctorsByRatingAvailabilityAndCity() {
        DoctorProfile first = doctor(10L, "Dr First", "Cardiology", "Mumbai");
        DoctorProfile second = doctor(11L, "Dr Second", "Cardiology", "Delhi");
        when(doctorProfileRepository.findByVerificationStatusAndCityContainingIgnoreCase(VerificationStatus.APPROVED, "Mumbai"))
                .thenReturn(List.of(second, first));
        when(timeSlotRepository.countByDoctorIdAndStatusAndSlotDateGreaterThanEqual(10L, SlotStatus.AVAILABLE, LocalDate.now()))
                .thenReturn(3L);
        when(timeSlotRepository.countByDoctorIdAndStatusAndSlotDateGreaterThanEqual(11L, SlotStatus.AVAILABLE, LocalDate.now()))
                .thenReturn(0L);
        when(reviewRepository.averageRatingForDoctor(10L)).thenReturn(4.8);
        when(reviewRepository.averageRatingForDoctor(11L)).thenReturn(3.0);

        List<DoctorRecommendation> recommendations = patientService.recommendations(null, "Mumbai", "cardiology chest pain");

        assertThat(recommendations).extracting(r -> r.getDoctor().getUser().getName())
                .containsExactly("Dr First", "Dr Second");
        assertThat(recommendations.getFirst().getScore()).isGreaterThan(recommendations.get(1).getScore());
    }

    @Test
    void joinWaitlistRejectsDuplicateWaitingEntry() {
        when(waitlistEntryRepository.existsByPatientIdAndDoctorIdAndStatus(1L, 2L, WaitlistStatus.WAITING))
                .thenReturn(true);

        assertThatThrownBy(() -> patientService.joinWaitlist(1L, 2L, "Follow-up"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already waiting");
    }

    private DoctorProfile doctor(Long id, String name, String specializationName, String city) {
        User user = new User();
        user.setId(id);
        user.setName(name);
        user.setRole(Role.DOCTOR);
        Specialization specialization = new Specialization();
        specialization.setId(1L);
        specialization.setName(specializationName);
        DoctorProfile profile = new DoctorProfile();
        profile.setUser(user);
        profile.setSpecialization(specialization);
        profile.setCity(city);
        profile.setConsultationFee(BigDecimal.valueOf(500));
        profile.setVerificationStatus(VerificationStatus.APPROVED);
        return profile;
    }
}
