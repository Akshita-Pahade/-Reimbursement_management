import { useEffect, useRef, useState } from 'react';
import { NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { Bell, CheckSquare, LayoutDashboard, LogOut, Menu, Moon, Receipt, ScrollText, Sun, Users, KeyRound } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import api, { errMsg } from '../services/api';
import { Field, Modal } from './ui';
import { fmtDateTime } from '../lib/format';

const ROLE_STYLE = { ADMIN: 'bg-accent-soft text-accent', MANAGER: 'bg-blue-soft text-blue', EMPLOYEE: 'bg-green-soft text-green' };

function NotificationBell() {
  const [open, setOpen] = useState(false);
  const [data, setData] = useState({ items: [], unread: 0 });
  const ref = useRef();
  const navigate = useNavigate();

  const load = () => api.get('/notifications').then((r) => setData(r.data)).catch(() => {});
  useEffect(() => {
    load();
    const t = setInterval(load, 30000);
    const close = (e) => ref.current && !ref.current.contains(e.target) && setOpen(false);
    document.addEventListener('mousedown', close);
    return () => { clearInterval(t); document.removeEventListener('mousedown', close); };
  }, []);

  const toggle = async () => {
    const next = !open;
    setOpen(next);
    if (next && data.unread) {
      await api.post('/notifications/read-all').catch(() => {});
      setTimeout(load, 1500);
    }
  };

  return (
    <div className="relative" ref={ref}>
      <button className="btn-ghost relative !p-2.5" onClick={toggle} aria-label="Notifications">
        <Bell size={18} />
        {data.unread > 0 && <span className="absolute right-1.5 top-1.5 flex h-4 min-w-4 items-center justify-center rounded-full bg-red px-1 text-[10px] font-bold text-white">{data.unread}</span>}
      </button>
      {open && (
        <div className="rise card absolute right-0 z-40 mt-2 w-80 overflow-hidden">
          <div className="border-b border-border px-4 py-3 text-sm font-semibold">Notifications</div>
          <div className="max-h-96 overflow-auto">
            {data.items.length === 0 && <p className="px-4 py-8 text-center text-sm text-muted">You're all caught up.</p>}
            {data.items.map((n) => (
              <button key={n.id} onClick={() => { setOpen(false); n.expenseId && navigate(`/expenses/${n.expenseId}`); }}
                className={`block w-full border-b border-border px-4 py-3 text-left text-sm last:border-0 hover:bg-surface2 ${n.read ? 'text-muted' : ''}`}>
                <p>{n.message}</p>
                <p className="mt-1 text-xs text-muted">{fmtDateTime(n.createdAt)}</p>
              </button>
            ))}
          </div>
        </div>
      )}
    </div>
  );
}

function PasswordModal({ onClose }) {
  const toast = useToast();
  const [f, setF] = useState({ currentPassword: '', newPassword: '' });
  const [busy, setBusy] = useState(false);
  const save = async (e) => {
    e.preventDefault();
    setBusy(true);
    try {
      await api.post('/auth/change-password', f);
      toast.success('Password updated');
      onClose();
    } catch (err) { toast.error(errMsg(err)); }
    setBusy(false);
  };
  return (
    <Modal title="Change password" onClose={onClose}>
      <form onSubmit={save} className="space-y-4">
        <Field label="Current password"><input type="password" className="input" required value={f.currentPassword} onChange={(e) => setF({ ...f, currentPassword: e.target.value })} /></Field>
        <Field label="New password" hint="At least 6 characters"><input type="password" className="input" required minLength={6} value={f.newPassword} onChange={(e) => setF({ ...f, newPassword: e.target.value })} /></Field>
        <button className="btn-primary w-full" disabled={busy}>{busy ? 'Saving…' : 'Update password'}</button>
      </form>
    </Modal>
  );
}

export default function Layout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const loc = useLocation();
  const [dark, setDark] = useState(document.documentElement.classList.contains('dark'));
  const [menu, setMenu] = useState(false);
  const [pwd, setPwd] = useState(false);

  const toggleTheme = () => {
    const next = !dark;
    setDark(next);
    document.documentElement.classList.toggle('dark', next);
    try { localStorage.setItem('theme', next ? 'dark' : 'light'); } catch { /* ignore */ }
  };

  const nav = [
    { to: '/dashboard', label: 'Dashboard', icon: LayoutDashboard },
    { to: '/expenses', label: 'Expenses', icon: Receipt },
    ...(user.role !== 'EMPLOYEE' ? [{ to: '/approvals', label: 'Approvals', icon: CheckSquare }] : []),
    ...(user.role === 'ADMIN' ? [{ to: '/users', label: 'Users', icon: Users }, { to: '/rules', label: 'Approval rules', icon: ScrollText }] : []),
  ];
  const initials = user.name.split(' ').map((p) => p[0]).slice(0, 2).join('').toUpperCase();

  return (
    <div className="min-h-screen lg:flex">
      {menu && <div className="fixed inset-0 z-30 bg-black/40 lg:hidden" onClick={() => setMenu(false)} />}
      <aside className={`fixed inset-y-0 left-0 z-40 flex w-64 flex-col border-r border-border bg-surface p-4 backdrop-blur-xl transition-transform duration-500 lg:sticky lg:top-0 lg:h-screen lg:translate-x-0 ${menu ? 'translate-x-0' : '-translate-x-full'}`}>
        <div className="mb-8 flex items-center gap-2.5 px-3 pt-2">
          <div>
            <p className="text-lg font-bold leading-none tracking-tight">ExpenseFlow</p>
            <p className="mt-1 max-w-[150px] truncate text-xs text-muted">{user.company.name}</p>
          </div>
        </div>
        <nav className="flex flex-1 flex-col gap-1">
          {nav.map(({ to, label, icon: Icon }) => (
            <NavLink key={to} to={to} onClick={() => setMenu(false)}
              className={({ isActive }) => `group flex items-center gap-3 rounded-xl border px-3 py-2.5 text-sm font-medium transition-all duration-300 ${isActive ? 'border-accent/30 bg-accent-soft text-accent' : 'border-transparent text-muted hover:translate-x-1 hover:bg-surface2 hover:text-text'}`}>
              <Icon size={17} />{label}
            </NavLink>
          ))}
        </nav>
        <div className="rounded-xl border border-border bg-surface2 p-3 text-xs text-muted">
          Base currency <span className="float-right font-bold text-text">{user.company.currency}</span>
        </div>
      </aside>

      <div className="min-w-0 flex-1">
        <header className="sticky top-0 z-20 flex items-center justify-between border-b border-border bg-bg/70 px-4 py-3 backdrop-blur-xl lg:px-8">
          <button className="btn-ghost !p-2.5 lg:hidden" onClick={() => setMenu(true)} aria-label="Menu"><Menu size={20} /></button>
          <div className="hidden text-sm font-medium text-muted capitalize lg:block">{loc.pathname.split('/')[1] || 'dashboard'}</div>
          <div className="flex items-center gap-1">
            <button className="btn-ghost !p-2.5" onClick={toggleTheme} aria-label="Toggle theme">{dark ? <Sun size={18} /> : <Moon size={18} />}</button>
            <NotificationBell />
            <div className="ml-2 flex items-center gap-3 border-l border-border pl-4">
              <div className="hidden text-right sm:block">
                <p className="text-sm font-semibold leading-tight">{user.name}</p>
                <span className={`mt-0.5 inline-block rounded-full px-2 py-0.5 text-[10px] font-bold uppercase ${ROLE_STYLE[user.role]}`}>{user.role}</span>
              </div>
              <div className="flex h-9 w-9 items-center justify-center rounded-full bg-accent text-sm font-bold text-white dark:text-slate-900">{initials}</div>
              <button className="btn-ghost !p-2.5" onClick={() => setPwd(true)} aria-label="Change password" title="Change password"><KeyRound size={17} /></button>
              <button className="btn-ghost !p-2.5" onClick={() => { logout(); navigate('/login'); }} aria-label="Sign out" title="Sign out"><LogOut size={17} /></button>
            </div>
          </div>
        </header>
        <main key={loc.pathname} className="rise mx-auto max-w-7xl p-4 lg:p-8"><Outlet /></main>
      </div>
      {pwd && <PasswordModal onClose={() => setPwd(false)} />}
    </div>
  );
}
