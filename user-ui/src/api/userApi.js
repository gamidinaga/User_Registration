const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api/v1';

const ENDPOINTS = {
    users: import.meta.env.VITE_USERS_ENDPOINT || '/users',
    login: import.meta.env.VITE_LOGIN_ENDPOINT || '/auth/login',
    session: import.meta.env.VITE_SESSION_ENDPOINT || '/auth/session',
    activity: import.meta.env.VITE_SESSION_ACTIVITY_ENDPOINT || '/auth/activity',
    logout: import.meta.env.VITE_LOGOUT_ENDPOINT || '/auth/logout',
    userById: import.meta.env.VITE_USER_BY_ID_ENDPOINT || '/users/{id}',
    userRole: import.meta.env.VITE_USER_ROLE_ENDPOINT || '/users/{id}/role',
    verifyEmail: import.meta.env.VITE_VERIFY_EMAIL_ENDPOINT || '/users/verify-email',
    countries: import.meta.env.VITE_COUNTRIES_ENDPOINT || '/countries',
    states: import.meta.env.VITE_STATES_ENDPOINT || '/states',
    languages: import.meta.env.VITE_LANGUAGES_ENDPOINT || '/languages',
    profile: import.meta.env.VITE_PROFILE_ENDPOINT || '/users/me',
    passwordChange: import.meta.env.VITE_PASSWORD_CHANGE_ENDPOINT || '/auth/password/change',
    passwordResetRequest: import.meta.env.VITE_PASSWORD_RESET_REQUEST_ENDPOINT || '/auth/password-reset/request',
    passwordResetConfirm: import.meta.env.VITE_PASSWORD_RESET_CONFIRM_ENDPOINT || '/auth/password-reset/confirm',
    userAdminActivate: import.meta.env.VITE_USER_ADMIN_ACTIVATE_ENDPOINT || '/users/{id}/admin-activate',
    notifications: import.meta.env.VITE_NOTIFICATIONS_ENDPOINT || '/notifications',
    notificationUnreadCount: import.meta.env.VITE_NOTIFICATION_UNREAD_COUNT_ENDPOINT || '/notifications/unread-count',
    notificationRead: import.meta.env.VITE_NOTIFICATION_READ_ENDPOINT || '/notifications/{id}/read',
    notificationsReadAll: import.meta.env.VITE_NOTIFICATIONS_READ_ALL_ENDPOINT || '/notifications/read-all',
    sessionHistory: import.meta.env.VITE_SESSION_HISTORY_ENDPOINT || '/auth/sessions',
    sessionRevoke: import.meta.env.VITE_SESSION_REVOKE_ENDPOINT || '/auth/sessions/{id}/revoke',
    userSessionHistory: import.meta.env.VITE_USER_SESSION_HISTORY_ENDPOINT || '/users/{id}/sessions',
    adminAuditLogs: import.meta.env.VITE_ADMIN_AUDIT_LOGS_ENDPOINT || '/admin/audit-logs',
    supportRequests: import.meta.env.VITE_SUPPORT_REQUESTS_ENDPOINT || '/support/requests',
    supportRequest: import.meta.env.VITE_SUPPORT_REQUEST_ENDPOINT || '/support/requests/{id}',
    supportRequestMessages: import.meta.env.VITE_SUPPORT_REQUEST_MESSAGES_ENDPOINT || '/support/requests/{id}/messages',
    adminSupportRequests: import.meta.env.VITE_ADMIN_SUPPORT_REQUESTS_ENDPOINT || '/admin/support/requests',
    adminSupportRequest: import.meta.env.VITE_ADMIN_SUPPORT_REQUEST_ENDPOINT || '/admin/support/requests/{id}',
    adminSupportMessages: import.meta.env.VITE_ADMIN_SUPPORT_MESSAGES_ENDPOINT || '/admin/support/requests/{id}/messages',
    adminSupportStatus: import.meta.env.VITE_ADMIN_SUPPORT_STATUS_ENDPOINT || '/admin/support/requests/{id}/status',
    myPreferences: import.meta.env.VITE_MY_PREFERENCES_ENDPOINT || '/users/me/preferences',
};

