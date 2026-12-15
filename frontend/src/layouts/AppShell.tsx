import { useState } from 'react'
import { Link, NavLink, Outlet, useLocation } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import { Icon } from '../components/Icon'
import { Button } from '../components/ui'

const navigation = [
  { to: '/dashboard', label: 'Overview', icon: 'grid' },
  { to: '/monitors', label: 'Monitors', icon: 'pulse' },
  { to: '/incidents', label: 'Incidents', icon: 'alert' },
]

function titleFor(path: string) {
  if (path.includes('/incidents/')) return 'Incident details'
  if (path.includes('/monitors/new')) return 'Add monitor'
  if (path.includes('/edit')) return 'Edit monitor'
  if (path.startsWith('/monitors/')) return 'Monitor details'
  if (path.startsWith('/incidents')) return 'Incident management'
  if (path.startsWith('/monitors')) return 'Monitor management'
  return 'System overview'
}

export function AppShell() {
  const [menuOpen, setMenuOpen] = useState(false)
  const { user, logout } = useAuth()
  const location = useLocation()
  const title = titleFor(location.pathname)

  return <div className="app-shell">
    {menuOpen && <button className="mobile-scrim" onClick={() => setMenuOpen(false)} aria-label="Close navigation" />}
    <aside className={`sidebar ${menuOpen ? 'sidebar-open' : ''}`}>
      <Link to="/dashboard" className="brand" onClick={() => setMenuOpen(false)}>
        <span className="brand-symbol"><Icon name="pulse" size={21} /></span>
        <span><b>API Sentinel</b><small>MONITORING PLATFORM</small></span>
      </Link>
      <div className="side-label">WORKSPACE</div>
      <nav className="side-nav">
        {navigation.map((item) => <NavLink key={item.to} to={item.to} onClick={() => setMenuOpen(false)} className={({ isActive }) => `nav-link ${isActive ? 'nav-active' : ''}`}>
          <Icon name={item.icon} size={18} /><span>{item.label}</span>
          {item.to === '/incidents' && <span className="nav-live-dot" />}
        </NavLink>)}
      </nav>
      <div className="sidebar-bottom">
        <div className="sidebar-tip"><span className="tip-icon"><Icon name="shield" size={17} /></span><div><b>Always watching</b><p>Your monitors run in the background, around the clock.</p></div></div>
        <div className="account-row">
          <span className="avatar">{user?.name?.trim()?.[0]?.toUpperCase() || 'U'}</span>
          <span className="account-copy"><b>{user?.name || 'Account'}</b><small>{user?.email}</small></span>
          <button className="icon-button logout-button" onClick={logout} title="Sign out" aria-label="Sign out"><Icon name="logout" size={17} /></button>
        </div>
      </div>
    </aside>

    <div className="app-main">
      <header className="topbar">
        <button className="mobile-menu icon-button" onClick={() => setMenuOpen(true)} aria-label="Open navigation"><Icon name="menu" /></button>
        <div className="breadcrumbs"><span>Workspace</span><Icon name="chevron" size={14} /><b>{title}</b></div>
        <div className="topbar-actions">
          <span className="system-status"><i />Monitoring active</span>
          <span className="topbar-divider" />
          <span className="avatar avatar-small">{user?.name?.trim()?.[0]?.toUpperCase() || 'U'}</span>
          <Button variant="ghost" className="topbar-logout" onClick={logout}>Sign out</Button>
        </div>
      </header>
      <main className="main-content"><Outlet /></main>
      <footer className="footer"><span>API Sentinel</span><span>Background monitoring, made visible.</span><a href="/swagger-ui.html" target="_blank" rel="noreferrer">API documentation <Icon name="external" size={13} /></a></footer>
    </div>
  </div>
}
