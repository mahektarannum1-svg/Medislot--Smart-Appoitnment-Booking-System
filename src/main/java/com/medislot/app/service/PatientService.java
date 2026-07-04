package com.medislot.app.service;

import com.medislot.app.entity.Appointment;
import com.medislot.app.entity.AppointmentStatus;
import com.medislot.app.entity.DoctorProfile;
import com.medislot.app.entity.NotificationType;
import com.medislot.app.entity.PatientHistory;
import com.medislot.app.entity.Prescription;
import com.medislot.app.entity.Review;
import com.medislot.app.entity.SlotStatus;
import com.medislot.app.entity.TimeSlot;
import com.medislot.app.entity.User;
import com.medislot.app.entity.VerificationStatus;
import com.medislot.app.entity.WaitlistEntry;
import com.medislot.app.entity.WaitlistStatus;
import com.medislot.app.repository.AppointmentRepository;
import com.medislot.app.repository.DoctorProfileRepository;
import com.medislot.app.repository.PatientHistoryRepository;
import com.medislot.app.repository.PrescriptionRepository;
import com.medislot.app.repository.ReviewRepository;
import com.medislot.app.repository.TimeSlotRepository;
import com.medislot.app.repository.UserRepository;
import com.medislot.app.repository.WaitlistEntryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Service
public class PatientService {

    private static final List<AppointmentStatus> BLOCKING_STATUSES = List.of(
            AppointmentStatus.PENDING,
            AppointmentStatus.APPROVED
    );

    private final DoctorProfileRepository doctorProfileRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final AppointmentRepository appointmentRepository;
    private final ReviewRepository reviewRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final WaitlistEntryRepository waitlistEntryRepository;
    private final PatientHistoryRepository patientHistoryRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final AuditService auditService;

    public PatientService(
            DoctorProfileRepository doctorProfileRepository,
            TimeSlotRepository timeSlotRepository,
            AppointmentRepository appointmentRepository,
            ReviewRepository reviewRepository,
            UserRepository userRepository,
            NotificationService notificationService,
            WaitlistEntryRepository waitlistEntryRepository,
            PatientHistoryRepository patientHistoryRepository,
            PrescriptionRepository prescriptionRepository,
            AuditService auditService
    ) {
        this.doctorProfileRepository = doctorProfileRepository;
        this.timeSlotRepository = timeSlotRepository;
        this.appointmentRepository = appointmentRepository;
        this.reviewRepository = reviewRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.waitlistEntryRepository = waitlistEntryRepository;
        this.patientHistoryRepository = patientHistoryRepository;
        this.prescriptionRepository = prescriptionRepository;
        this.auditService = auditService;
    }

    public List<DoctorProfile> searchDoctors(Long specializationId, String city) {
        boolean hasSpecialization = specializationId != null;
        boolean hasCity = city != null && !city.isBlank();
        if (hasSpecialization && hasCity) {
            return doctorProfileRepository.findByVerificationStatusAndSpecializationIdAndCityContainingIgnoreCase(
                    VerificationStatus.APPROVED, specializationId, city.trim());
        }
        if (hasSpecialization) {
            return doctorProfileRepository.findByVerificationStatusAndSpecializationId(
                    VerificationStatus.APPROVED, specializationId);
        }
        if (hasCity) {
            return doctorProfileRepository.findByVerificationStatusAndCityContainingIgnoreCase(
                    VerificationStatus.APPROVED, city.trim());
        }
        return doctorProfileRepository.findByVerificationStatus(VerificationStatus.APPROVED);
    }

    public List<TimeSlot> availableSlots(Long doctorUserId) {
        return timeSlotRepository.findByDoctorIdAndStatusAndSlotDateGreaterThanEqualOrderBySlotDateAscStartTimeAsc(
                doctorUserId, SlotStatus.AVAILABLE, LocalDate.now());
    }

