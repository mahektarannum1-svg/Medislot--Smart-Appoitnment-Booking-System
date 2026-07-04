package com.medislot.app.service;

import com.medislot.app.entity.Appointment;
import com.medislot.app.entity.AppointmentStatus;
import com.medislot.app.entity.Role;
import com.medislot.app.entity.TimeSlot;
import com.medislot.app.entity.User;
import com.medislot.app.repository.AppointmentRepository;
import com.medislot.app.repository.DoctorProfileRepository;
import com.medislot.app.repository.PatientHistoryRepository;
import com.medislot.app.repository.PrescriptionRepository;
import com.medislot.app.repository.TimeSlotRepository;
import com.medislot.app.repository.UserRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DoctorServiceTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final DoctorProfileRepository doctorProfileRepository = mock(DoctorProfileRepository.class);
    private final TimeSlotRepository timeSlotRepository = mock(TimeSlotRepository.class);
    private final AppointmentRepository appointmentRepository = mock(AppointmentRepository.class);
    private final NotificationService notificationService = mock(NotificationService.class);
    private final PrescriptionRepository prescriptionRepository = mock(PrescriptionRepository.class);
    private final PatientHistoryRepository patientHistoryRepository = mock(PatientHistoryRepository.class);
    private final PatientService patientService = mock(PatientService.class);
    private final AuditService auditService = mock(AuditService.class);

    private final DoctorService doctorService = new DoctorService(
            userRepository,
            doctorProfileRepository,
            timeSlotRepository,
            appointmentRepository,
            notificationService,
            prescriptionRepository,
            patientHistoryRepository,
            patientService,
            auditService
    );

    @Test
    void completeAppointmentCreatesPrescriptionAndPatientHistory() {
        Appointment appointment = approvedAppointment();
        when(appointmentRepository.findById(100L)).thenReturn(Optional.of(appointment));
        when(prescriptionRepository.existsByAppointmentId(100L)).thenReturn(false);
        when(patientHistoryRepository.existsByAppointmentId(100L)).thenReturn(false);

        doctorService.completeAppointment(100L, 2L, "Viral fever", "Paracetamol", "Hydration", LocalDate.now().plusDays(7));

        verify(prescriptionRepository).save(any());
        verify(patientHistoryRepository).save(any());
        verify(notificationService).create(any(), any(), any(), any());
    }

    private Appointment approvedAppointment() {
        User patient = new User();
        patient.setId(1L);
        patient.setName("Patient");
        patient.setRole(Role.PATIENT);
        User doctor = new User();
        doctor.setId(2L);
        doctor.setName("Doctor");
        doctor.setRole(Role.DOCTOR);
        TimeSlot slot = new TimeSlot();
        slot.setId(50L);
        slot.setDoctor(doctor);
        Appointment appointment = new Appointment();
        appointment.setId(100L);
        appointment.setPatient(patient);
        appointment.setDoctor(doctor);
        appointment.setSlot(slot);
        appointment.setReason("Fever");
        appointment.setStatus(AppointmentStatus.APPROVED);
        return appointment;
    }
}
