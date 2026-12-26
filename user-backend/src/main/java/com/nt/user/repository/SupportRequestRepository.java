package com.nt.user.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.nt.user.entity.SupportRequest;
import com.nt.user.entity.SupportRequestStatus;

@Repository
public interface SupportRequestRepository extends JpaRepository<SupportRequest, Long> {

	Page<SupportRequest> findAllByRequesterUserIdOrderByUpdatedAtDescIdDesc(Integer requesterUserId, Pageable pageable);

	Page<SupportRequest> findAllByOrderByUpdatedAtDescIdDesc(Pageable pageable);

	Page<SupportRequest> findByStatusOrderByUpdatedAtDescIdDesc(SupportRequestStatus status, Pageable pageable);

	Optional<SupportRequest> findByIdAndRequesterUserId(Long id, Integer requesterUserId);

	long deleteAllByRequesterUserId(Integer requesterUserId);
}