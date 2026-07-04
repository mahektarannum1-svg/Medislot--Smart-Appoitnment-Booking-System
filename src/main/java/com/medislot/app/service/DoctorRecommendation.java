package com.medislot.app.service;

import com.medislot.app.entity.DoctorProfile;

public class DoctorRecommendation {

    private final DoctorProfile doctor;
    private final double averageRating;
    private final long availableSlots;
    private final int score;
    private final String reason;

    public DoctorRecommendation(DoctorProfile doctor, double averageRating, long availableSlots, int score, String reason) {
        this.doctor = doctor;
        this.averageRating = averageRating;
        this.availableSlots = availableSlots;
        this.score = score;
        this.reason = reason;
    }

    public DoctorProfile getDoctor() { return doctor; }
    public double getAverageRating() { return averageRating; }
    public long getAvailableSlots() { return availableSlots; }
    public int getScore() { return score; }
    public String getReason() { return reason; }
}
