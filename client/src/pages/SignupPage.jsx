import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import api, { errMsg } from '../services/api';
import { Field } from '../components/ui';
import AuthShell from './AuthShell';

export default function SignupPage() {
  const { signup } = useAuth();
  const [countries, setCountries] = useState([]);
  const [form, setForm] = useState({ name: '', email: '', companyName: '', password: '', confirmPassword: '', country: '' });
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => { api.get('/meta/countries').then((r) => setCountries(r.data)).catch(() => setError('Could not load countries — is the backend running?')); }, []);
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });
  const picked = countries.find((c) => c.code === form.country);

  const submit = async (e) => {
    e.preventDefault();
    setError('');
    if (form.password !== form.confirmPassword) return setError('Passwords do not match');
    setBusy(true);
    try { await signup(form); } catch (err) { setError(errMsg(err, 'Signup failed')); }
    setBusy(false);
  };

  return (
    <AuthShell title="Create your company" subtitle="You'll be the admin. Add managers and employees afterwards.">
      <form onSubmit={submit} className="space-y-4">
        <div className="grid gap-4 sm:grid-cols-2">
          <Field label="Your name"><input className="input" required value={form.name} onChange={set('name')} /></Field>
          <Field label="Company name"><input className="input" value={form.companyName} onChange={set('companyName')} placeholder="Optional" /></Field>
        </div>
        <Field label="Email"><input type="email" className="input" required value={form.email} onChange={set('email')} /></Field>
        <div className="grid gap-4 sm:grid-cols-2">
          <Field label="Password"><input type="password" className="input" required minLength={6} value={form.password} onChange={set('password')} /></Field>
          <Field label="Confirm password"><input type="password" className="input" required value={form.confirmPassword} onChange={set('confirmPassword')} /></Field>
        </div>
        <Field label="Country" hint={picked ? `Company base currency will be ${picked.currency}` : 'Your country sets the company base currency'}>
          <select className="input" required value={form.country} onChange={set('country')}>
            <option value="">Select a country…</option>
            {countries.map((c) => <option key={c.code} value={c.code}>{c.name} ({c.currency})</option>)}
          </select>
        </Field>
        {error && <p className="rounded-xl bg-red-soft px-3.5 py-2.5 text-sm text-red">{error}</p>}
        <button className="btn-primary w-full" disabled={busy}>{busy ? 'Creating…' : 'Create account'}</button>
        <p className="text-center text-sm text-muted">Already have an account? <Link to="/login" className="font-semibold text-accent hover:underline">Sign in</Link></p>
      </form>
    </AuthShell>
  );
}
