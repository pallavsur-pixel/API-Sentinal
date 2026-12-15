import { useState, type FormEvent, type ReactNode } from 'react'
import { Link, Navigate, useNavigate } from 'react-router-dom'
import { Icon } from '../components/Icon'
import { Button } from '../components/ui'
import { useAuth } from '../context/AuthContext'
import { useToast } from '../context/ToastContext'
import { getApiError } from '../services/api'

function AuthBackdrop() {
  return <aside className="auth-aside">
    <div className="auth-brand"><span className="brand-symbol"><Icon name="pulse" size={21} /></span><b>API Sentinel</b></div>
    <div className="auth-aside-content">
      <div className="auth-overline"><i /> LIVE API OBSERVABILITY</div>
      <h1>Know before<br />your users do.</h1>
      <p>One place to watch uptime, understand incidents, and keep every service accountable.</p>
      <div className="auth-capabilities">
        <div><span className="capability-icon"><Icon name="pulse" size={18} /></span><span><b>Continuous checks</b><small>Know when an endpoint needs attention</small></span><span className="capability-arrow">↗</span></div>
        <div><span className="capability-icon capability-amber"><Icon name="alert" size={18} /></span><span><b>Incident history</b><small>See failures and recovery in context</small></span><span className="capability-arrow">↗</span></div>
      </div>
    </div>
    <div className="auth-aside-footer"><span>Built for teams who care about reliability.</span><span>API SENTINEL · 2026</span></div>
  </aside>
}

function AuthFrame({ children }: { children: ReactNode }) {
  return <div className="auth-layout"><AuthBackdrop /><main className="auth-main">{children}</main></div>
}

export function LoginPage() {
  const { login, isAuthenticated } = useAuth()
  const navigate = useNavigate()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  if (isAuthenticated) return <Navigate to="/dashboard" replace />

  async function submit(event: FormEvent) {
    event.preventDefault(); setError('')
    if (!email.trim() || !password) { setError('Enter your email and password to continue.'); return }
    setBusy(true)
    try { await login(email.trim(), password); navigate('/dashboard', { replace: true }) }
    catch (err) { setError(getApiError(err, 'Sign in failed. Check your details and try again.')) }
    finally { setBusy(false) }
  }

  return <AuthFrame><section className="auth-form-card">
    <div className="auth-form-eyebrow">WELCOME BACK</div><h2>Sign in to your workspace</h2><p className="auth-subtitle">Enter your account details to continue.</p>
    <form onSubmit={submit} className="form-stack">
      <label className="field-label">Email address<input autoFocus autoComplete="email" type="email" value={email} onChange={(e) => setEmail(e.target.value)} placeholder="you@company.com" maxLength={254} /></label>
      <label className="field-label">Password<input autoComplete="current-password" type="password" value={password} onChange={(e) => setPassword(e.target.value)} placeholder="Enter your password" maxLength={72} /></label>
      {error && <div className="form-error" role="alert"><span>!</span>{error}</div>}
      <Button type="submit" disabled={busy} className="auth-submit">{busy ? <><span className="button-spinner" /> Signing in…</> : <>Sign in <Icon name="arrow" size={17} /></>}</Button>
    </form>
    <div className="auth-switch">New to API Sentinel? <Link to="/register">Create an account</Link></div>
    <div className="auth-security"><Icon name="shield" size={16} /><span>Your session is protected with secure authentication.</span></div>
  </section></AuthFrame>
}

export function RegisterPage() {
  const { register, isAuthenticated } = useAuth()
  const { show } = useToast()
  const navigate = useNavigate()
  const [name, setName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  if (isAuthenticated) return <Navigate to="/dashboard" replace />

  async function submit(event: FormEvent) {
    event.preventDefault(); setError('')
    if (name.trim().length < 2) { setError('Please enter your name.'); return }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())) { setError('Enter a valid email address.'); return }
    if (password.length < 8 || password.length > 72) { setError('Password must be between 8 and 72 characters.'); return }
    setBusy(true)
    try {
      await register(name.trim(), email.trim(), password)
      show('Account created. Sign in to get started.', 'success')
      navigate('/login', { replace: true })
    } catch (err) { setError(getApiError(err, 'Registration failed. Please try again.')) }
    finally { setBusy(false) }
  }

  return <AuthFrame><section className="auth-form-card auth-form-register">
    <div className="auth-form-eyebrow">GET STARTED</div><h2>Create your account</h2><p className="auth-subtitle">Start monitoring your APIs in a few steps.</p>
    <form onSubmit={submit} className="form-stack">
      <label className="field-label">Full name<input autoFocus autoComplete="name" value={name} onChange={(e) => setName(e.target.value)} placeholder="Ada Lovelace" maxLength={100} /></label>
      <label className="field-label">Email address<input autoComplete="email" type="email" value={email} onChange={(e) => setEmail(e.target.value)} placeholder="you@company.com" maxLength={254} /></label>
      <label className="field-label">Password<input autoComplete="new-password" type="password" value={password} onChange={(e) => setPassword(e.target.value)} placeholder="At least 8 characters" maxLength={72} /><small>Use 8–72 characters.</small></label>
      {error && <div className="form-error" role="alert"><span>!</span>{error}</div>}
      <Button type="submit" disabled={busy} className="auth-submit">{busy ? <><span className="button-spinner" /> Creating account…</> : <>Create account <Icon name="arrow" size={17} /></>}</Button>
    </form>
    <div className="auth-switch">Already have an account? <Link to="/login">Sign in</Link></div>
  </section></AuthFrame>
}
