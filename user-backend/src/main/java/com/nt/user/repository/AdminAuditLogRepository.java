package com.nt.user.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.nt.user.entity.AdminAuditLogEntry;

@Repository
public interface AdminAuditLogRepository extends JpaRepository<AdminAuditLogEntry, Long> {

	Page<AdminAuditLogEntry> findAllByOrderByOccurredAtDescIdDesc(Pageable pageable);

	Page<AdminAuditLogEntry> findByTargetUserIdOrderByOccurredAtDescIdDesc(Integer targetUserId, Pageable pageable);
}