package com.nutcards.admin.service;

import com.nutcards.admin.entity.AuditLog;
import com.nutcards.admin.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** 审计日志：记录关键管理操作 */
@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public void record(String username, String action, String target, String detail) {
        AuditLog log = new AuditLog();
        log.setUsername(username);
        log.setAction(action);
        log.setTarget(target);
        log.setDetail(detail);
        auditLogRepository.save(log);
    }
}
