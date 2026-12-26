package com.nt.user.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.nt.user.entity.UserNotification;

public interface UserNotificationRepository extends JpaRepository<UserNotification, Long> {

	List<UserNotification> findAllByRecipient_IdOrderByCreatedAtDesc(int recipientUserId);

	List<UserNotification> findAllByRecipient_IdAndReadAtIsNullOrderByCreatedAtDesc(int recipientUserId);

	Optional<UserNotification> findByIdAndRecipient_Id(Long id, int recipientUserId);

	long countByRecipient_IdAndReadAtIsNull(int recipientUserId);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("update UserNotification n set n.readAt = :readAt where n.recipient.id = :recipientUserId and n.readAt is null")
	int markAllUnreadAsRead(@Param("recipientUserId") int recipientUserId, @Param("readAt") java.time.Instant readAt);
}