import { createContext, useContext, useEffect, useState } from 'react';
import { Link, NavLink, Navigate, Route, Routes, useLocation, useNavigate } from 'react-router-dom';
import {
  ArrowUpRight, BriefcaseBusiness, ChevronDown, CircleUserRound, FileCheck2, FileText,
  LayoutDashboard, LogOut, Menu, MessageSquareText, Sparkles, X,
} from 'lucide-react';
import { api } from './api.js';
import { Dashboard, History, Interview, Profile, ResumeBuilder, ResumeAnalyzer } from './pages.jsx';

const AuthContext = createContext(null);
export const useAuth = () => useContext(AuthContext);

function AuthPage() {
  const [signup, setSignup] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const navigate = useNavigate();
  const { setUser } = useAuth();
  async function submit(event) {
    event.preventDefault();
    setBusy(true); setError('');
    const form = Object.fromEntries(new FormData(event.currentTarget));
    try {
      const result = await api(`/auth/${signup ? 'register' : 'login'}`, { method: 'POST', body: JSON.stringify(form) });
      localStorage.setItem('hirecraft-token', result.token);
      setUser(result.user);
      navigate('/app');
    } catch (e) { setError(e.message); } finally { setBusy(false); }
  }
  return (
    <main className="auth-page">
      <section className="auth-story">
        <Link className="brand brand-light" to="/"><span className="brand-mark"><Sparkles size={18} /></span>hirecraft</Link>
        <div className="story-copy">
          <div className="eyebrow eyebrow-light"><span className="eyebrow-dot" /> YOUR NEXT CHAPTER STARTS HERE</div>
          <h1>Make your next move <em>your best one.</em></h1>
          <p>Practice with purpose, build a resume that feels like you, and show up ready for what’s next.</p>
          <div className="story-points">
            <span><MessageSquareText size={17} /> Practice real interview conversations</span>
            <span><FileText size={17} /> Shape your story into a standout resume</span>
            <span><FileCheck2 size={17} /> Find the fit between you and the role</span>
          </div>
        </div>
        <div className="story-foot">A little more prepared changes everything.</div>
      </section>
      <section className="auth-form-side">
        <div className="auth-mobile-brand"><Link className="brand" to="/"><span className="brand-mark"><Sparkles size={18} /></span>hirecraft</Link></div>
        <div className="auth-form-wrap">
          <span className="auth-kicker">{signup ? 'YOUR CAREER TOOLKIT' : 'WELCOME BACK'}</span>
          <h2>{signup ? 'Create your account' : 'Good to see you again.'}</h2>
          <p className="muted">{signup ? 'Start building momentum, one thoughtful step at a time.' : 'Pick up right where your next opportunity begins.'}</p>
          <form onSubmit={submit} className="form-stack">
            {signup && <label>Your name<input name="name" autoComplete="name" required minLength="2" placeholder="Alex Morgan" /></label>}
            <label>Email address<input name="email" type="email" autoComplete="email" required placeholder="you@example.com" /></label>
            <label>Password<input name="password" type="password" autoComplete={signup ? 'new-password' : 'current-password'} required minLength="8" placeholder="At least 8 characters" /></label>
            {error && <div className="alert alert-error">{error}</div>}
            <button className="button button-primary button-wide" disabled={busy}>{busy ? 'Please wait…' : signup ? 'Create account' : 'Sign in'} <ArrowUpRight size={17} /></button>
          </form>
          <p className="switch-auth">{signup ? 'Already have an account?' : 'New to HireCraft?'} <button onClick={() => { setSignup(!signup); setError(''); }}>{signup ? 'Sign in' : 'Create account'}</button></p>
          <p className="auth-note">Your account is private. Your resume data is never used to invent experience.</p>
        </div>
        <div className="auth-bottom">Thoughtful tools for the work you want to do.</div>
      </section>
    </main>
  );
}

const navItems = [
  { to: '/app', label: 'Overview', icon: LayoutDashboard, end: true },
  { to: '/app/interview', label: 'Mock interview', icon: MessageSquareText },
  { to: '/app/resume', label: 'Resume builder', icon: FileText },
  { to: '/app/analyzer', label: 'ATS analyzer', icon: FileCheck2 },
  { to: '/app/history', label: 'Your history', icon: BriefcaseBusiness },
];

