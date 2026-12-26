import { useCallback, useEffect, useRef, useState } from 'react';
import { useDispatch, useSelector } from 'react-redux';
import LoginForm from './components/LoginForm';
import LandingPage from './components/LandingPage';
import RegisterForm from './components/RegisterForm';
import RegistrationSuccess from './components/RegistrationSuccess';
import RegistrationActivation from './components/RegistrationActivation';
import SessionTimeoutWarning from './components/SessionTimeoutWarning';
import Sidebar from './components/Sidebar';
import WorkspacePage from './components/WorkspacePage';
import { setAccessToken, setSessionCsrfToken, userApi } from './api/userApi';
import { clearFormFeedback } from './store/usersSlice';
import './App.css';

const ROUTES = {
  landing: '#/landing',
  signup: '#/signup',
  login: '#/login',
  'registration-success': '#/registration-success',
  activation: '#/activation',
  home: '#/home',
  users: '#/user-directory',
  settings: '#/account-settings',
  notifications: '#/notifications',
  support: '#/support',
  audit: '#/audit-log',
};

const PROTECTED_PAGES = new Set(['home', 'users', 'settings', 'notifications', 'support', 'audit']);
const SESSION_WARNING_SECONDS = 60;
const ACTIVITY_REFRESH_INTERVAL_MS = 30_000;
const DEFAULT_USER_PREFERENCES = { showUnreadBadge: true, compactLayout: false };

