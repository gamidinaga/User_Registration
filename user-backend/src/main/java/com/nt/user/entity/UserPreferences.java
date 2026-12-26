package com.nt.user.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "user_preferences")
public class UserPreferences {

	@Id
	@Column(name = "user_id")
	private Integer userId;

	@Column(name = "show_unread_badge", nullable = false)
	private boolean showUnreadBadge = true;

	@Column(name = "compact_layout", nullable = false)
	private boolean compactLayout;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	public Integer getUserId() {
		return userId;
	}

	public void setUserId(Integer userId) {
		this.userId = userId;
	}

	public boolean isShowUnreadBadge() {
		return showUnreadBadge;
	}

	public void setShowUnreadBadge(boolean showUnreadBadge) {
		this.showUnreadBadge = showUnreadBadge;
	}

	public boolean isCompactLayout() {
		return compactLayout;
	}

	public void setCompactLayout(boolean compactLayout) {
		this.compactLayout = compactLayout;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(Instant updatedAt) {
		this.updatedAt = updatedAt;
	}
}