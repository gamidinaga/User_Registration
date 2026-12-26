export default function Sidebar({ items, title = 'Workspace' }) {
    return (
        <aside className="sidebar">
            <h2 className="sidebar-title">{title}</h2>
            <nav aria-label={`${title} options`}>
                <ul className="sidebar-list">
                    {items.map((item) => (
                        <li key={item.label}>
                            {item.disabled ? (
                                <button className="sidebar-link sidebar-link-disabled" type="button" disabled>
                                    <span>{item.label}</span>
                                    <span className="sidebar-status">Coming soon</span>
                                </button>
                            ) : (
                                <a
                                    className={`sidebar-link${item.current ? ' sidebar-link-current' : ''}`}
                                    href={item.href}
                                    aria-current={item.current ? 'page' : undefined}
                                >
                                    {item.label}
                                </a>
                            )}
                        </li>
                    ))}
                </ul>
            </nav>
        </aside>
    );
}