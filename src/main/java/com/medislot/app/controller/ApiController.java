package com.medislot.app.controller;

import com.medislot.app.repository.AppointmentRepository;
import com.medislot.app.repository.DoctorProfileRepository;
import com.medislot.app.repository.TimeSlotRepository;
import com.medislot.app.service.PatientService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api")
@Tag(name = "MediSlot API")
public class ApiController {

    private final PatientService patientService;
    private final DoctorProfileRepository doctorProfileRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final AppointmentRepository appointmentRepository;

    public ApiController(
            PatientService patientService,
            DoctorProfileRepository doctorProfileRepository,
            TimeSlotRepository timeSlotRepository,
            AppointmentRepository appointmentRepository
    ) {
        this.patientService = patientService;
        this.doctorProfileRepository = doctorProfileRepository;
        this.timeSlotRepository = timeSlotRepository;
        this.appointmentRepository = appointmentRepository;
    }

    @Operation(summary = "Rank verified doctors by city, specialization, symptoms, reviews, and availability")
    @GetMapping("/patient/recommendations")
    public Object recommendations(
            @RequestParam(required = false) Long specializationId,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String symptoms
    ) {
        return patientService.recommendations(specializationId, city, symptoms);
    }

    @Operation(summary = "Admin dashboard statistics")
    @GetMapping("/admin/analytics")
    public Map<String, Object> analytics() {
        return Map.of(
                "doctors", doctorProfileRepository.count(),
                "slots", timeSlotRepository.count(),
                "appointments", appointmentRepository.count()
        );
    }
}