let sessionCsrfToken = '';
let accessToken = '';

export function setSessionCsrfToken(token) {
    sessionCsrfToken = token || '';
}

export function setAccessToken(token) {
    accessToken = token || '';
}

// Replaces {key} placeholders in any endpoint template using regex
function buildEndpoint(template, params = {}) {
    return template.replace(/\{(\w+)\}/g, (_, key) => {
        if (params[key] === undefined || params[key] === null) {
            throw new Error(`Missing required URL parameter: ${key}`);
        }
        return encodeURIComponent(params[key]);
    });
}

async function request(endpoint, options = {}, { publicRequest = false, omitAccessToken = false } = {}) {
    const { headers: optionHeaders, ...fetchOptions } = options;
    const method = (fetchOptions.method || 'GET').toUpperCase();
    const headers = {
        'Content-Type': 'application/json',
        ...optionHeaders,
    };
    if (!publicRequest && !omitAccessToken && accessToken && endpoint !== ENDPOINTS.login) {
        headers.Authorization = `Bearer ${accessToken}`;
    }
    if (!publicRequest && !['GET', 'HEAD', 'OPTIONS'].includes(method) && sessionCsrfToken && endpoint !== ENDPOINTS.login) {
        headers['X-CSRF-TOKEN'] = sessionCsrfToken;
    }

    const response = await fetch(`${API_BASE_URL}${endpoint}`, {
        ...fetchOptions,
        credentials: 'include',
        headers,
    });

    const payload = await response.json();

    if (!response.ok || payload.status !== 'SUCCESS') {
        const error = new Error(payload.message || 'Request failed');
        error.fieldErrors = payload.errors || {};
        error.status = response.status;
        throw error;
    }

    return payload;
}

