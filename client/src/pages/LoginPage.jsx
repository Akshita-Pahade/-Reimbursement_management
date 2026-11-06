import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import api, { errMsg } from '../services/api';
import { Field, Modal } from '../components/ui';
import AuthShell from './AuthShell';

const DEMOS = [
  { role: 'Admin', email: 'admin@acme.com', password: 'admin123' },
  { role: 'Manager', email: 'manager@acme.com', password: 'manager123' },
  { role: 'Approver', email: 'john@acme.com', password: 'manager123' },
  { role: 'Employee', email: 'alice@acme.com', password: 'employee123' },
];

export default function LoginPage() {
  const { login } = useAuth();
  const toast = useToast();
  const [form, setForm] = useState({ email: '', password: '' });
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [forgot, setForgot] = useState(false);
  const [fEmail, setFEmail] = useState('');

  const submit = async (e, creds = form) => {
    e?.preventDefault();
    setBusy(true);
    setError('');
    try { await login(creds.email, creds.password); } catch (err) { setError(errMsg(err, 'Login failed')); }
    setBusy(false);
  };

  const sendForgot = async (e) => {
    e.preventDefault();
    try {
      const r = await api.post('/auth/forgot-password', { email: fEmail });
      toast.success(r.data.message);
      setForgot(false);
    } catch (err) { toast.error(errMsg(err)); }
  };

  return (
    <AuthShell title="Welcome back" subtitle="Sign in to manage and approve expenses.">
      <form onSubmit={submit} className="space-y-4">
        <Field label="Email"><input type="email" className="input" required autoFocus value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} placeholder="you@company.com" /></Field>
        <Field label="Password"><input type="password" className="input" required value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} placeholder="••••••••" /></Field>
        {error && <p className="rounded-xl bg-red-soft px-3.5 py-2.5 text-sm text-red">{error}</p>}
        <button className="btn-primary w-full" disabled={busy}>{busy ? 'Signing in…' : 'Sign in'}</button>
        <div className="flex justify-between text-sm">
          <button type="button" className="font-medium text-accent hover:underline" onClick={() => setForgot(true)}>Forgot password?</button>
          <span className="text-muted">No account? <Link to="/signup" className="font-semibold text-accent hover:underline">Sign up</Link></span>
        </div>
      </form>

      <div className="mt-10 rounded-2xl border border-dashed border-border p-4">
        <p className="mb-3 text-xs font-semibold uppercase tracking-wide text-muted">Demo logins — click to sign in</p>
        <div className="grid grid-cols-2 gap-2">
          {DEMOS.map((d) => (
            <button key={d.email} type="button" disabled={busy} className="btn-secondary !justify-start !py-2 text-left" onClick={() => submit(null, d)}>
              <span><span className="block text-sm">{d.role}</span><span className="block text-[11px] font-normal text-muted">{d.email}</span></span>
            </button>
          ))}
        </div>
      </div>

      {forgot && (
        <Modal title="Reset your password" onClose={() => setForgot(false)}>
          <form onSubmit={sendForgot} className="space-y-4">
            <p className="text-sm text-muted">We'll email you a new randomly generated password. You can change it after signing in.</p>
            <Field label="Email"><input type="email" required className="input" value={fEmail} onChange={(e) => setFEmail(e.target.value)} /></Field>
            <button className="btn-primary w-full">Send new password</button>
          </form>
        </Modal>
      )}
    </AuthShell>
  );
}
