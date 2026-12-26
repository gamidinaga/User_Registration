export default function SessionTimeoutWarning({ remainingSeconds, onStaySignedIn, onSignOut, loading, error }) {
    const minutes = Math.floor(remainingSeconds / 60);
    const seconds = remainingSeconds % 60;
    const countdown = `${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}`;

    return (
        <div className="session-warning-backdrop">
            <section
                className="session-warning-dialog"
                role="dialog"
                aria-modal="true"
                aria-labelledby="session-warning-title"
                aria-describedby="session-warning-description"
            >
                <p className="landing-eyebrow">Session time-out</p>
                <h2 id="session-warning-title">Are you still there?</h2>
                <p id="session-warning-description">
                    You will be signed out in <strong>{countdown}</strong> because of inactivity.
                </p>
                {error && <p className="session-warning-error" role="alert">{error}</p>}
                <div className="session-warning-actions">
                    <button className="btn btn-amber" type="button" onClick={onStaySignedIn} disabled={loading}>
                        {loading ? 'Checking session…' : 'Stay signed in'}
                    </button>
                    <button className="btn btn-outline-crimson" type="button" onClick={onSignOut}>
                        Sign out
                    </button>
                </div>
            </section>
        </div>
    );
}