function Shell({ children }) {
  const { user, setUser } = useAuth();
  const [mobileOpen, setMobileOpen] = useState(false);
  const location = useLocation();
  useEffect(() => setMobileOpen(false), [location.pathname]);
  function signOut() {
    localStorage.removeItem('hirecraft-token');
    setUser(null);
  }
  return (
    <div className="app-shell">
      {mobileOpen && <button className="mobile-backdrop" onClick={() => setMobileOpen(false)} aria-label="Close navigation" />}
      <aside className={`sidebar ${mobileOpen ? 'sidebar-open' : ''}`}>
        <Link to="/app" className="brand"><span className="brand-mark"><Sparkles size={18} /></span>hirecraft<span className="brand-period">.</span></Link>
        <div className="workspace-label">YOUR WORKSPACE</div>
        <nav className="side-nav">
          {navItems.map(({ to, label, icon: Icon, end }) => <NavLink key={to} to={to} end={end} className={({ isActive }) => `nav-link ${isActive ? 'nav-active' : ''}`}><Icon size={18} strokeWidth={1.8} /><span>{label}</span>{label === 'Mock interview' && <span className="nav-new">AI</span>}</NavLink>)}
        </nav>
        <div className="sidebar-bottom">
          <div className="sidebar-tip"><div className="tip-icon"><Sparkles size={16} /></div><strong>A small step adds up.</strong><p>Make time for one focused practice today.</p></div>
          <NavLink to="/app/profile" className="account-link"><span className="avatar">{user?.name?.slice(0, 1)?.toUpperCase() || 'U'}</span><span className="account-name"><strong>{user?.name || 'Your account'}</strong><small>Personal workspace</small></span><ChevronDown size={16} /></NavLink>
        </div>
      </aside>
      <div className="main-wrap">
        <header className="topbar">
          <button className="icon-button mobile-menu" onClick={() => setMobileOpen(!mobileOpen)} aria-label="Toggle navigation">{mobileOpen ? <X size={20} /> : <Menu size={20} />}</button>
          <span className="breadcrumb">Career workspace <span>/</span> <b>{navItems.find((item) => item.to === location.pathname)?.label || (location.pathname.includes('profile') ? 'Your profile' : 'Workspace')}</b></span>
          <div className="topbar-right"><span className="topbar-greeting">A good day to grow, {user?.name?.split(' ')[0] || 'there'}.</span><Link className="top-avatar" to="/app/profile">{user?.name?.slice(0, 1)?.toUpperCase() || 'U'}</Link><button className="icon-button signout" onClick={signOut} title="Sign out"><LogOut size={17} /></button></div>
        </header>
        <main className="content-area">{children}</main>
      </div>
    </div>
  );
}

function Protected({ children }) {
  const { user, loading } = useAuth();
  if (loading) return <div className="app-loading"><span className="loading-dot" /> Preparing your workspace…</div>;
  return user ? <Shell>{children}</Shell> : <Navigate to="/login" replace />;
}

export default function App() {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(Boolean(localStorage.getItem('hirecraft-token')));
  useEffect(() => {
    if (!localStorage.getItem('hirecraft-token')) return;
    api('/auth/me').then(setUser).catch(() => localStorage.removeItem('hirecraft-token')).finally(() => setLoading(false));
  }, []);
  return (
    <AuthContext.Provider value={{ user, setUser, loading }}>
      <Routes>
        <Route path="/" element={<Navigate to={user ? '/app' : '/login'} replace />} />
        <Route path="/login" element={user ? <Navigate to="/app" replace /> : <AuthPage />} />
        <Route path="/app" element={<Protected><Dashboard /></Protected>} />
        <Route path="/app/interview" element={<Protected><Interview /></Protected>} />
        <Route path="/app/resume" element={<Protected><ResumeBuilder /></Protected>} />
        <Route path="/app/analyzer" element={<Protected><ResumeAnalyzer /></Protected>} />
        <Route path="/app/history" element={<Protected><History /></Protected>} />
        <Route path="/app/profile" element={<Protected><Profile /></Protected>} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </AuthContext.Provider>
  );
}
