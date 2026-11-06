import { useCallback, useEffect, useState } from 'react';
import { Mail, Plus, Users } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import api, { errMsg } from '../services/api';
import { Empty, Field, Modal, PageHeader, Spinner } from '../components/ui';

const NEW_MANAGER = '__new__';

function UserModal({ title, fixedRole, users, onClose, onCreated }) {
  const toast = useToast();
  const [f, setF] = useState({ name: '', email: '', role: fixedRole || 'EMPLOYEE', managerId: '' });
  const [busy, setBusy] = useState(false);
  const submit = async (e) => {
    e.preventDefault();
    setBusy(true);
    try {
      const { data } = await api.post('/users', { ...f, managerId: f.managerId || null });
      toast.success(`${data.name} created — a random password was emailed to ${data.email}`);
      onCreated(data);
    } catch (err) { toast.error(errMsg(err)); }
    setBusy(false);
  };
  return (
    <Modal title={title} onClose={onClose}>
      <form onSubmit={submit} className="space-y-4">
        <Field label="Name"><input className="input" required autoFocus value={f.name} onChange={(e) => setF({ ...f, name: e.target.value })} /></Field>
        <Field label="Email" hint="A randomly generated password is emailed here"><input type="email" className="input" required value={f.email} onChange={(e) => setF({ ...f, email: e.target.value })} /></Field>
        {!fixedRole && (
          <div className="grid grid-cols-2 gap-4">
            <Field label="Role"><select className="input" value={f.role} onChange={(e) => setF({ ...f, role: e.target.value })}><option value="EMPLOYEE">Employee</option><option value="MANAGER">Manager</option></select></Field>
            <Field label="Manager"><select className="input" value={f.managerId} onChange={(e) => setF({ ...f, managerId: e.target.value })}><option value="">None</option>{users.filter((u) => u.role !== 'EMPLOYEE').map((u) => <option key={u.id} value={u.id}>{u.name}</option>)}</select></Field>
          </div>
        )}
        <button className="btn-primary w-full" disabled={busy}>{busy ? 'Creating…' : 'Create user'}</button>
      </form>
    </Modal>
  );
}

export default function UsersPage() {
  const { user: me } = useAuth();
  const toast = useToast();
  const [users, setUsers] = useState(null);
  const [modal, setModal] = useState(null); // {for?: userId} manager-on-the-fly, or 'new'

  const load = useCallback(() => api.get('/users').then((r) => setUsers(r.data)), []);
  useEffect(() => { load(); }, [load]);

  const patch = async (u, body, msg) => {
    try { await api.put(`/users/${u.id}`, body); msg && toast.success(msg); load(); } catch (e) { toast.error(errMsg(e)); }
  };
  const sendPassword = async (u) => {
    try { const r = await api.post(`/users/${u.id}/send-password`); toast.success(`${r.data.message} (${u.email})`); } catch (e) { toast.error(errMsg(e)); }
  };

  if (!users) return <Spinner />;
  const managers = users.filter((u) => u.role !== 'EMPLOYEE');

  return (
    <>
      <PageHeader title="Users" subtitle="Create users, assign roles and managers">
        <button className="btn-primary" onClick={() => setModal({ type: 'new' })}><Plus size={16} />New user</button>
      </PageHeader>

      <div className="card overflow-hidden">
        {users.length <= 1 ? <Empty icon={Users} title="It's just you so far" hint="Create managers and employees. They'll receive a randomly generated password by email." /> : null}
        <div className="overflow-x-auto">
          <table className="w-full min-w-[800px]">
            <thead className="border-b border-border bg-surface2/50"><tr><th className="th">User</th><th className="th">Role</th><th className="th">Manager</th><th className="th">Email</th><th className="th">Active</th><th className="th" /></tr></thead>
            <tbody>
              {users.map((u) => (
                <tr key={u.id} className={`border-b border-border last:border-0 ${u.active ? '' : 'opacity-50'}`}>
                  <td className="td font-medium">{u.name}{u.id === me.id && <span className="ml-2 text-xs text-muted">(you)</span>}</td>
                  <td className="td">
                    {u.role === 'ADMIN' ? <span className="rounded-full bg-accent-soft px-2.5 py-1 text-xs font-bold text-accent">ADMIN</span> : (
                      <select className="input !w-auto !py-1.5" value={u.role} onChange={(e) => patch(u, { role: e.target.value }, 'Role updated')}>
                        <option value="EMPLOYEE">Employee</option><option value="MANAGER">Manager</option>
                      </select>
                    )}
                  </td>
                  <td className="td">
                    {u.role === 'ADMIN' ? <span className="text-muted">—</span> : (
                      <select className="input !w-auto !py-1.5" value={u.managerId || ''} onChange={(e) => {
                        if (e.target.value === NEW_MANAGER) setModal({ type: 'manager', forUser: u });
                        else if (e.target.value === '') patch(u, { clearManager: true }, 'Manager removed');
                        else patch(u, { managerId: Number(e.target.value) }, 'Manager updated');
                      }}>
                        <option value="">None</option>
                        {managers.filter((m) => m.id !== u.id).map((m) => <option key={m.id} value={m.id}>{m.name}</option>)}
                        <option value={NEW_MANAGER}>＋ Create new manager…</option>
                      </select>
                    )}
                  </td>
                  <td className="td text-muted">{u.email}</td>
                  <td className="td">
                    <input type="checkbox" className="h-4 w-4 accent-[var(--accent)]" checked={u.active} disabled={u.role === 'ADMIN'} onChange={(e) => patch(u, { active: e.target.checked }, e.target.checked ? 'User activated' : 'User deactivated')} />
                  </td>
                  <td className="td text-right"><button className="btn-secondary btn-sm" onClick={() => sendPassword(u)}><Mail size={14} />Send password</button></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {modal?.type === 'new' && <UserModal title="New user" users={users} onClose={() => setModal(null)} onCreated={() => { setModal(null); load(); }} />}
      {modal?.type === 'manager' && (
        <UserModal title={`New manager for ${modal.forUser.name}`} fixedRole="MANAGER" users={users} onClose={() => setModal(null)}
          onCreated={async (m) => { await api.put(`/users/${modal.forUser.id}`, { managerId: m.id }).catch(() => {}); setModal(null); load(); }} />
      )}
    </>
  );
}
