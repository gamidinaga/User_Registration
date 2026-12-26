import { useEffect, useState } from 'react';
import { userApi } from '../api/userApi';

const PAGE_SIZE = 20;
const REQUEST_STATUSES = ['OPEN', 'IN_PROGRESS', 'WAITING_FOR_USER', 'RESOLVED', 'CLOSED'];

function displayStatus(status) {
    return status.toLowerCase().replaceAll('_', ' ');
}

function displayTime(value) {
    return new Date(value).toLocaleString();
}

export default function SupportCenterPage({ isAdmin, canSubmitRequests }) {
    const [view, setView] = useState(() => (isAdmin && !canSubmitRequests ? 'queue' : 'mine'));
    const [statusFilter, setStatusFilter] = useState('ALL');
    const [page, setPage] = useState(0);
    const [refreshKey, setRefreshKey] = useState(0);
    const [listState, setListState] = useState({ loading: true, requests: [], totalPages: 0, error: '' });
    const [selectedRequest, setSelectedRequest] = useState(null);
    const [selectedLoading, setSelectedLoading] = useState(false);
    const [selectedError, setSelectedError] = useState('');
    const [subject, setSubject] = useState('');
    const [initialMessage, setInitialMessage] = useState('');
    const [reply, setReply] = useState('');
    const [nextStatus, setNextStatus] = useState('OPEN');
    const [submitting, setSubmitting] = useState(false);
    const [formError, setFormError] = useState('');
    const [notice, setNotice] = useState('');

    useEffect(() => {
        let current = true;
        const request = view === 'queue'
            ? userApi.getAdminSupportRequests({
                status: statusFilter === 'ALL' ? undefined : statusFilter,
                page,
                size: PAGE_SIZE,
            })
            : userApi.getSupportRequests({ page, size: PAGE_SIZE });

        request.then((response) => {
            if (current) {
                setListState({
                    loading: false,
                    requests: response.data?.requests || [],
                    totalPages: response.data?.totalPages || 0,
                    error: '',
                });
            }
        }).catch((error) => {
            if (current) {
                setListState((previous) => ({
                    ...previous,
                    loading: false,
                    error: error.message || 'Could not load support requests.',
                }));
            }
        });

        return () => {
            current = false;
        };
    }, [page, refreshKey, statusFilter, view]);

    const loadList = (nextPage = page, nextView = view, nextFilter = statusFilter) => {
        setListState((previous) => ({ ...previous, loading: true, error: '' }));
        setPage(nextPage);
        setView(nextView);
        setStatusFilter(nextFilter);
        setRefreshKey((key) => key + 1);
    };

    const selectRequest = async (requestId) => {
        setSelectedRequest(null);
        setSelectedLoading(true);
        setSelectedError('');
        setNotice('');
        try {
            const response = view === 'queue'
                ? await userApi.getAdminSupportRequest(requestId)
                : await userApi.getSupportRequest(requestId);
            setSelectedRequest(response.data);
            setNextStatus(response.data.status);
        } catch (error) {
            setSelectedError(error.message || 'Could not load this support request.');
        } finally {
            setSelectedLoading(false);
        }
    };

    const handleCreate = async (event) => {
        event.preventDefault();
        setSubmitting(true);
        setFormError('');
        setNotice('');
        try {
            const response = await userApi.createSupportRequest({ subject, message: initialMessage });
            setSubject('');
            setInitialMessage('');
            setSelectedRequest(response.data);
            setNextStatus(response.data.status);
            setSelectedError('');
            setNotice(response.message || 'Support request created.');
            loadList(0, 'mine', 'ALL');
        } catch (error) {
            setFormError(error.message || 'Could not create the support request.');
        } finally {
            setSubmitting(false);
        }
    };

    const handleReply = async (event) => {
        event.preventDefault();
        if (!selectedRequest) return;
        setSubmitting(true);
        setFormError('');
        setNotice('');
        try {
            const response = view === 'queue'
                ? await userApi.replyAsAdminToSupportRequest(selectedRequest.id, reply)
                : await userApi.replyToSupportRequest(selectedRequest.id, reply);
            setSelectedRequest(response.data);
            setReply('');
            setNextStatus(response.data.status);
            setNotice(response.message || 'Reply added.');
            loadList(page, view, statusFilter);
        } catch (error) {
            setFormError(error.message || 'Could not add your reply.');
        } finally {
            setSubmitting(false);
        }
    };

    const handleStatusUpdate = async (event) => {
        event.preventDefault();
        if (!selectedRequest) return;
        setSubmitting(true);
        setFormError('');
        setNotice('');
        try {
            const response = await userApi.updateSupportRequestStatus(selectedRequest.id, nextStatus);
            setSelectedRequest(response.data);
            setNextStatus(response.data.status);
            setNotice(response.message || 'Request status updated.');
            loadList(page, view, statusFilter);
        } catch (error) {
            setFormError(error.message || 'Could not update the request status.');
        } finally {
            setSubmitting(false);
        }
    };

    const onQueue = isAdmin && view === 'queue';

    return (
        <section className="workspace-panel support-center" aria-labelledby="support-center-title">
            <p className="landing-eyebrow">Account services</p>
            <h1 id="support-center-title">Support Center</h1>
            <p>Send a request to the support team and follow the conversation here.</p>
            <p className="support-safety-note">Do not include passwords, verification codes, or password-reset codes in support messages.</p>

            <div className="support-view-tabs" role="group" aria-label="Support views">
                {canSubmitRequests && (
                    <button
                        className={view === 'mine' ? 'btn btn-primary' : 'btn btn-outline-crimson'}
                        type="button"
                        aria-pressed={view === 'mine'}
                        onClick={() => {
                            setSelectedRequest(null);
                            loadList(0, 'mine', 'ALL');
                        }}
                    >
                        My requests
                    </button>
                )}
                {isAdmin && (
                    <button
                        className={view === 'queue' ? 'btn btn-primary' : 'btn btn-outline-crimson'}
                        type="button"
                        aria-pressed={view === 'queue'}
                        onClick={() => {
                            setSelectedRequest(null);
                            loadList(0, 'queue', statusFilter);
                        }}
                    >
                        Admin queue
                    </button>
                )}
            </div>

            {onQueue && (
                <label className="support-status-filter">
                    Filter queue by status
                    <select value={statusFilter} onChange={(event) => loadList(0, 'queue', event.target.value)}>
                        <option value="ALL">All statuses</option>
                        {REQUEST_STATUSES.map((status) => <option key={status} value={status}>{displayStatus(status)}</option>)}
                    </select>
                </label>
            )}

            <div className="support-center-layout">
                <div className="support-request-list-panel">
                    <div className="settings-section-heading">
                        <h2>{onQueue ? 'All user requests' : 'Your requests'}</h2>
                        <button
                            className="btn btn-outline-crimson"
                            type="button"
                            onClick={() => loadList()}
                            disabled={listState.loading}
                        >
                            Refresh
                        </button>
                    </div>
                    {listState.loading && <p role="status">Loading requests…</p>}
                    {listState.error && <p className="banner banner-error" role="alert">{listState.error}</p>}
                    {!listState.loading && !listState.error && listState.requests.length === 0 && (
                        <p role="status">No support requests to show.</p>
                    )}
                    <ul className="support-request-list">
                        {listState.requests.map((request) => (
                            <li key={request.id}>
                                <button
                                    type="button"
                                    className={selectedRequest?.id === request.id ? 'support-request-item selected' : 'support-request-item'}
                                    onClick={() => selectRequest(request.id)}
                                >
                                    <strong>#{request.id} · {request.subject}</strong>
                                    {onQueue && <span>From {request.requesterUsername}</span>}
                                    <span className="support-status">{displayStatus(request.status)}</span>
                                    <span>Updated {displayTime(request.updatedAt)}</span>
                                </button>
                            </li>
                        ))}
                    </ul>
                    <div className="notification-toolbar">
                        <button
                            className="btn btn-outline-crimson"
                            type="button"
                            onClick={() => loadList(Math.max(0, page - 1))}
                            disabled={page === 0 || listState.loading}
                        >Previous</button>
                        <span>Page {page + 1} of {Math.max(listState.totalPages, 1)}</span>
                        <button
                            className="btn btn-outline-crimson"
                            type="button"
                            onClick={() => loadList(page + 1)}
                            disabled={listState.loading || page + 1 >= listState.totalPages}
                        >Next</button>
                    </div>
                </div>

                <div className="support-request-detail-panel">
                    {!onQueue && canSubmitRequests && (
                        <form className="support-create-form" onSubmit={handleCreate}>
                            <h2>New request</h2>
                            <label>
                                Subject
                                <input value={subject} onChange={(event) => setSubject(event.target.value)} maxLength={120} required />
                            </label>
                            <label>
                                Message
                                <textarea value={initialMessage} onChange={(event) => setInitialMessage(event.target.value)} maxLength={4000} rows={4} required />
                            </label>
                            <button className="btn btn-primary" type="submit" disabled={submitting}>
                                {submitting ? 'Sending…' : 'Submit request'}
                            </button>
                        </form>
                    )}

                    {selectedLoading && <p role="status">Loading conversation…</p>}
                    {selectedError && <p className="banner banner-error" role="alert">{selectedError}</p>}
                    {notice && <p className="banner banner-success" role="status">{notice}</p>}
                    {formError && <p className="banner banner-error" role="alert">{formError}</p>}
                    {selectedRequest && !selectedLoading && (
                        <section className="support-conversation" aria-labelledby="support-request-title">
                            <div className="settings-section-heading">
                                <div>
                                    <h2 id="support-request-title">#{selectedRequest.id} · {selectedRequest.subject}</h2>
                                    <span className="support-status">{displayStatus(selectedRequest.status)}</span>
                                </div>
                                {onQueue && (
                                    <form className="support-status-form" onSubmit={handleStatusUpdate}>
                                        <label>
                                            Status
                                            <select value={nextStatus} onChange={(event) => setNextStatus(event.target.value)}>
                                                {REQUEST_STATUSES.map((status) => <option key={status} value={status}>{displayStatus(status)}</option>)}
                                            </select>
                                        </label>
                                        <button className="btn btn-outline-crimson" type="submit" disabled={submitting || nextStatus === selectedRequest.status}>
                                            Update status
                                        </button>
                                    </form>
                                )}
                            </div>
                            <div className="support-message-list">
                                {selectedRequest.messages.map((message) => (
                                    <article className="support-message" key={message.id}>
                                        <div>
                                            <strong>{message.authorRole === 'ADMIN' ? 'Support team' : 'User'} · {message.authorUsername}</strong>
                                            <time dateTime={message.createdAt}>{displayTime(message.createdAt)}</time>
                                        </div>
                                        <p>{message.message}</p>
                                    </article>
                                ))}
                            </div>
                            {selectedRequest.status !== 'CLOSED' && (
                                <form className="support-reply-form" onSubmit={handleReply}>
                                    <label>
                                        {onQueue ? 'Reply to user' : 'Your reply'}
                                        <textarea value={reply} onChange={(event) => setReply(event.target.value)} maxLength={4000} rows={3} required />
                                    </label>
                                    <button className="btn btn-primary" type="submit" disabled={submitting}>
                                        {submitting ? 'Sending…' : 'Send reply'}
                                    </button>
                                </form>
                            )}
                            {selectedRequest.status === 'CLOSED' && <p>This request is closed and cannot receive replies.</p>}
                        </section>
                    )}
                </div>
            </div>
        </section>
    );
}