export default function RegistrationSuccess({ message, summary, onVerifyEmail, onLogin, onRegisterAnother }) {
    return (
        <div className="card registration-success" role="status" aria-live="polite">
            <div className="card-header-crimson">
                <div>
                    <h2>Registration complete</h2>
                    <p className="header-sub">{message}</p>
                </div>
            </div>
            <dl className="registration-summary">
                <div>
                    <dt>Full name</dt>
                    <dd>{summary.fullName}</dd>
                </div>
                <div>
                    <dt>Username</dt>
                    <dd>{summary.username}</dd>
                </div>
                <div>
                    <dt>Email</dt>
                    <dd>{summary.email}</dd>
                </div>
                <div>
                    <dt>Status</dt>
                    <dd><span className="status-pill-pending">{summary.status}</span></dd>
                </div>
            </dl>
            <p className="registration-login-guide">
                Check {summary.email} for the 8-digit verification code. Enter it in the app to activate your account, then log in with the username{' '}
                <strong>{summary.username}</strong> and the password you chose during registration.
            </p>
            <div className="form-actions">
                <button type="button" className="btn btn-amber" onClick={onVerifyEmail}>
                    Enter verification code
                </button>
                <button type="button" className="btn btn-outline-crimson" onClick={onLogin}>
                    Go to login
                </button>
                <button type="button" className="btn btn-crimson-sm" onClick={onRegisterAnother}>
                    Register another user
                </button>
            </div>
        </div>
    );
}