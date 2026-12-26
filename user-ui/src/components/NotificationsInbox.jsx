import { useEffect, useState } from 'react';
import { userApi } from '../api/userApi';

function formatCreatedAt(value) {
    const date = new Date(value);
    return Number.isNaN(date.getTime()) ? 'Date unavailable' : date.toLocaleString();
}

export default function NotificationsInbox({ onUnreadCountChanged }) {
    const [filter, setFilter] = useState('all');
    const [notifications, setNotifications] = useState({ items: [], loading: true, error: '' });
    const [reloadKey, setReloadKey] = useState(0);
    const [updatingNotificationId, setUpdatingNotificationId] = useState(null);
    const [markingAllRead, setMarkingAllRead] = useState(false);
    const [actionError, setActionError] = useState('');
    const [actionMessage, setActionMessage] = useState('');

    useEffect(() => {
        let current = true;
        void onUnreadCountChanged?.();

        userApi.getNotifications({ unreadOnly: filter === 'unread' })
            .then((response) => {
                if (current) {
                    setNotifications({ items: response.data || [], loading: false, error: '' });
                }
            })
            .catch((error) => {
                if (current) {
                    setNotifications((previous) => ({
                        ...previous,
                        loading: false,
                        error: error.message || 'Could not load notifications.',
                    }));
                }
            });

        return () => {
            current = false;
        };
    }, [filter, onUnreadCountChanged, reloadKey]);

    const markNotificationRead = async (notification) => {
        setUpdatingNotificationId(notification.id);
        setActionError('');
        setActionMessage('');
        try {
            const response = await userApi.markNotificationRead(notification.id);
            if (filter === 'unread') {
                setNotifications((previous) => ({
                    ...previous,
                    items: previous.items.filter((item) => item.id !== notification.id),
                }));
            } else {
                setNotifications((previous) => ({
                    ...previous,
                    items: previous.items.map((item) => item.id === notification.id ? response.data : item),
                }));
            }
            setActionMessage(response.message || 'Notification marked as read.');
            await onUnreadCountChanged?.();
        } catch (error) {
            setActionError(error.message || 'Could not mark this notification as read. Please retry.');
        } finally {
            setUpdatingNotificationId(null);
        }
    };

    const markAllRead = async () => {
        setMarkingAllRead(true);
        setActionError('');
        setActionMessage('');
        try {
            const response = await userApi.markAllNotificationsRead();
            const updatedCount = response.data?.updatedCount || 0;
            setActionMessage(updatedCount === 0
                ? 'There are no unread notifications to mark as read.'
                : `${updatedCount} notification${updatedCount === 1 ? '' : 's'} marked as read.`);
            setNotifications((previous) => ({ ...previous, loading: true, error: '' }));
            setReloadKey((previous) => previous + 1);
        } catch (error) {
            setActionError(error.message || 'Could not mark notifications as read. Please retry.');
        } finally {
            setMarkingAllRead(false);
        }
    };

    const hasUnreadNotifications = notifications.items.some((notification) => !notification.readAt);

    const changeFilter = (nextFilter) => {
        if (nextFilter === filter) return;
        setFilter(nextFilter);
        setNotifications((previous) => ({ ...previous, loading: true, error: '' }));
        setActionError('');
    };

    const retryLoading = () => {
        setNotifications((previous) => ({ ...previous, loading: true, error: '' }));
        setReloadKey((previous) => previous + 1);
    };

    return (
        <section className="workspace-panel notification-inbox" aria-labelledby="workspace-page-title" aria-busy={notifications.loading}>
            <p className="landing-eyebrow">Workspace service</p>
            <h1 id="workspace-page-title">Notifications</h1>
            <p>Review account updates and security notices here.</p>

            <div className="notification-toolbar" aria-label="Notification controls">
                <div className="notification-filters" role="group" aria-label="Filter notifications">
                    <button className={`btn ${filter === 'all' ? 'btn-amber' : 'btn-outline-crimson'}`} type="button" aria-pressed={filter === 'all'} onClick={() => changeFilter('all')}>
                        All
                    </button>
                    <button className={`btn ${filter === 'unread' ? 'btn-amber' : 'btn-outline-crimson'}`} type="button" aria-pressed={filter === 'unread'} onClick={() => changeFilter('unread')}>
                        Unread
                    </button>
                </div>
                <button className="btn btn-outline-crimson" type="button" onClick={markAllRead} disabled={!hasUnreadNotifications || notifications.loading || markingAllRead || updatingNotificationId !== null}>
                    {markingAllRead ? 'Marking…' : 'Mark all read'}
                </button>
            </div>

            {notifications.loading && <p role="status">Loading notifications…</p>}
            {notifications.error && (
                <div className="banner banner-error" role="alert">
                    <p>{notifications.error}</p>
                    <button className="btn btn-outline-crimson" type="button" onClick={retryLoading}>
                        Retry loading
                    </button>
                </div>
            )}
            {actionError && <p className="banner banner-error" role="alert">{actionError}</p>}
            {actionMessage && <p className="banner banner-success" role="status" aria-live="polite">{actionMessage}</p>}

            {!notifications.loading && !notifications.error && notifications.items.length === 0 && (
                <p className="notification-empty" role="status">
                    {filter === 'unread' ? 'You have no unread notifications.' : 'You do not have any notifications yet.'}
                </p>
            )}
            {notifications.items.length > 0 && (
                <ul className="notification-list">
                    {notifications.items.map((notification) => (
                        <li className={`notification-card${notification.readAt ? '' : ' notification-card-unread'}`} key={notification.id}>
                            <div className="notification-card-header">
                                <h2>{notification.title}</h2>
                                <span className={notification.readAt ? 'notification-read-state' : 'notification-read-state notification-unread-state'}>
                                    {notification.readAt ? 'Read' : 'Unread'}
                                </span>
                            </div>
                            <p>{notification.message}</p>
                            <div className="notification-card-footer">
                                <time dateTime={notification.createdAt}>{formatCreatedAt(notification.createdAt)}</time>
                                {!notification.readAt && (
                                    <button
                                        className="btn btn-outline-crimson"
                                        type="button"
                                        onClick={() => markNotificationRead(notification)}
                                        disabled={updatingNotificationId !== null || markingAllRead}
                                    >
                                        {updatingNotificationId === notification.id ? 'Marking…' : 'Mark as read'}
                                    </button>
                                )}
                            </div>
                        </li>
                    ))}
                </ul>
            )}
        </section>
    );
}