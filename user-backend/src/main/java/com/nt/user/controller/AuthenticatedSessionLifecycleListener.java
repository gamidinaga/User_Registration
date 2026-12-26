package com.nt.user.controller;

import com.nt.user.service.SessionService;

import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionListener;

public class AuthenticatedSessionLifecycleListener implements HttpSessionListener {

	private final SessionService sessionService;

	public AuthenticatedSessionLifecycleListener(SessionService sessionService) {
		this.sessionService = sessionService;
	}

	@Override
	public void sessionDestroyed(HttpSessionEvent event) {
		sessionService.handleSessionDestroyed(event.getSession());
	}
}