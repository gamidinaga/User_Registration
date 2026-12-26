export default function SessionHistoryPanel({
    title,
    sessions,
    loading,
    error,
    message,
    revokingId,
    readOnly = false,
    onRevoke,
}) {
    return (
        <section className="settings-section" aria-labelledby="session-history-title">
            <h2 id="session-history-title">{title}</h2>
            <p>Review recent sign-ins and when each session was last active.</p>
            {loading && <p role="status">Loading session history…</p>}
            {error && <p className="banner banner-error" role="alert">{error}</p>}
            {message && <p className="banner banner-success" role="status">{message}</p>}
            {!loading && !error && sessions.length === 0 && (
                <p role="status">No session history is available yet.</p>
            )}
            {!loading && sessions.length > 0 && (
                <ul className="session-history-list">
                    {sessions.map((session) => (
                        <li key={session.id}>
                            <div>
                                <strong>{session.current ? 'This session' : 'Sign-in session'}</strong>
                                <span>Started: {new Date(session.startedAt).toLocaleString()}</span>
                                <span>Last active: {new Date(session.lastActivityAt).toLocaleString()}</span>
                                {session.endedAt && <span>Ended: {new Date(session.endedAt).toLocaleString()}</span>}
                                <span>Status: {session.status.toLowerCase().replace('_', ' ')}</span>
                            </div>
                            {!readOnly && !session.current && session.status === 'ACTIVE' && (
                                <button
                                    className="btn btn-outline-crimson"
                                    type="button"
                                    onClick={() => onRevoke(session.id)}
                                    disabled={revokingId === session.id}
                                >
                                    {revokingId === session.id ? 'Revoking…' : 'Revoke session'}
                                </button>
                            )}
                        </li>
                    ))}
                </ul>
            )}
        </section>
    );
}