import { useState } from 'react';
import { userApi } from '../api/userApi';
import PasswordResetForm from './PasswordResetForm';

export default function LoginForm({ onLoginSuccess, onRegister, infoMessage }) {
    const [username, setUsername] = useState('');
    const [password, setPassword] = useState('');
    const [fieldErrors, setFieldErrors] = useState({});
    const [errorMessage, setErrorMessage] = useState('');
    const [submitting, setSubmitting] = useState(false);
    const [showPasswordReset, setShowPasswordReset] = useState(false);

    const handleSubmit = async (event) => {
        event.preventDefault();
        const nextErrors = {};
        if (!username.trim()) nextErrors.username = 'Enter your username';
        if (!password) nextErrors.password = 'Enter your password';

        setFieldErrors(nextErrors);
        setErrorMessage('');
        if (Object.keys(nextErrors).length > 0) return;

        setSubmitting(true);
        try {
            const response = await userApi.login({ username: username.trim(), password });
            const sessionResponse = await userApi.getSession();
            setPassword('');
            onLoginSuccess(response, sessionResponse);
        } catch (error) {
            setErrorMessage(error.message || 'Unable to log in. Please try again.');
            setFieldErrors(error.fieldErrors || {});
            setPassword('');
        } finally {
            setSubmitting(false);
        }
    };

    const handleUsernameChange = (event) => {
        setUsername(event.target.value);
        setFieldErrors((previous) => ({ ...previous, username: undefined }));
        setErrorMessage('');
    };

    const handlePasswordChange = (event) => {
        setPassword(event.target.value);
        setFieldErrors((previous) => ({ ...previous, password: undefined }));
        setErrorMessage('');
    };

    if (showPasswordReset) {
        return <PasswordResetForm onBack={() => setShowPasswordReset(false)} />;
    }

    return (
        <div className="card login-card">
            <div className="card-header-crimson">
                <div>
                    <h2>Sign in</h2>
                    <p className="header-sub">Log in with your username and password.</p>
                </div>
            </div>
            {infoMessage && <div className="banner banner-success" role="status">{infoMessage}</div>}
            {errorMessage && <div className="banner banner-error" role="alert">{errorMessage}</div>}
            <form className="form-body login-form" onSubmit={handleSubmit} noValidate>
                <div className="form-group">
                    <label htmlFor="login-username">Username</label>
                    <input
                        id="login-username"
                        name="username"
                        type="text"
                        autoComplete="username"
                        value={username}
                        onChange={handleUsernameChange}
                        maxLength={100}
                        className={fieldErrors.username ? 'input-error' : ''}
                        aria-invalid={Boolean(fieldErrors.username)}
                        aria-describedby={fieldErrors.username ? 'login-username-error' : undefined}
                        required
                    />
                    {fieldErrors.username && <p className="error-text" id="login-username-error">{fieldErrors.username}</p>}
                </div>
                <div className="form-group">
                    <label htmlFor="login-password">Password</label>
                    <input
                        id="login-password"
                        name="password"
                        type="password"
                        autoComplete="current-password"
                        value={password}
                        onChange={handlePasswordChange}
                        className={fieldErrors.password ? 'input-error' : ''}
                        aria-invalid={Boolean(fieldErrors.password)}
                        aria-describedby={fieldErrors.password ? 'login-password-error' : undefined}
                        maxLength={50}
                        required
                    />
                    {fieldErrors.password && <p className="error-text" id="login-password-error">{fieldErrors.password}</p>}
                </div>
                <div className="form-actions">
                    <button type="submit" className="btn btn-amber" disabled={submitting}>
                        {submitting ? 'Signing in…' : 'Sign in'}
                    </button>
                    <button type="button" className="btn btn-outline-crimson" onClick={onRegister}>
                        Create account
                    </button>
                </div>
            </form>
            <div className="login-footer">
                <button className="text-button" type="button" onClick={() => setShowPasswordReset(true)}>
                    Forgot password?
                </button>
            </div>
        </div>
    );
}