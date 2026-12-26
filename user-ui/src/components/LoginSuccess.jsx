export default function LoginSuccess({ user, message, onReturnToRegistration }) {
    return (
        <div className="card login-success" role="status" aria-live="polite">
            <div className="card-header-crimson">
                <div>
                    <h2>Welcome, {user.fullName}</h2>
                    <p className="header-sub">{message}</p>
                </div>
            </div>
            <div className="login-success-body">
                <p>You are signed in as <strong>{user.username}</strong>.</p>
                <p className="workspace-note">Your workspace is ready. More options can be added here as the portal grows.</p>
                <button type="button" className="btn btn-amber" onClick={onReturnToRegistration}>
                    Return to registration
                </button>
            </div>
        </div>
    );
}