    public List<DoctorRecommendation> recommendations(Long specializationId, String city, String symptoms) {
        String symptomText = symptoms == null ? "" : symptoms.toLowerCase();
        return searchDoctors(specializationId, city).stream()
                .map(doctor -> {
                    long availableSlots = timeSlotRepository.countByDoctorIdAndStatusAndSlotDateGreaterThanEqual(
                            doctor.getUser().getId(), SlotStatus.AVAILABLE, LocalDate.now());
                    double rating = reviewRepository.averageRatingForDoctor(doctor.getUser().getId());
                    int score = (int) Math.round(rating * 20) + (int) Math.min(availableSlots * 8, 32);
                    String reason = "Good match based on verified profile";
                    if (city != null && !city.isBlank() && doctor.getCity().equalsIgnoreCase(city.trim())) {
                        score += 20;
                        reason = "Same city with active availability";
                    }
                    String specializationName = doctor.getSpecialization().getName().toLowerCase();
                    if (!symptomText.isBlank() && symptomText.contains(specializationName)) {
                        score += 20;
                        reason = "Symptoms match " + doctor.getSpecialization().getName();
                    }
                    return new DoctorRecommendation(doctor, rating, availableSlots, score, reason);
                })
                .sorted(Comparator.comparingInt(DoctorRecommendation::getScore).reversed())
                .toList();
    }

    public List<Appointment> appointments(Long patientUserId) {
        return appointmentRepository.findByPatientIdOrderByCreatedAtDesc(patientUserId);
    }

    public List<WaitlistEntry> waitlist(Long patientUserId) {
        return waitlistEntryRepository.findByPatientIdOrderByCreatedAtDesc(patientUserId);
    }

    public List<PatientHistory> histories(Long patientUserId) {
        return patientHistoryRepository.findByPatientIdOrderByVisitedAtDesc(patientUserId);
    }

    public List<Prescription> prescriptions(Long patientUserId) {
        return prescriptionRepository.findByAppointmentPatientIdOrderByCreatedAtDesc(patientUserId);
    }

    @Transactional
    public void book(Long patientUserId, Long slotId, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Please enter appointment reason.");
        }
        TimeSlot slot = timeSlotRepository.findById(slotId)
                .orElseThrow(() -> new IllegalArgumentException("Selected slot not found."));
        if (slot.getStatus() != SlotStatus.AVAILABLE
                || appointmentRepository.existsBySlotIdAndStatusIn(slotId, BLOCKING_STATUSES)) {
            throw new IllegalArgumentException("This slot is already booked.");
        }
        User patient = userRepository.findById(patientUserId)
                .orElseThrow(() -> new IllegalArgumentException("Patient not found."));
        DoctorProfile doctorProfile = doctorProfileRepository.findByUserId(slot.getDoctor().getId())
                .orElseThrow(() -> new IllegalArgumentException("Doctor profile not found."));
        if (doctorProfile.getVerificationStatus() != VerificationStatus.APPROVED) {
            throw new IllegalArgumentException("Doctor is not available for booking.");
        }

        slot.setStatus(SlotStatus.BOOKED);
        Appointment appointment = new Appointment();
        appointment.setPatient(patient);
        appointment.setDoctor(slot.getDoctor());
        appointment.setSlot(slot);
        appointment.setReason(reason.trim());
        appointment.setFee(doctorProfile.getConsultationFee());
        appointmentRepository.save(appointment);

