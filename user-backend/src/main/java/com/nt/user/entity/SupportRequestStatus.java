package com.nt.user.entity;

public enum SupportRequestStatus {
	OPEN,
	IN_PROGRESS,
	WAITING_FOR_USER,
	RESOLVED,
	CLOSED;

	public boolean canTransitionTo(SupportRequestStatus nextStatus) {
		if (nextStatus == this) {
			return true;
		}
		return switch (this) {
			case OPEN -> true;
			case IN_PROGRESS -> nextStatus == WAITING_FOR_USER || nextStatus == RESOLVED || nextStatus == CLOSED;
			case WAITING_FOR_USER -> nextStatus == IN_PROGRESS || nextStatus == RESOLVED || nextStatus == CLOSED;
			case RESOLVED -> nextStatus == IN_PROGRESS || nextStatus == WAITING_FOR_USER || nextStatus == CLOSED;
			case CLOSED -> nextStatus == IN_PROGRESS;
		};
	}
}