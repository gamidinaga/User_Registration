package com.nt.user.event;

import com.nt.user.entity.AccountNotificationType;

public record AccountNotificationEvent(int recipientUserId, AccountNotificationType type) {
}