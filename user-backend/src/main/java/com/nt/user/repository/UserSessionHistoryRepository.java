package com.nt.user.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.nt.user.entity.UserSessionHistory;

@Repository
public interface UserSessionHistoryRepository extends JpaRepository<UserSessionHistory, Long> {

	List<UserSessionHistory> findTop25ByUserIdOrderByStartedAtDesc(Integer userId);

	List<UserSessionHistory> findTop25ByUsernameIgnoreCaseOrderByStartedAtDesc(String username);

	Optional<UserSessionHistory> findByIdAndUserId(Long id, Integer userId);

	Optional<UserSessionHistory> findByIdAndUsernameIgnoreCase(Long id, String username);
}