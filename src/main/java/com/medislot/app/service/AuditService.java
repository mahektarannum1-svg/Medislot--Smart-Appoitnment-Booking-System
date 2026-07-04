package com.medislot.app.service;

import com.medislot.app.entity.AuditLog;
import com.medislot.app.entity.User;
import com.medislot.app.repository.AuditLogRepository;
import com.medislot.app.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;

    public AuditService(AuditLogRepository auditLogRepository, UserRepository userRepository) {
        this.auditLogRepository = auditLogRepository;
        this.userRepository = userRepository;
    }

    public void record(Long actorId, String action, String targetType, Object targetId, String details) {
        AuditLog log = new AuditLog();
        if (actorId != null) {
            userRepository.findById(actorId).ifPresent(log::setActor);
        }
        log.setAction(action);
        log.setTargetType(targetType);
        log.setTargetId(targetId == null ? null : String.valueOf(targetId));
        log.setDetails(details);
        auditLogRepository.save(log);
    }

    public void record(User actor, String action, String targetType, Object targetId, String details) {
        record(actor == null ? null : actor.getId(), action, targetType, targetId, details);
    }

    public List<AuditLog> recent() {
        return auditLogRepository.findTop50ByOrderByCreatedAtDesc();
    }
}