export const userApi = {
    getCountries: () => request(ENDPOINTS.countries),
    getStates: () => request(ENDPOINTS.states),
    getLanguages: () => request(ENDPOINTS.languages),
    registerUser: (userData) =>
        request(ENDPOINTS.users, {
            method: 'POST',
            body: JSON.stringify(userData),
        }),
    login: async (credentials) => {
        setAccessToken('');
        const response = await request(ENDPOINTS.login, {
            method: 'POST',
            body: JSON.stringify(credentials),
        });
        setAccessToken(response.data.accessToken);
        return response;
    },
    getSession: async ({ omitAccessToken = false } = {}) => {
        const response = await request(ENDPOINTS.session, {}, { omitAccessToken });
        setAccessToken(response.data.accessToken);
        return response;
    },
    getMyProfile: () => request(ENDPOINTS.profile),
    updateMyProfile: async (profile) => {
        const response = await request(ENDPOINTS.profile, {
            method: 'PUT',
            body: JSON.stringify(profile),
        });
        try {
            const sessionResponse = await userApi.getSession({ omitAccessToken: true });
            return { ...response, profile: response.data, session: sessionResponse.data };
        } catch (error) {
            error.profileUpdated = true;
            error.updatedProfile = response.data;
            throw error;
        }
    },
    changePassword: (passwordData) =>
        request(ENDPOINTS.passwordChange, {
            method: 'POST',
            body: JSON.stringify(passwordData),
        }),
    requestPasswordReset: (resetRequest) =>
        request(ENDPOINTS.passwordResetRequest, {
            method: 'POST',
            body: JSON.stringify(resetRequest),
        }, { publicRequest: true }),
    confirmPasswordReset: (resetConfirmation) =>
        request(ENDPOINTS.passwordResetConfirm, {
            method: 'POST',
            body: JSON.stringify(resetConfirmation),
        }, { publicRequest: true }),
    getNotifications: ({ unreadOnly = false } = {}) =>
        request(`${ENDPOINTS.notifications}${unreadOnly ? '?unreadOnly=true' : ''}`),
    getUnreadNotificationCount: () => request(ENDPOINTS.notificationUnreadCount),
    markNotificationRead: (id) =>
        request(buildEndpoint(ENDPOINTS.notificationRead, { id }), { method: 'PATCH' }),
    markAllNotificationsRead: () => request(ENDPOINTS.notificationsReadAll, { method: 'PATCH' }),
    getMySessionHistory: () => request(ENDPOINTS.sessionHistory),
    revokeSession: (id) =>
        request(buildEndpoint(ENDPOINTS.sessionRevoke, { id }), { method: 'PATCH' }),
    getUserSessionHistory: (id) =>
        request(buildEndpoint(ENDPOINTS.userSessionHistory, { id })),
    getAdminAuditLogs: ({ page = 0, size = 20 } = {}) => {
        const query = new URLSearchParams({ page: String(page), size: String(size) });
        return request(`${ENDPOINTS.adminAuditLogs}?${query.toString()}`);
    },
    getSupportRequests: ({ page = 0, size = 20 } = {}) => {
        const query = new URLSearchParams({ page: String(page), size: String(size) });
        return request(`${ENDPOINTS.supportRequests}?${query.toString()}`);
    },
    createSupportRequest: (data) => request(ENDPOINTS.supportRequests, {
        method: 'POST',
        body: JSON.stringify(data),
    }),
    getSupportRequest: (id) => request(buildEndpoint(ENDPOINTS.supportRequest, { id })),
    replyToSupportRequest: (id, message) => request(buildEndpoint(ENDPOINTS.supportRequestMessages, { id }), {
        method: 'POST',
        body: JSON.stringify({ message }),
    }),
    getAdminSupportRequests: ({ status, page = 0, size = 20 } = {}) => {
        const query = new URLSearchParams({ page: String(page), size: String(size) });
        if (status) query.set('status', status);
        return request(`${ENDPOINTS.adminSupportRequests}?${query.toString()}`);
    },
    getAdminSupportRequest: (id) => request(buildEndpoint(ENDPOINTS.adminSupportRequest, { id })),
    replyAsAdminToSupportRequest: (id, message) => request(buildEndpoint(ENDPOINTS.adminSupportMessages, { id }), {
        method: 'POST',
        body: JSON.stringify({ message }),
    }),
    updateSupportRequestStatus: (id, status) => request(buildEndpoint(ENDPOINTS.adminSupportStatus, { id }), {
        method: 'PATCH',
        body: JSON.stringify({ status }),
    }),
    getMyPreferences: () => request(ENDPOINTS.myPreferences),
    updateMyPreferences: (preferences) => request(ENDPOINTS.myPreferences, {
        method: 'PUT',
        body: JSON.stringify(preferences),
    }),
    recordSessionActivity: async () => {
        const response = await request(ENDPOINTS.activity, { method: 'POST' });
        setAccessToken(response.data.accessToken);
        return response;
    },
    logout: async () => {
        try {
            return await request(ENDPOINTS.logout, { method: 'POST' });
        } finally {
            setAccessToken('');
            setSessionCsrfToken('');
        }
    },
    getAllUsers: () => request(ENDPOINTS.users),
    getUserById: (id) => request(buildEndpoint(ENDPOINTS.userById, { id })),
    assignAdminRole: (id) =>
        request(buildEndpoint(ENDPOINTS.userRole, { id }), {
            method: 'PATCH',
            body: JSON.stringify({ role: 'ADMIN' }),
        }),
    adminActivateUser: (id) =>
        request(buildEndpoint(ENDPOINTS.userAdminActivate, { id }), { method: 'PATCH' }),
    updateUser: (id, userData) =>
        request(buildEndpoint(ENDPOINTS.userById, { id }), {
            method: 'PUT',
            body: JSON.stringify(userData),
        }),
    deleteUser: (id) =>
        request(buildEndpoint(ENDPOINTS.userById, { id }), {
            method: 'DELETE',
        }),
    verifyEmail: (verification) =>
        request(ENDPOINTS.verifyEmail, {
            method: 'POST',
            body: JSON.stringify(verification),
        }),
};