function resolvePage(hash) {
  const route = hash.replace(/^#\/?/, '').split('?')[0];
  if (route === 'landing') return 'landing';
  if (route === 'signup' || route === 'registration') return 'signup';
  if (route === 'login') return 'login';
  if (route === 'registration-success') return 'registration-success';
  if (route === 'activation') return 'activation';
  if (route === 'login-success' || route === 'home' || route === 'workspace') return 'home';
  if (route === 'user-directory' || route === 'users') return 'users';
  if (route === 'account-settings' || route === 'settings') return 'settings';
  if (route === 'notifications') return 'notifications';
  if (route === 'support') return 'support';
  if (route === 'audit-log') return 'audit';
  return 'landing';
}

export default function App() {
  const dispatch = useDispatch();
  const { registeredSummary, successMessage } = useSelector((state) => state.users);
  const registrationComplete = Boolean(registeredSummary);
  const [authenticatedUser, setAuthenticatedUser] = useState(null);
  const [loginMessage, setLoginMessage] = useState('');
  const [loginNotice, setLoginNotice] = useState('');
  const [sessionExpiresAt, setSessionExpiresAt] = useState(null);
  const [sessionChecked, setSessionChecked] = useState(false);
  const [sessionWarningOpen, setSessionWarningOpen] = useState(false);
  const [sessionRemainingSeconds, setSessionRemainingSeconds] = useState(0);
  const [sessionWarningError, setSessionWarningError] = useState('');
  const [refreshingSession, setRefreshingSession] = useState(false);
  const [unreadNotificationCount, setUnreadNotificationCount] = useState(0);
  const [userPreferences, setUserPreferences] = useState(DEFAULT_USER_PREFERENCES);
  const [profileMenuOpen, setProfileMenuOpen] = useState(false);
  const profileMenuRef = useRef(null);
  const activityRequestInFlight = useRef(false);
  const lastActivityRequestAt = useRef(0);
  const [currentPage, setCurrentPage] = useState(() => resolvePage(window.location.hash));
  const hasAdminAccess = authenticatedUser?.role === 'ADMIN';
  const authenticatedUsername = authenticatedUser?.username;
  const hasRegisteredProfile = Boolean(authenticatedUser?.email);

  const applySession = useCallback((session) => {
    setAuthenticatedUser(session.user);
    setSessionExpiresAt(Number(session.expiresAt));
    setSessionWarningOpen(false);
    setSessionWarningError('');
    setAccessToken(session.accessToken);
    setSessionCsrfToken(session.csrfToken);
  }, []);

  useEffect(() => {
    if (!profileMenuOpen) return undefined;

    const closeOnOutsideClick = (event) => {
      if (!profileMenuRef.current?.contains(event.target)) setProfileMenuOpen(false);
    };
    const closeOnEscape = (event) => {
      if (event.key === 'Escape') {
        setProfileMenuOpen(false);
        profileMenuRef.current?.querySelector('.profile-menu-trigger')?.focus();
      }
    };
    document.addEventListener('pointerdown', closeOnOutsideClick);
    document.addEventListener('keydown', closeOnEscape);
    return () => {
      document.removeEventListener('pointerdown', closeOnOutsideClick);
      document.removeEventListener('keydown', closeOnEscape);
    };
  }, [profileMenuOpen]);

  const clearSession = useCallback((expired = false) => {
    setAuthenticatedUser(null);
    setUnreadNotificationCount(0);
    setUserPreferences(DEFAULT_USER_PREFERENCES);
    setSessionExpiresAt(null);
    setSessionWarningOpen(false);
    setSessionRemainingSeconds(0);
    setSessionWarningError('');
    setAccessToken('');
    setSessionCsrfToken('');
    if (expired) {
      setLoginNotice('Your session expired due to inactivity. Please sign in again.');
      window.history.replaceState(null, '', `${window.location.pathname}${window.location.search}${ROUTES.login}`);
      setCurrentPage('login');
    }
  }, []);

  const refreshUnreadNotificationCount = useCallback(async () => {
    try {
      const response = await userApi.getUnreadNotificationCount();
      setUnreadNotificationCount(Number(response.data?.unreadCount) || 0);
    } catch (error) {
      if (error.status === 401) clearSession(true);
    }
  }, [clearSession]);

  useEffect(() => {
    let active = true;
    userApi.getSession()
      .then((response) => {
        if (!active) return;
        applySession(response.data);
        void refreshUnreadNotificationCount();
        setLoginMessage('Your session has been restored.');
      })
      .catch(() => {
        if (active) clearSession();
      })
      .finally(() => {
        if (active) setSessionChecked(true);
      });
    return () => {
      active = false;
    };
  }, [applySession, clearSession, refreshUnreadNotificationCount]);

  useEffect(() => {
    if (!authenticatedUsername || !hasRegisteredProfile) {
      return undefined;
    }

    let active = true;
    userApi.getMyPreferences()
      .then((response) => {
        if (active) setUserPreferences({ ...DEFAULT_USER_PREFERENCES, ...response.data });
      })
      .catch((error) => {
        if (active && error.status === 401) clearSession(true);
      });
    return () => {
      active = false;
    };
  }, [authenticatedUsername, clearSession, hasRegisteredProfile]);

  const refreshSessionActivity = useCallback(async () => {
    if (!authenticatedUser || activityRequestInFlight.current) return false;
    activityRequestInFlight.current = true;
    setRefreshingSession(true);
    try {
      const response = await userApi.recordSessionActivity();
      applySession(response.data);
      return true;
    } catch (error) {
      if (error.status === 401) {
        clearSession(true);
      } else {
        setSessionWarningError('Could not confirm your session. Please try again.');
      }
      return false;
    } finally {
      activityRequestInFlight.current = false;
      setRefreshingSession(false);
    }
  }, [authenticatedUser, applySession, clearSession]);

  useEffect(() => {
    if (!authenticatedUser || !sessionExpiresAt) {
      return undefined;
    }

    const updateCountdown = () => {
      const remaining = Math.max(0, Math.ceil((sessionExpiresAt - Date.now()) / 1000));
      setSessionRemainingSeconds(remaining);
      if (remaining === 0) {
        clearSession(true);
      } else {
        setSessionWarningOpen(remaining <= SESSION_WARNING_SECONDS);
      }
    };

    updateCountdown();
    const timerId = window.setInterval(updateCountdown, 1000);
    return () => window.clearInterval(timerId);
  }, [authenticatedUser, clearSession, sessionExpiresAt]);

  useEffect(() => {
    if (!authenticatedUser) return undefined;

    const handleUserActivity = () => {
      const now = Date.now();
      if (activityRequestInFlight.current
        || (!sessionWarningOpen && now - lastActivityRequestAt.current < ACTIVITY_REFRESH_INTERVAL_MS)) {
        return;
      }
      lastActivityRequestAt.current = now;
      void refreshSessionActivity();
    };

    const activityEvents = ['pointerdown', 'keydown', 'scroll', 'touchstart', 'input'];
    activityEvents.forEach((eventName) => window.addEventListener(eventName, handleUserActivity, { passive: true }));
    return () => activityEvents.forEach((eventName) => window.removeEventListener(eventName, handleUserActivity));
  }, [authenticatedUser, refreshSessionActivity, sessionWarningOpen]);

  useEffect(() => {
    if (!sessionChecked) return undefined;

    const handleHashChange = () => {
      const requestedPage = resolvePage(window.location.hash);
      let nextPage = requestedPage;

      if (requestedPage === 'registration-success' && !registrationComplete) {
        nextPage = 'landing';
      } else if (authenticatedUser && ['landing', 'signup', 'login', 'registration-success'].includes(requestedPage)) {
        nextPage = 'home';
      } else if (!authenticatedUser && PROTECTED_PAGES.has(requestedPage)) {
        nextPage = 'landing';
      } else if (requestedPage === 'users' && !hasAdminAccess) {
        nextPage = 'home';
      }

      if (nextPage !== requestedPage) {
        window.history.replaceState(null, '', `${window.location.pathname}${window.location.search}${ROUTES[nextPage]}`);
      }
      setCurrentPage(nextPage);
    };

    handleHashChange();
    window.addEventListener('hashchange', handleHashChange);
    return () => window.removeEventListener('hashchange', handleHashChange);
  }, [authenticatedUser, hasAdminAccess, registrationComplete, sessionChecked]);

  const navigateTo = (page) => {
    const nextPage = page === 'users' && authenticatedUser?.role !== 'ADMIN' ? 'home' : page;
    setCurrentPage(nextPage);
    if (window.location.hash !== ROUTES[nextPage]) {
      window.location.hash = ROUTES[nextPage];
    }
  };

  const navigateToRegistrationSuccess = () => {
    navigateTo('registration-success');
  };

  const handleLoginSuccess = (loginResponse, sessionResponse) => {
    applySession(sessionResponse.data);
    void refreshUnreadNotificationCount();
    setLoginMessage(loginResponse.message);
    setLoginNotice('');
    navigateTo('home');
  };

  const navigateToRegistration = () => {
    dispatch(clearFormFeedback());
    navigateTo('signup');
  };

  const handleLogout = async () => {
    setProfileMenuOpen(false);
    try {
      await userApi.logout();
    } catch {
      // Clear the local workspace even if the session has already expired.
    }
    clearSession();
    setLoginMessage('');
    navigateTo('landing');
  };

  const handleStaySignedIn = async () => {
    setSessionWarningError('');
    await refreshSessionActivity();
  };

  const isWorkspacePage = PROTECTED_PAGES.has(currentPage);
  const sidebarItems = authenticatedUser
    ? [
      { label: 'Home', href: ROUTES.home, current: currentPage === 'home' },
      { label: 'Notifications', href: ROUTES.notifications, current: currentPage === 'notifications' },
      { label: 'Support Center', href: ROUTES.support, current: currentPage === 'support' },
      ...(hasAdminAccess ? [{ label: 'User Directory', href: ROUTES.users, current: currentPage === 'users' }] : []),
      ...(hasAdminAccess ? [{ label: 'Audit Log', href: ROUTES.audit, current: currentPage === 'audit' }] : []),
    ]
    : [
      { label: 'Overview', href: ROUTES.landing, current: currentPage === 'landing' },
      { label: 'Sign up', href: ROUTES.signup, current: currentPage === 'signup' || currentPage === 'registration-success' },
      { label: 'Verify email', href: ROUTES.activation, current: currentPage === 'activation' },
    ];

  const avatarInitials = authenticatedUser?.username?.slice(0, 2).toUpperCase();
  const showUnreadBadge = userPreferences.showUnreadBadge && unreadNotificationCount > 0;

  const pageLinks = [
    { label: 'Home', page: 'home', href: ROUTES.home },
    { label: 'Notifications', page: 'notifications', href: ROUTES.notifications },
    { label: 'Support Center', page: 'support', href: ROUTES.support },
    ...(hasAdminAccess ? [{ label: 'User Directory', page: 'users', href: ROUTES.users }] : []),
    ...(hasAdminAccess ? [{ label: 'Audit Log', page: 'audit', href: ROUTES.audit }] : []),
  ];

  const brandHref = authenticatedUser ? ROUTES.home : ROUTES.landing;

  return (
    <div className="app-shell" data-compact-layout={userPreferences.compactLayout}>
      <header className="navbar">
        <div className="navbar-inner">
          <a className="brand brand-link" href={brandHref}>
            {authenticatedUser?.role === 'ADMIN' ? 'Admin Portal' : 'User Portal'}
          </a>
          {authenticatedUser && (
            <nav className="nav-primary" aria-label="Workspace navigation">
              {pageLinks.map((link) => (
                <a
                  key={link.page}
                  className={`nav-link${currentPage === link.page ? ' nav-link-current' : ''}`}
                  href={link.href}
                  aria-current={currentPage === link.page ? 'page' : undefined}
                  aria-label={link.page === 'notifications' && showUnreadBadge
                    ? `Notifications, ${unreadNotificationCount} unread`
                    : undefined}
                >
                  {link.label}
                  {link.page === 'notifications' && showUnreadBadge && (
                    <span className="notification-badge" aria-live="polite">
                      {unreadNotificationCount > 99 ? '99+' : unreadNotificationCount}
                    </span>
                  )}
                </a>
              ))}
            </nav>
          )}
          <div className="nav-actions">
            {authenticatedUser ? (
              <div className="profile-menu" ref={profileMenuRef}>
                <button
                  className="profile-menu-trigger"
                  type="button"
                  aria-expanded={profileMenuOpen}
                  aria-controls={profileMenuOpen ? 'profile-menu-options' : undefined}
                  aria-label={`Profile options for ${authenticatedUser.username}`}
                  onClick={() => setProfileMenuOpen((open) => !open)}
                >
                  <span className="user-avatar" aria-hidden="true">{avatarInitials}</span>
                  <span className="user-name">{authenticatedUser.username}</span>
                  <span className="profile-menu-chevron" aria-hidden="true">⌄</span>
                </button>
                {profileMenuOpen && (
                  <div className="profile-menu-options" id="profile-menu-options">
                    <a
                      href={ROUTES.settings}
                      aria-current={currentPage === 'settings' ? 'page' : undefined}
                      onClick={() => setProfileMenuOpen(false)}
                    >
                      Account Settings
                    </a>
                    <button type="button" onClick={handleLogout}>Sign out</button>
                  </div>
                )}
              </div>
            ) : (
              <>
                <a className="nav-signup" href={ROUTES.signup}>Sign up</a>
                <a className="nav-login" href={ROUTES.login}>Log in</a>
              </>
            )}
          </div>
        </div>
      </header>

      <main className="main-container">
        <Sidebar items={sidebarItems} title={authenticatedUser ? 'Workspace' : 'Explore'} />
        <section className={`main-content${['users', 'audit'].includes(currentPage) ? ' main-content-wide' : ''}`} aria-label={currentPage.replace('-', ' ')}>
          {currentPage === 'landing' && (
            <LandingPage
              onSignup={() => navigateTo('signup')}
              onLogin={() => navigateTo('login')}
              onVerifyEmail={() => navigateTo('activation')}
            />
          )}
          {currentPage === 'signup' && <RegisterForm onRegistrationSuccess={navigateToRegistrationSuccess} />}
          {currentPage === 'registration-success' && registrationComplete && (
            <RegistrationSuccess
              message={successMessage}
              summary={registeredSummary}
              onVerifyEmail={() => navigateTo('activation')}
              onLogin={() => navigateTo('login')}
              onRegisterAnother={navigateToRegistration}
            />
          )}
          {currentPage === 'activation' && (
            <RegistrationActivation
              onClose={() => navigateTo('landing')}
              onLogin={() => navigateTo('login')}
            />
          )}
          {currentPage === 'login' && (
            <LoginForm
              onLoginSuccess={handleLoginSuccess}
              onRegister={navigateToRegistration}
              infoMessage={loginNotice}
            />
          )}
          {isWorkspacePage && authenticatedUser && (
            <WorkspacePage
              page={currentPage}
              user={authenticatedUser}
              loginMessage={loginMessage}
              isAdmin={hasAdminAccess}
              onNavigate={navigateTo}
              sessionExpiresAt={sessionExpiresAt}
              onRefreshSession={refreshSessionActivity}
              refreshingSession={refreshingSession}
              onProfileUpdated={applySession}
              onUnreadCountChanged={refreshUnreadNotificationCount}
              preferences={userPreferences}
              onPreferencesChanged={setUserPreferences}
            />
          )}
        </section>
      </main>
      {sessionWarningOpen && authenticatedUser && (
        <SessionTimeoutWarning
          remainingSeconds={sessionRemainingSeconds}
          onStaySignedIn={handleStaySignedIn}
          onSignOut={handleLogout}
          loading={refreshingSession}
          error={sessionWarningError}
        />
      )}
    </div>
  );
}
