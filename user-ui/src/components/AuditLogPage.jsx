import { useEffect, useState } from 'react';
import { userApi } from '../api/userApi';

const PAGE_SIZE = 20;

export default function AuditLogPage() {
    const [page, setPage] = useState(0);
    const [reloadKey, setReloadKey] = useState(0);
    const [state, setState] = useState({ loading: true, entries: [], totalElements: 0, totalPages: 0, error: '' });

    const changePage = (nextPage) => {
        setState((previous) => ({ ...previous, loading: true, error: '' }));
        setPage(nextPage);
    };

    useEffect(() => {
        let current = true;
        userApi.getAdminAuditLogs({ page, size: PAGE_SIZE })
            .then((response) => {
                if (current) {
                    setState({
                        loading: false,
                        entries: response.data?.entries || [],
                        totalElements: response.data?.totalElements || 0,
                        totalPages: response.data?.totalPages || 0,
                        error: '',
                    });
                }
            })
            .catch((error) => {
                if (current) {
                    setState((previous) => ({
                        ...previous,
                        loading: false,
                        error: error.message || 'Could not load the audit log.',
                    }));
                }
            });

        return () => {
            current = false;
        };
    }, [page, reloadKey]);

    return (
        <section className="workspace-panel" aria-labelledby="audit-log-title">
            <p className="landing-eyebrow">Admin service</p>
            <div className="settings-section-heading">
                <div>
                    <h1 id="audit-log-title">Admin Audit Log</h1>
                    <p>Review successful account-management actions. Sensitive values are not recorded.</p>
                </div>
                <button
                    className="btn btn-outline-crimson"
                    type="button"
                    onClick={() => {
                        setState((previous) => ({ ...previous, loading: true, error: '' }));
                        setReloadKey((key) => key + 1);
                    }}
                >
                    Refresh log
                </button>
            </div>
            {state.loading && <p role="status">Loading audit records…</p>}
            {state.error && <p className="banner banner-error" role="alert">{state.error}</p>}
            {!state.loading && !state.error && state.entries.length === 0 && (
                <p role="status">No audit records are available yet.</p>
            )}
            {!state.loading && state.entries.length > 0 && (
                <>
                    <p role="status">{state.totalElements} total audit records</p>
                    <div className="user-directory-table-wrap">
                        <table className="user-directory-table audit-log-table">
                            <thead>
                                <tr>
                                    <th scope="col">When</th>
                                    <th scope="col">Actor</th>
                                    <th scope="col">Action</th>
                                    <th scope="col">Target</th>
                                    <th scope="col">Details</th>
                                </tr>
                            </thead>
                            <tbody>
                                {state.entries.map((entry) => (
                                    <tr key={entry.id}>
                                        <td>{new Date(entry.occurredAt).toLocaleString()}</td>
                                        <td>{entry.actorUsername}</td>
                                        <td>{entry.action.replaceAll('_', ' ')}</td>
                                        <td>
                                            {entry.targetType} #{entry.targetId}
                                            {entry.targetUsername ? ` · ${entry.targetUsername}` : ''}
                                        </td>
                                        <td>{entry.summary}</td>
                                    </tr>
                                ))}
                            </tbody>
                        </table>
                    </div>
                    <div className="notification-toolbar">
                        <button
                            className="btn btn-outline-crimson"
                            type="button"
                            onClick={() => changePage(Math.max(0, page - 1))}
                            disabled={page === 0 || state.loading}
                        >
                            Previous
                        </button>
                        <span>Page {page + 1} of {Math.max(state.totalPages, 1)}</span>
                        <button
                            className="btn btn-outline-crimson"
                            type="button"
                            onClick={() => changePage(page + 1)}
                            disabled={state.loading || page + 1 >= state.totalPages}
                        >
                            Next
                        </button>
                    </div>
                </>
            )}
        </section>
    );
}