        notificationService.create(slot.getDoctor(), "New appointment request",
                patient.getName() + " booked a slot and is waiting for your approval.",
                NotificationType.APPOINTMENT);
        auditService.record(patient, "BOOK_APPOINTMENT", "Appointment", appointment.getId(),
                "Booked slot " + slot.getId() + " with Dr. " + slot.getDoctor().getName());
    }

    @Transactional
    public void joinWaitlist(Long patientUserId, Long doctorUserId, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Please enter appointment reason.");
        }
        if (waitlistEntryRepository.existsByPatientIdAndDoctorIdAndStatus(patientUserId, doctorUserId, WaitlistStatus.WAITING)) {
            throw new IllegalArgumentException("You are already waiting for this doctor.");
        }
        User patient = userRepository.findById(patientUserId)
                .orElseThrow(() -> new IllegalArgumentException("Patient not found."));
        User doctor = userRepository.findById(doctorUserId)
                .orElseThrow(() -> new IllegalArgumentException("Doctor not found."));
        DoctorProfile profile = doctorProfileRepository.findByUserId(doctorUserId)
                .orElseThrow(() -> new IllegalArgumentException("Doctor profile not found."));
        if (profile.getVerificationStatus() != VerificationStatus.APPROVED) {
            throw new IllegalArgumentException("Doctor is not available for waitlist.");
        }
        WaitlistEntry entry = new WaitlistEntry();
        entry.setPatient(patient);
        entry.setDoctor(doctor);
        entry.setReason(reason.trim());
        waitlistEntryRepository.save(entry);
        notificationService.create(doctor, "New waitlist request",
                patient.getName() + " joined your waitlist.", NotificationType.APPOINTMENT);
        auditService.record(patient, "JOIN_WAITLIST", "Doctor", doctorUserId,
                "Joined waitlist for Dr. " + doctor.getName());
    }

    @Transactional
    public void cancel(Long appointmentId, Long patientUserId) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new IllegalArgumentException("Appointment not found."));
        if (!appointment.getPatient().getId().equals(patientUserId)) {
            throw new IllegalArgumentException("You can only cancel your own appointment.");
        }
        if (appointment.getStatus() == AppointmentStatus.COMPLETED) {
            throw new IllegalArgumentException("Completed appointment cannot be cancelled.");
        }
        appointment.setStatus(AppointmentStatus.CANCELLED_BY_PATIENT);
        appointment.setUpdatedAt(LocalDateTime.now());
        appointment.getSlot().setStatus(SlotStatus.AVAILABLE);
        notifyNextWaitlistPatient(appointment.getDoctor(), appointment.getSlot());
        auditService.record(appointment.getPatient(), "CANCEL_APPOINTMENT", "Appointment", appointmentId,
                "Patient cancelled appointment.");
    }

    @Transactional
    public void review(Long appointmentId, Long patientUserId, Integer rating, String comment) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new IllegalArgumentException("Appointment not found."));
        if (!appointment.getPatient().getId().equals(patientUserId)) {
            throw new IllegalArgumentException("You can only review your own appointment.");
        }
        if (appointment.getStatus() != AppointmentStatus.COMPLETED) {
            throw new IllegalArgumentException("Review can be added only after appointment completion.");
        }
        if (reviewRepository.existsByAppointmentId(appointmentId)) {
            throw new IllegalArgumentException("Review already submitted.");
        }
        if (rating == null || rating < 1 || rating > 5) {
            throw new IllegalArgumentException("Rating must be between 1 and 5.");
        }

        Review review = new Review();
        review.setAppointment(appointment);
        review.setPatient(appointment.getPatient());
        review.setDoctor(appointment.getDoctor());
        review.setRating(rating);
        review.setComment(comment);
        reviewRepository.save(review);
    }

    public void notifyNextWaitlistPatient(User doctor, TimeSlot slot) {
        waitlistEntryRepository.findFirstByDoctorIdAndStatusOrderByCreatedAtAsc(doctor.getId(), WaitlistStatus.WAITING)
                .ifPresent(entry -> {
                    entry.setStatus(WaitlistStatus.NOTIFIED);
                    entry.setUpdatedAt(LocalDateTime.now());
                    notificationService.create(entry.getPatient(), "Slot available",
                            "A slot opened with Dr. " + doctor.getName() + " on " + slot.getSlotDate()
                                    + " at " + slot.getStartTime() + ". Book it before someone else does.",
                            NotificationType.APPOINTMENT);
                });
    }
}
