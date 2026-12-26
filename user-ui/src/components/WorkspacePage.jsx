import { useEffect, useState } from 'react';
import { userApi } from '../api/userApi';
import { downloadCsv } from '../csvExport';
import AdminUserEditor from './AdminUserEditor';
import AuditLogPage from './AuditLogPage';
import NotificationsInbox from './NotificationsInbox';
import SessionHistoryPanel from './SessionHistoryPanel';
import SupportCenterPage from './SupportCenterPage';

export default function WorkspacePage({
    page,
    user,
    loginMessage,
    isAdmin,
    onNavigate,
    sessionExpiresAt,
    onRefreshSession,
    refreshingSession,
    onProfileUpdated,
    onUnreadCountChanged,
    preferences,
    onPreferencesChanged,
}) {
    const [directory, setDirectory] = useState({ loaded: false, users: [], error: '' });
    const [detailError, setDetailError] = useState('');
    const [selectedUser, setSelectedUser] = useState(null);
    const [selectedUserSessions, setSelectedUserSessions] = useState({ userId: null, data: [], loading: false, error: '' });
    const [userSessions, setUserSessions] = useState({ data: [], loading: false, error: '', message: '', revokingId: null });
    const [editorUser, setEditorUser] = useState(null);
    const [loadingUserId, setLoadingUserId] = useState(null);
    const [updatingRoleUserId, setUpdatingRoleUserId] = useState(null);
    const [deletingUserId, setDeletingUserId] = useState(null);
    const [activatingUserId, setActivatingUserId] = useState(null);
    const [searchText, setSearchText] = useState('');
    const [roleFilter, setRoleFilter] = useState('ALL');
    const [roleActionMessage, setRoleActionMessage] = useState('');
    const [directoryActionMessage, setDirectoryActionMessage] = useState('');
    const [sessionRefreshMessage, setSessionRefreshMessage] = useState('');
    const [profileState, setProfileState] = useState({ loaded: false, loading: false, data: null, error: '' });
    const [editingProfile, setEditingProfile] = useState(false);
    const [profileFormData, setProfileFormData] = useState({ username: '', email: '', phone: '' });
    const [profileSaving, setProfileSaving] = useState(false);
    const [profileActionError, setProfileActionError] = useState('');
    const [profileMessage, setProfileMessage] = useState('');
    const [profileFieldErrors, setProfileFieldErrors] = useState({});
    const [passwordFormData, setPasswordFormData] = useState({ currentPassword: '', newPassword: '' });
    const [passwordSaving, setPasswordSaving] = useState(false);
    const [passwordError, setPasswordError] = useState('');
    const [passwordMessage, setPasswordMessage] = useState('');
    const [passwordFieldErrors, setPasswordFieldErrors] = useState({});
    const [preferencesDraft, setPreferencesDraft] = useState(null);
    const [preferencesSaving, setPreferencesSaving] = useState(false);
    const [preferencesError, setPreferencesError] = useState('');
    const [preferencesMessage, setPreferencesMessage] = useState('');
    const loadingUsers = page === 'users' && isAdmin && !directory.loaded;
    const directoryError = directory.error || detailError;
    const isConfiguredSuperAdmin = isAdmin && !user.email;
    const preferenceValues = preferencesDraft || preferences || { showUnreadBadge: true, compactLayout: false };

    useEffect(() => {
        if (page !== 'users' || !isAdmin || directory.loaded) return undefined;

        let current = true;
        userApi.getAllUsers()
            .then((response) => {
                if (current) {
                    setDirectory({ loaded: true, users: response.data || [], error: '' });
                }
            })
            .catch((error) => {
                if (current) {
                    setDirectory({
                        loaded: true,
                        users: [],
                        error: error.message || 'Could not load the user directory.',
                    });
                }
            });

        return () => {
            current = false;
        };
    }, [directory.loaded, isAdmin, page]);

    useEffect(() => {
        if (page !== 'settings' || profileState.loaded) return undefined;
        if (isConfiguredSuperAdmin) {
            setProfileState({ loaded: true, loading: false, data: null, error: '' });
            return undefined;
        }

        let current = true;
        setProfileState((previous) => ({ ...previous, loading: true, error: '' }));
        userApi.getMyProfile()
            .then((response) => {
                if (current) {
                    setProfileState({ loaded: true, loading: false, data: response.data, error: '' });
                }
            })
            .catch((error) => {
                if (current) {
                    setProfileState({
                        loaded: true,
                        loading: false,
                        data: null,
                        error: error.message || 'Could not load your profile.',
                    });
                }
            });

        return () => {
            current = false;
        };
    }, [isConfiguredSuperAdmin, page, profileState.loaded]);

    useEffect(() => {
        if (page !== 'settings') return undefined;

        let current = true;
        setUserSessions((previous) => ({ ...previous, loading: true, error: '', message: '' }));
        userApi.getMySessionHistory()
            .then((response) => {
                if (current) {
                    setUserSessions((previous) => ({
                        ...previous,
                        data: response.data || [],
                        loading: false,
                        error: '',
                    }));
                }
            })
            .catch((error) => {
                if (current) {
                    setUserSessions((previous) => ({
                        ...previous,
                        loading: false,
                        error: error.message || 'Could not load session history.',
                    }));
                }
            });

        return () => {
            current = false;
        };
    }, [page]);

    const showUserDetails = async (userId) => {
        setLoadingUserId(userId);
        setDetailError('');
        setEditorUser(null);
        setSelectedUser(null);
        setSelectedUserSessions({ userId, data: [], loading: true, error: '' });
        try {
            const response = await userApi.getUserById(userId);
            setSelectedUser(response.data);
            try {
                const sessionsResponse = await userApi.getUserSessionHistory(userId);
                setSelectedUserSessions({ userId, data: sessionsResponse.data || [], loading: false, error: '' });
            } catch (error) {
                setSelectedUserSessions({
                    userId,
                    data: [],
                    loading: false,
                    error: error.message || 'Could not load this user’s session history.',
                });
            }
        } catch (error) {
            setDetailError(error.message || 'Could not load user details.');
            setSelectedUserSessions({ userId: null, data: [], loading: false, error: '' });
        } finally {
            setLoadingUserId(null);
        }
    };

    const revokeUserSession = async (sessionId) => {
        if (!window.confirm('Revoke this other active session?')) return;
        setUserSessions((previous) => ({ ...previous, revokingId: sessionId, error: '', message: '' }));
        try {
            const response = await userApi.revokeSession(sessionId);
            const endedAt = new Date().toISOString();
            setUserSessions((previous) => ({
                ...previous,
                data: previous.data.map((session) => (
                    session.id === sessionId
                        ? { ...session, status: 'REVOKED', endedAt }
                        : session
                )),
                message: response.message || 'Session revoked successfully.',
            }));
        } catch (error) {
            setUserSessions((previous) => ({
                ...previous,
                error: error.message || 'Could not revoke this session.',
            }));
        } finally {
            setUserSessions((previous) => ({ ...previous, revokingId: null }));
        }
    };

    const editUserProfile = async (userId) => {
        setLoadingUserId(userId);
        setDetailError('');
        setDirectoryActionMessage('');
        setSelectedUser(null);
        setEditorUser(null);
        try {
            const response = await userApi.getUserById(userId);
            setEditorUser(response.data);
        } catch (error) {
            setDetailError(error.message || 'Could not load this profile for editing.');
        } finally {
            setLoadingUserId(null);
        }
    };

    const handleUserUpdated = (updatedUser, summary) => {
        setDirectory((current) => ({
            ...current,
            users: current.users.map((userEntry) => (
                userEntry.userid === updatedUser.userid
                    ? {
                        ...userEntry,
                        firstName: updatedUser.firstName,
                        lastName: updatedUser.lastName,
                        email: summary.email,
                        username: summary.username,
                    }
                    : userEntry
            )),
        }));
        setSelectedUser(updatedUser);
        setEditorUser(null);
        setDirectoryActionMessage(`${summary.username} was updated successfully.`);
    };

    const deleteUserAccount = async (registeredUser) => {
        const displayName = registeredUser.username || [registeredUser.firstName, registeredUser.lastName].filter(Boolean).join(' ');
        if (registeredUser.username?.toLowerCase() === user.username?.toLowerCase()) return;
        if (!window.confirm(`Permanently delete ${displayName}'s account? This cannot be undone.`)) return;

        setDeletingUserId(registeredUser.userid);
        setDetailError('');
        setDirectoryActionMessage('');
        try {
            await userApi.deleteUser(registeredUser.userid);
            setDirectory((current) => ({
                ...current,
                users: current.users.filter((userEntry) => userEntry.userid !== registeredUser.userid),
            }));
            if (selectedUser?.userid === registeredUser.userid) setSelectedUser(null);
            if (selectedUser?.userid === registeredUser.userid) {
                setSelectedUserSessions({ userId: null, data: [], loading: false, error: '' });
            }
            if (editorUser?.userid === registeredUser.userid) setEditorUser(null);
            setDirectoryActionMessage(`${displayName}'s account was deleted.`);
        } catch (error) {
            setDetailError(error.message || 'Could not delete this account.');
        } finally {
            setDeletingUserId(null);
        }
    };

    const filteredUsers = directory.users.filter((registeredUser) => {
        const matchesRole = roleFilter === 'ALL' || (registeredUser.role || 'USER') === roleFilter;
        const searchValue = [
            registeredUser.firstName,
            registeredUser.lastName,
            registeredUser.username,
            registeredUser.email,
        ].filter(Boolean).join(' ').toLowerCase();
        return matchesRole && searchValue.includes(searchText.trim().toLowerCase());
    });

    const exportFilteredUsers = () => {
        const headers = ['First name', 'Last name', 'Username', 'Email', 'Role', 'Status'];
        const rows = filteredUsers.map((registeredUser) => [
            registeredUser.firstName,
            registeredUser.lastName,
            registeredUser.username,
            registeredUser.email,
            registeredUser.role || 'USER',
            registeredUser.userStatus || 'Unknown',
        ]);
        downloadCsv(`user-directory-${new Date().toISOString().slice(0, 10)}.csv`, headers, rows);
        setDirectoryActionMessage(`${filteredUsers.length} filtered accounts were exported as CSV.`);
    };

    const exportMyProfile = () => {
        const profile = profileState.data;
        if (!profile) return;

        const rows = [
            ['User ID', profile.userid],
            ['First name', profile.firstName],
            ['Last name', profile.lastName],
            ['Username', profile.username],
            ['Email', profile.email],
            ['Phone', profile.phone],
            ['Date of birth', profile.dob],
            ['Address', profile.address],
            ['State', profile.stateCode],
            ['Country', profile.countryCode],
            ['Gender', profile.gender],
            ['Preferred languages', profile.langDesc || profile.langId],
            ['Role', profile.role || user.role],
            ['Account status', profile.userStatus],
        ];
        downloadCsv(`my-account-${new Date().toISOString().slice(0, 10)}.csv`, ['Field', 'Value'], rows);
        setProfileMessage('Your account details were downloaded as a CSV file.');
    };

    const promoteUserToAdmin = async (registeredUser) => {
        setUpdatingRoleUserId(registeredUser.userid);
        setDetailError('');
        setRoleActionMessage('');
        try {
            const response = await userApi.assignAdminRole(registeredUser.userid);
            setDirectory((current) => ({
                ...current,
                users: current.users.map((userEntry) => (
                    userEntry.userid === registeredUser.userid
                        ? { ...userEntry, role: response.data.role }
                        : userEntry
                )),
            }));
            setRoleActionMessage(`${response.data.username} is now an administrator. The change takes effect at their next login.`);
        } catch (error) {
            setDetailError(error.message || 'Could not assign the administrator role.');
        } finally {
            setUpdatingRoleUserId(null);
        }
    };

    const activateRegisteredUser = async (registeredUser) => {
        if (registeredUser.userStatus !== 'CREATED') return;
        const displayName = registeredUser.username || [registeredUser.firstName, registeredUser.lastName].filter(Boolean).join(' ');
        if (!window.confirm(`Activate ${displayName}'s registered account?`)) return;

        setActivatingUserId(registeredUser.userid);
        setDetailError('');
        setDirectoryActionMessage('');
        try {
            const response = await userApi.adminActivateUser(registeredUser.userid);
            const userStatus = response.data?.userStatus || 'ACTIVE';
            setDirectory((current) => ({
                ...current,
                users: current.users.map((userEntry) => (
                    userEntry.userid === registeredUser.userid ? { ...userEntry, userStatus } : userEntry
                )),
            }));
            setSelectedUser((selected) => (
                selected?.userid === registeredUser.userid ? { ...selected, userStatus } : selected
            ));
            setDirectoryActionMessage(`${displayName}'s account was activated.`);
        } catch (error) {
            setDetailError(error.message || 'Could not activate this account.');
        } finally {
            setActivatingUserId(null);
        }
    };

    const beginProfileEdit = () => {
        const profile = profileState.data;
        setProfileFormData({
            username: profile.username || '',
            email: profile.email || '',
            phone: profile.phone || '',
        });
        setProfileFieldErrors({});
        setProfileActionError('');
        setProfileMessage('');
        setEditingProfile(true);
    };

    const handleProfileSubmit = async (event) => {
        event.preventDefault();
        const nextErrors = {};
        if (!profileFormData.username.trim()) nextErrors.username = 'Enter a username.';
        if (!profileFormData.email.trim()) nextErrors.email = 'Enter an email address.';
        else if (!event.currentTarget.elements.email.validity.valid) nextErrors.email = 'Enter a valid email address.';
        setProfileFieldErrors(nextErrors);
        setProfileActionError('');
        setProfileMessage('');
        if (Object.keys(nextErrors).length > 0) return;

        const payload = {
            username: profileFormData.username.trim(),
            email: profileFormData.email.trim(),
            phone: profileFormData.phone.trim(),
        };
        setProfileSaving(true);
        try {
            const response = await userApi.updateMyProfile(payload);
            setProfileState((previous) => ({
                ...previous,
                data: { ...previous.data, ...response.profile },
            }));
            onProfileUpdated(response.session);
            setEditingProfile(false);
            setProfileMessage('Your profile was updated and your session refreshed.');
        } catch (error) {
            if (error.profileUpdated) {
                setProfileState((previous) => ({
                    ...previous,
                    data: { ...previous.data, ...error.updatedProfile, ...payload },
                }));
                setProfileMessage('Your profile was saved, but the session could not be refreshed. Sign in again to refresh your identity.');
            }
            setProfileActionError(error.message || 'Could not update your profile.');
            setProfileFieldErrors(error.fieldErrors || {});
        } finally {
            setProfileSaving(false);
        }
    };

    const handlePasswordSubmit = async (event) => {
        event.preventDefault();
        const nextErrors = {};
        if (!passwordFormData.currentPassword) nextErrors.currentPassword = 'Enter your current password.';
        if (!passwordFormData.newPassword) nextErrors.newPassword = 'Enter a new password.';
        setPasswordFieldErrors(nextErrors);
        setPasswordError('');
        setPasswordMessage('');
        if (Object.keys(nextErrors).length > 0) return;

        setPasswordSaving(true);
        try {
            const response = await userApi.changePassword(passwordFormData);
            setPasswordFormData({ currentPassword: '', newPassword: '' });
            setPasswordMessage(response.message || 'Your password was changed successfully.');
        } catch (error) {
            setPasswordError(error.message || 'Could not change your password.');
            setPasswordFieldErrors(error.fieldErrors || {});
            setPasswordFormData({ currentPassword: '', newPassword: '' });
        } finally {
            setPasswordSaving(false);
        }
    };

    const handlePreferencesSubmit = async (event) => {
        event.preventDefault();
        setPreferencesSaving(true);
        setPreferencesError('');
        setPreferencesMessage('');
        try {
            const response = await userApi.updateMyPreferences(preferenceValues);
            onPreferencesChanged(response.data);
            setPreferencesDraft(null);
            setPreferencesMessage(response.message || 'Preferences saved.');
        } catch (error) {
            setPreferencesError(error.message || 'Could not save your preferences.');
        } finally {
            setPreferencesSaving(false);
        }
    };

    if (page === 'notifications') {
        return <NotificationsInbox onUnreadCountChanged={onUnreadCountChanged} />;
    }

    if (page === 'audit') {
        if (!isAdmin) return <p className="banner banner-error" role="alert">This page is available to administrators only.</p>;
        return <AuditLogPage />;
    }

    if (page === 'support') {
        return <SupportCenterPage isAdmin={isAdmin} canSubmitRequests={!isConfiguredSuperAdmin} />;
    }

    if (page === 'users') {
        if (!isAdmin) return null;

        return (
            <section className="workspace-panel" aria-labelledby="workspace-page-title">
                <p className="landing-eyebrow">Admin service</p>
                <h1 id="workspace-page-title">User Directory</h1>
                <p>Review and manage registered accounts. For safety, you cannot delete the account currently signed in.</p>
                {loadingUsers && <p role="status">Loading registered users…</p>}
                {directoryError && <p className="banner banner-error" role="alert">{directoryError}</p>}
                {directoryActionMessage && <p className="banner banner-success" role="status">{directoryActionMessage}</p>}
                {directory.error && (
                    <button
                        className="btn btn-outline-crimson"
                        type="button"
                        onClick={() => {
                            setDetailError('');
                            setDirectory({ loaded: false, users: [], error: '' });
                        }}
                    >
                        Retry loading
                    </button>
                )}
                {directory.loaded && !directory.error && (
                    <div className="directory-toolbar" aria-label="Directory filters">
                        <div className="form-group">
                            <label htmlFor="directory-search">Search users</label>
                            <input
                                id="directory-search"
                                type="search"
                                value={searchText}
                                onChange={(event) => setSearchText(event.target.value)}
                                placeholder="Name, username, or email"
                            />
                        </div>
                        <div className="form-group">
                            <label htmlFor="directory-role-filter">Filter by role</label>
                            <select id="directory-role-filter" value={roleFilter} onChange={(event) => setRoleFilter(event.target.value)}>
                                <option value="ALL">All roles</option>
                                <option value="USER">Users</option>
                                <option value="ADMIN">Admins</option>
                            </select>
                        </div>
                        <p role="status">Showing {filteredUsers.length} of {directory.users.length} accounts</p>
                        <div className="directory-toolbar-actions">
                            <button
                                className="btn btn-outline-crimson"
                                type="button"
                                onClick={() => {
                                    setDetailError('');
                                    setDirectory({ loaded: false, users: [], error: '' });
                                }}
                            >
                                Refresh directory
                            </button>
                            <button className="btn btn-outline-crimson" type="button" onClick={exportFilteredUsers} disabled={filteredUsers.length === 0}>
                                Export filtered users
                            </button>
                        </div>
                    </div>
                )}
                {!loadingUsers && !directoryError && directory.users.length === 0 && (
                    <p role="status">No registered users were found.</p>
                )}
                {directory.users.length > 0 && filteredUsers.length === 0 && (
                    <p role="status">No accounts match your search and role filters.</p>
                )}
                {filteredUsers.length > 0 && (
                    <div className="user-directory-table-wrap">
                        <table className="user-directory-table">
                            <thead>
                                <tr>
                                    <th scope="col">Name</th>
                                    <th scope="col">Username</th>
                                    <th scope="col">Email</th>
                                    <th scope="col">Role</th>
                                    <th scope="col">Status</th>
                                    <th scope="col"><span className="visually-hidden">Actions</span></th>
                                </tr>
                            </thead>
                            <tbody>
                                {filteredUsers.map((registeredUser) => (
                                    <tr key={registeredUser.userid}>
                                        <td>{[registeredUser.firstName, registeredUser.lastName].filter(Boolean).join(' ')}</td>
                                        <td>{registeredUser.username}</td>
                                        <td>{registeredUser.email}</td>
                                        <td>{registeredUser.role || 'USER'}</td>
                                        <td>{registeredUser.userStatus || 'Unknown'}</td>
                                        <td>
                                            <div className="user-directory-actions">
                                                <button
                                                    className="btn btn-outline-crimson"
                                                    type="button"
                                                    onClick={() => showUserDetails(registeredUser.userid)}
                                                    disabled={loadingUserId === registeredUser.userid}
                                                >
                                                    {loadingUserId === registeredUser.userid ? 'Loading…' : 'View details'}
                                                </button>
                                                <button
                                                    className="btn btn-outline-crimson"
                                                    type="button"
                                                    onClick={() => editUserProfile(registeredUser.userid)}
                                                    disabled={loadingUserId === registeredUser.userid || deletingUserId === registeredUser.userid}
                                                >
                                                    {loadingUserId === registeredUser.userid ? 'Loading…' : 'Edit'}
                                                </button>
                                                {registeredUser.role !== 'ADMIN' && (
                                                    <button
                                                        className="btn btn-outline-crimson"
                                                        type="button"
                                                        onClick={() => promoteUserToAdmin(registeredUser)}
                                                        disabled={updatingRoleUserId === registeredUser.userid}
                                                    >
                                                        {updatingRoleUserId === registeredUser.userid ? 'Updating…' : 'Make admin'}
                                                    </button>
                                                )}
                                                {registeredUser.userStatus === 'CREATED' && (
                                                    <button
                                                        className="btn btn-outline-crimson"
                                                        type="button"
                                                        onClick={() => activateRegisteredUser(registeredUser)}
                                                        disabled={activatingUserId !== null}
                                                        aria-busy={activatingUserId === registeredUser.userid}
                                                    >
                                                        {activatingUserId === registeredUser.userid ? 'Activating…' : 'Activate'}
                                                    </button>
                                                )}
                                                <button
                                                    className="btn btn-danger-outline"
                                                    type="button"
                                                    onClick={() => deleteUserAccount(registeredUser)}
                                                    disabled={deletingUserId === registeredUser.userid || registeredUser.username?.toLowerCase() === user.username?.toLowerCase()}
                                                    title={registeredUser.username?.toLowerCase() === user.username?.toLowerCase() ? 'You cannot delete the account currently in use.' : undefined}
                                                >
                                                    {deletingUserId === registeredUser.userid ? 'Deleting…' : 'Delete'}
                                                </button>
                                            </div>
                                        </td>
                                    </tr>
                                ))}
                            </tbody>
                        </table>
                    </div>
                )}
                {roleActionMessage && <p role="status">{roleActionMessage}</p>}
                {editorUser && (
                    <AdminUserEditor
                        key={editorUser.userid}
                        user={editorUser}
                        onSaved={handleUserUpdated}
                        onCancel={() => setEditorUser(null)}
                    />
                )}
                {selectedUser && (
                    <div className="user-directory-details" aria-live="polite">
                        <h2>{[selectedUser.firstName, selectedUser.lastName].filter(Boolean).join(' ')}</h2>
                        <dl>
                            <div><dt>Username</dt><dd>{selectedUser.username}</dd></div>
                            <div><dt>Role</dt><dd>{selectedUser.role || 'USER'}</dd></div>
                            <div><dt>Status</dt><dd>{selectedUser.userStatus || 'Unknown'}</dd></div>
                            <div><dt>Email</dt><dd>{selectedUser.email}</dd></div>
                            <div><dt>Date of birth</dt><dd>{selectedUser.dob || 'Not provided'}</dd></div>
                            <div><dt>Phone</dt><dd>{selectedUser.phone || 'Not provided'}</dd></div>
                            <div><dt>Address</dt><dd>{selectedUser.address || 'Not provided'}</dd></div>
                            <div><dt>Gender</dt><dd>{selectedUser.gender || 'Not provided'}</dd></div>
                            <div><dt>Location</dt><dd>{[selectedUser.stateCode, selectedUser.countryCode].filter(Boolean).join(', ') || 'Not provided'}</dd></div>
                            <div><dt>Languages</dt><dd>{selectedUser.langDesc || 'Not provided'}</dd></div>
                        </dl>
                        {selectedUserSessions.userId === selectedUser.userid && (
                            <SessionHistoryPanel
                                title="Recent account sessions"
                                sessions={selectedUserSessions.data}
                                loading={selectedUserSessions.loading}
                                error={selectedUserSessions.error}
                                readOnly
                            />
                        )}
                    </div>
                )}
                <button className="btn btn-amber" type="button" onClick={() => onNavigate('home')}>Back to home</button>
            </section>
        );
    }

    if (page === 'settings') {
        const expiresAt = Number.isFinite(sessionExpiresAt)
            ? new Date(sessionExpiresAt).toLocaleString()
            : 'Session active';
        const profile = profileState.data;
        const profileName = profile && (typeof profile.names === 'string'
            ? profile.names
            : [profile.firstName, profile.lastName].filter(Boolean).join(' ')) || 'Not provided';
        const languages = profile?.langDesc || (Array.isArray(profile?.langId)
            ? profile.langId.join(', ')
            : profile?.langId) || 'Not provided';
        const profileFieldProps = (name) => ({
            'aria-invalid': Boolean(profileFieldErrors[name]),
            'aria-describedby': profileFieldErrors[name] ? `settings-${name}-error` : undefined,
            className: profileFieldErrors[name] ? 'input-error' : '',
        });
        const passwordFieldProps = (name) => ({
            'aria-invalid': Boolean(passwordFieldErrors[name]),
            'aria-describedby': passwordFieldErrors[name] ? `password-${name}-error` : undefined,
            className: passwordFieldErrors[name] ? 'input-error' : '',
        });

        return (
            <section className="workspace-panel" aria-labelledby="workspace-page-title">
                <p className="landing-eyebrow">Workspace service</p>
                <h1 id="workspace-page-title">Account Settings</h1>
                <p>Review your profile, update contact and sign-in details, or change your password.</p>
                {isConfiguredSuperAdmin && (
                    <p className="banner banner-success" role="status">
                        This super-admin account is configured on the backend, not stored as a registered user. Manage its credentials through the server environment settings.
                    </p>
                )}
                {profileState.loading && <p role="status">Loading your profile…</p>}
                {profileState.error && (
                    <div className="banner banner-error" role="alert">
                        <p>{profileState.error}</p>
                        <button
                            className="btn btn-outline-crimson"
                            type="button"
                            onClick={() => setProfileState((previous) => ({ ...previous, loaded: false, error: '' }))}
                        >
                            Retry loading profile
                        </button>
                    </div>
                )}
                {profileMessage && <p className="banner banner-success" role="status" aria-live="polite">{profileMessage}</p>}
                {profileActionError && <p className="banner banner-error" role="alert">{profileActionError}</p>}
                {profile && (
                    <section className="settings-section" aria-labelledby="profile-details-title">
                        <div className="settings-section-heading">
                            <h2 id="profile-details-title">Profile details</h2>
                            <div className="settings-section-actions">
                                <button className="btn btn-outline-crimson" type="button" onClick={exportMyProfile}>
                                    Export my profile
                                </button>
                                {!editingProfile && (
                                    <button className="btn btn-outline-crimson" type="button" onClick={beginProfileEdit}>
                                        Edit profile
                                    </button>
                                )}
                            </div>
                        </div>
                        <dl className="account-details">
                            <div><dt>User ID</dt><dd>{profile.userid ?? 'Not provided'}</dd></div>
                            <div><dt>Name</dt><dd>{profileName}</dd></div>
                            <div><dt>Date of birth</dt><dd>{profile.dob || 'Not provided'}</dd></div>
                            <div><dt>Address</dt><dd>{profile.address || 'Not provided'}</dd></div>
                            <div><dt>State</dt><dd>{profile.stateCode || 'Not provided'}</dd></div>
                            <div><dt>Country</dt><dd>{profile.countryCode || 'Not provided'}</dd></div>
                            <div><dt>Gender</dt><dd>{profile.gender || 'Not provided'}</dd></div>
                            <div><dt>Preferred languages</dt><dd>{languages}</dd></div>
                            <div><dt>Role</dt><dd>{profile.role || user.role}</dd></div>
                            <div><dt>Account status</dt><dd>{profile.userStatus || 'Not provided'}</dd></div>
                            {!editingProfile && <div><dt>Username</dt><dd>{profile.username || 'Not provided'}</dd></div>}
                            {!editingProfile && <div><dt>Email</dt><dd>{profile.email || 'Not provided'}</dd></div>}
                            {!editingProfile && <div><dt>Phone</dt><dd>{profile.phone || 'Not provided'}</dd></div>}
                        </dl>
                        {editingProfile && (
                            <form className="settings-form" onSubmit={handleProfileSubmit} noValidate aria-busy={profileSaving}>
                                <div className="form-grid">
                                    <div className="form-group">
                                        <label htmlFor="settings-username">Username</label>
                                        <input
                                            id="settings-username"
                                            name="username"
                                            type="text"
                                            autoComplete="username"
                                            value={profileFormData.username}
                                            onChange={(event) => {
                                                setProfileFormData((previous) => ({ ...previous, username: event.target.value }));
                                                setProfileFieldErrors((previous) => ({ ...previous, username: undefined }));
                                            }}
                                            required
                                            {...profileFieldProps('username')}
                                        />
                                        {profileFieldErrors.username && <p id="settings-username-error" className="error-text">{profileFieldErrors.username}</p>}
                                    </div>
                                    <div className="form-group">
                                        <label htmlFor="settings-email">Email</label>
                                        <input
                                            id="settings-email"
                                            name="email"
                                            type="email"
                                            autoComplete="email"
                                            value={profileFormData.email}
                                            onChange={(event) => {
                                                setProfileFormData((previous) => ({ ...previous, email: event.target.value }));
                                                setProfileFieldErrors((previous) => ({ ...previous, email: undefined }));
                                            }}
                                            required
                                            {...profileFieldProps('email')}
                                        />
                                        {profileFieldErrors.email && <p id="settings-email-error" className="error-text">{profileFieldErrors.email}</p>}
                                    </div>
                                    <div className="form-group">
                                        <label htmlFor="settings-phone">Phone</label>
                                        <input
                                            id="settings-phone"
                                            name="phone"
                                            type="tel"
                                            autoComplete="tel"
                                            value={profileFormData.phone}
                                            onChange={(event) => {
                                                setProfileFormData((previous) => ({ ...previous, phone: event.target.value }));
                                                setProfileFieldErrors((previous) => ({ ...previous, phone: undefined }));
                                            }}
                                            {...profileFieldProps('phone')}
                                        />
                                        {profileFieldErrors.phone && <p id="settings-phone-error" className="error-text">{profileFieldErrors.phone}</p>}
                                    </div>
                                </div>
                                <div className="admin-user-editor-actions">
                                    <button className="btn btn-amber" type="submit" disabled={profileSaving}>
                                        {profileSaving ? 'Saving…' : 'Save profile'}
                                    </button>
                                    <button className="btn btn-outline-crimson" type="button" onClick={() => setEditingProfile(false)} disabled={profileSaving}>
                                        Cancel
                                    </button>
                                </div>
                            </form>
                        )}
                    </section>
                )}
                {profile && (
                    <section className="settings-section" aria-labelledby="change-password-title">
                    <h2 id="change-password-title">Change password</h2>
                    <p>Enter your current password and the new password you want to use.</p>
                    {passwordMessage && <p className="banner banner-success" role="status" aria-live="polite">{passwordMessage}</p>}
                    {passwordError && <p className="banner banner-error" role="alert">{passwordError}</p>}
                    <form className="settings-form" onSubmit={handlePasswordSubmit} noValidate aria-busy={passwordSaving}>
                        <div className="form-grid">
                            <div className="form-group">
                                <label htmlFor="password-current">Current password</label>
                                <input
                                    id="password-current"
                                    name="currentPassword"
                                    type="password"
                                    autoComplete="current-password"
                                    value={passwordFormData.currentPassword}
                                    onChange={(event) => {
                                        setPasswordFormData((previous) => ({ ...previous, currentPassword: event.target.value }));
                                        setPasswordFieldErrors((previous) => ({ ...previous, currentPassword: undefined }));
                                    }}
                                    required
                                    {...passwordFieldProps('currentPassword')}
                                />
                                {passwordFieldErrors.currentPassword && <p id="password-currentPassword-error" className="error-text">{passwordFieldErrors.currentPassword}</p>}
                            </div>
                            <div className="form-group">
                                <label htmlFor="password-new">New password</label>
                                <input
                                    id="password-new"
                                    name="newPassword"
                                    type="password"
                                    autoComplete="new-password"
                                    value={passwordFormData.newPassword}
                                    onChange={(event) => {
                                        setPasswordFormData((previous) => ({ ...previous, newPassword: event.target.value }));
                                        setPasswordFieldErrors((previous) => ({ ...previous, newPassword: undefined }));
                                    }}
                                    required
                                    {...passwordFieldProps('newPassword')}
                                />
                                {passwordFieldErrors.newPassword && <p id="password-newPassword-error" className="error-text">{passwordFieldErrors.newPassword}</p>}
                            </div>
                        </div>
                        <div className="admin-user-editor-actions">
                            <button className="btn btn-amber" type="submit" disabled={passwordSaving}>
                                {passwordSaving ? 'Changing…' : 'Change password'}
                            </button>
                        </div>
                    </form>
                    </section>
                )}
                {!isConfiguredSuperAdmin && (
                    <section className="settings-section" aria-labelledby="preferences-title">
                        <h2 id="preferences-title">Workspace preferences</h2>
                        <p>These preferences are saved to your account and restored when you sign in.</p>
                        {preferencesError && <p className="banner banner-error" role="alert">{preferencesError}</p>}
                        {preferencesMessage && <p className="banner banner-success" role="status">{preferencesMessage}</p>}
                        <form className="preferences-form" onSubmit={handlePreferencesSubmit}>
                            <label className="preference-toggle" htmlFor="preference-unread-badge">
                                <input
                                    id="preference-unread-badge"
                                    type="checkbox"
                                    checked={preferenceValues.showUnreadBadge}
                                    onChange={(event) => {
                                        setPreferencesDraft({ ...preferenceValues, showUnreadBadge: event.target.checked });
                                        setPreferencesError('');
                                        setPreferencesMessage('');
                                    }}
                                />
                                <span>Show unread notification count in navigation</span>
                            </label>
                            <label className="preference-toggle" htmlFor="preference-compact-layout">
                                <input
                                    id="preference-compact-layout"
                                    type="checkbox"
                                    checked={preferenceValues.compactLayout}
                                    onChange={(event) => {
                                        setPreferencesDraft({ ...preferenceValues, compactLayout: event.target.checked });
                                        setPreferencesError('');
                                        setPreferencesMessage('');
                                    }}
                                />
                                <span>Use compact spacing for workspace lists</span>
                            </label>
                            <button className="btn btn-amber" type="submit" disabled={preferencesSaving || preferencesDraft === null}>
                                {preferencesSaving ? 'Saving…' : 'Save preferences'}
                            </button>
                        </form>
                    </section>
                )}
                <SessionHistoryPanel
                    title="Recent sessions"
                    sessions={userSessions.data}
                    loading={userSessions.loading}
                    error={userSessions.error}
                    message={userSessions.message}
                    revokingId={userSessions.revokingId}
                    onRevoke={revokeUserSession}
                />
                <section className="settings-section" aria-labelledby="session-details-title">
                    <h2 id="session-details-title">Secure session</h2>
                    <dl className="account-details">
                        <div><dt>Session expires</dt><dd>{expiresAt}</dd></div>
                    </dl>
                <p className="workspace-note">Your session expiry moves forward when you use the portal. The warning dialog lets you stay signed in or sign out when the idle limit is near.</p>
                <div className="admin-user-editor-actions">
                    <button className="btn btn-amber" type="button" onClick={async () => setSessionRefreshMessage(await onRefreshSession() ? 'Your secure session was refreshed.' : 'The session could not be refreshed. Please sign in again if it has expired.')} disabled={refreshingSession}>
                        {refreshingSession ? 'Refreshing…' : 'Refresh session'}
                    </button>
                    {isAdmin && <button className="btn btn-outline-crimson" type="button" onClick={() => onNavigate('users')}>Open user directory</button>}
                </div>
                {sessionRefreshMessage && <p role="status" aria-live="polite">{sessionRefreshMessage}</p>}
                </section>
                <button className="btn btn-amber" type="button" onClick={() => onNavigate('home')}>Back to home</button>
            </section>
        );
    }

    return (
        <div className="workspace-page">
            <section className="workspace-welcome" aria-labelledby="workspace-title">
                <p className="landing-eyebrow">Your workspace</p>
                <h1 id="workspace-title">Welcome back, {user.fullName || user.username}</h1>
                <p>{loginMessage || (isAdmin ? 'Your administrator workspace is ready.' : 'Your personal workspace is ready.')}</p>
                <p className="workspace-identity">Signed in as <strong>{user.username}</strong></p>
            </section>
            <section className="workspace-services" aria-labelledby="workspace-services-title">
                <div className="landing-section-heading">
                    <p className="landing-eyebrow">Workspace navigation</p>
                    <h2 id="workspace-services-title">Your services</h2>
                </div>
                <div className="workspace-card-grid">
                    <article className="workspace-card">
                        <h3>Account &amp; session</h3>
                        <p>Review your signed-in identity, access role, and session expiry.</p>
                        <a href="#/account-settings">Review account</a>
                    </article>
                    {isAdmin && (
                        <article className="workspace-card">
                            <h3>User management</h3>
                            <p>Search profiles, review details, update accounts, assign administrator access, or remove accounts.</p>
                            <a href="#/user-directory">Open directory</a>
                        </article>
                    )}
                    {!isAdmin && (
                        <article className="workspace-card">
                            <h3>Account support</h3>
                            <p>Your profile is available here for review. Contact an administrator if your registered details need to be changed.</p>
                            <a href="#/account-settings">View your account</a>
                        </article>
                    )}
                </div>
            </section>
        </div>
    );
}