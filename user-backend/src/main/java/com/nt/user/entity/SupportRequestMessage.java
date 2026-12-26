package com.nt.user.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "support_request_message")
public class SupportRequestMessage {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "support_request_id", nullable = false)
	private SupportRequest supportRequest;

	@Column(name = "author_user_id")
	private Integer authorUserId;

	@Column(name = "author_username", nullable = false, length = 100)
	private String authorUsername;

	@Enumerated(EnumType.STRING)
	@Column(name = "author_role", nullable = false, length = 20)
	private UserRole authorRole;

	@Column(name = "message", nullable = false, length = 4000)
	private String message;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	public Long getId() {
		return id;
	}

	public SupportRequest getSupportRequest() {
		return supportRequest;
	}

	public void setSupportRequest(SupportRequest supportRequest) {
		this.supportRequest = supportRequest;
	}

	public Integer getAuthorUserId() {
		return authorUserId;
	}

	public void setAuthorUserId(Integer authorUserId) {
		this.authorUserId = authorUserId;
	}

	public String getAuthorUsername() {
		return authorUsername;
	}

	public void setAuthorUsername(String authorUsername) {
		this.authorUsername = authorUsername;
	}

	public UserRole getAuthorRole() {
		return authorRole;
	}

	public void setAuthorRole(UserRole authorRole) {
		this.authorRole = authorRole;
	}

	public String getMessage() {
		return message;
	}

	public void setMessage(String message) {
		this.message = message;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(Instant createdAt) {
		this.createdAt = createdAt;
	}
}