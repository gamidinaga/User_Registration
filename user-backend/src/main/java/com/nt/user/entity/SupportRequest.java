package com.nt.user.entity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

@Entity
@Table(name = "support_request")
public class SupportRequest {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "requester_user_id", nullable = false)
	private Integer requesterUserId;

	@Column(name = "requester_username", nullable = false, length = 100)
	private String requesterUsername;

	@Column(name = "subject", nullable = false, length = 120)
	private String subject;

	@Enumerated(EnumType.STRING)
	@Column(name = "request_status", nullable = false, length = 30)
	private SupportRequestStatus status;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	@OneToMany(mappedBy = "supportRequest", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("createdAt ASC, id ASC")
	private List<SupportRequestMessage> messages = new ArrayList<>();

	public Long getId() {
		return id;
	}

	public Integer getRequesterUserId() {
		return requesterUserId;
	}

	public void setRequesterUserId(Integer requesterUserId) {
		this.requesterUserId = requesterUserId;
	}

	public String getRequesterUsername() {
		return requesterUsername;
	}

	public void setRequesterUsername(String requesterUsername) {
		this.requesterUsername = requesterUsername;
	}

	public String getSubject() {
		return subject;
	}

	public void setSubject(String subject) {
		this.subject = subject;
	}

	public SupportRequestStatus getStatus() {
		return status;
	}

	public void setStatus(SupportRequestStatus status) {
		this.status = status;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(Instant createdAt) {
		this.createdAt = createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(Instant updatedAt) {
		this.updatedAt = updatedAt;
	}

	public List<SupportRequestMessage> getMessages() {
		return messages;
	}

	public void addMessage(SupportRequestMessage message) {
		message.setSupportRequest(this);
		messages.add(message);
	}
}