import { useCallback, useEffect, useState } from 'react';
import { ArrowDown, ArrowUp, Info, Plus, ScrollText, Trash2 } from 'lucide-react';
import { useToast } from '../context/ToastContext';
import api, { errMsg } from '../services/api';
import { Field, PageHeader, Spinner } from '../components/ui';

const blank = (u) => ({ description: '', managerId: u.managerId || '', managerIsApprover: !!u.managerId, sequential: false, minApprovalPercentage: '', approvers: [] });

function Hint({ children }) {
  return <p className="mt-2 flex gap-2 rounded-xl bg-surface2 px-3.5 py-2.5 text-xs leading-relaxed text-muted"><Info size={14} className="mt-0.5 shrink-0" /><span>{children}</span></p>;
}

export default function RulesPage() {
  const toast = useToast();
  const [users, setUsers] = useState(null);
  const [rules, setRules] = useState([]);
  const [sel, setSel] = useState(null);
  const [form, setForm] = useState(null);
  const [hasRule, setHasRule] = useState(false);
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    const [u, r] = await Promise.all([api.get('/users'), api.get('/rules')]);
    setUsers(u.data);
    setRules(r.data);
    return { users: u.data, rules: r.data };
  }, []);
  useEffect(() => { load(); }, [load]);

  const pick = (u, rs = rules) => {
    setSel(u);
    const r = rs.find((x) => x.userId === u.id);
    setHasRule(!!r);
    setForm(r ? {
      description: r.description || '', managerId: r.managerId || '', managerIsApprover: r.managerIsApprover, sequential: r.sequential,
      minApprovalPercentage: r.minApprovalPercentage ?? '', approvers: r.approvers.map((a) => ({ userId: a.userId, required: a.required })),
    } : blank(u));
  };

  const save = async () => {
    setBusy(true);
    try {
      await api.put(`/rules/user/${sel.id}`, {
        ...form, managerId: form.managerId ? Number(form.managerId) : null,
        minApprovalPercentage: form.minApprovalPercentage === '' ? null : Number(form.minApprovalPercentage),
      });
      toast.success('Approval rule saved');
      const fresh = await load();
      const updated = fresh.users.find((x) => x.id === sel.id);
      pick(updated, fresh.rules);
    } catch (e) { toast.error(errMsg(e)); }
    setBusy(false);
  };

  const remove = async () => {
    if (!confirm(`Remove the rule for ${sel.name}? Their expenses will go to their manager instead.`)) return;
    try { await api.delete(`/rules/user/${sel.id}`); toast.success('Rule removed'); const f = await load(); pick(sel, f.rules); } catch (e) { toast.error(errMsg(e)); }
  };

  if (!users) return <Spinner />;
  const members = users.filter((u) => u.role !== 'ADMIN' && u.active);
  const eligible = (extra) => users.filter((u) => u.active && u.id !== sel?.id && (!form.approvers.some((a) => a.userId === u.id) || u.id === extra));
  const move = (i, d) => {
    const a = [...form.approvers];
    [a[i], a[i + d]] = [a[i + d], a[i]];
    setForm({ ...form, approvers: a });
  };
  const upd = (i, patch) => setForm({ ...form, approvers: form.approvers.map((a, j) => (j === i ? { ...a, ...patch } : a)) });
  const nameOf = (id) => users.find((u) => u.id === id)?.name;

  return (
    <>
      <PageHeader title="Approval rules" subtitle="Decide who approves each person's expenses and how" />
      <div className="grid gap-6 lg:grid-cols-[280px_1fr]">
        <div className="card h-fit overflow-hidden">
          <p className="border-b border-border px-4 py-3 text-xs font-semibold uppercase tracking-wide text-muted">Users</p>
          {members.length === 0 && <p className="p-6 text-center text-sm text-muted">Create users first.</p>}
          {members.map((u) => {
            const r = rules.find((x) => x.userId === u.id);
            return (
              <button key={u.id} onClick={() => pick(u)} className={`flex w-full items-center justify-between gap-2 border-b border-border px-4 py-3 text-left transition last:border-0 hover:bg-surface2 ${sel?.id === u.id ? 'bg-accent-soft' : ''}`}>
                <span><span className="block text-sm font-medium">{u.name}</span><span className="text-xs text-muted">{u.role === 'MANAGER' ? 'Manager' : 'Employee'}</span></span>
                <span className={`rounded-full px-2 py-0.5 text-[10px] font-bold uppercase ${r ? 'bg-green-soft text-green' : 'bg-surface2 text-muted'}`}>{r ? 'Rule set' : 'Default'}</span>
              </button>
            );
          })}
        </div>

        {!sel ? (
          <div className="card flex flex-col items-center justify-center gap-2 p-16 text-center"><div className="rounded-2xl bg-accent-soft p-3 text-accent"><ScrollText size={26} /></div><p className="font-semibold">Select a user</p><p className="max-w-sm text-sm text-muted">Without a rule, expenses go to the user's manager (or the admin if they have none).</p></div>
        ) : (
          <div className="card space-y-7 p-6">
            <div className="grid gap-5 sm:grid-cols-2">
              <Field label="User"><input className="input" disabled value={sel.name} /></Field>
              <Field label="Manager" hint="Defaults to the manager set on the user record; change it here if needed.">
                <select className="input" value={form.managerId} onChange={(e) => setForm({ ...form, managerId: e.target.value, managerIsApprover: e.target.value ? form.managerIsApprover : false })}>
                  <option value="">None</option>
                  {users.filter((u) => u.id !== sel.id && u.active && u.role !== 'EMPLOYEE').map((u) => <option key={u.id} value={u.id}>{u.name}</option>)}
                </select>
              </Field>
              <div className="sm:col-span-2"><Field label="Description about rules"><input className="input" value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} placeholder="e.g. Approval rule for miscellaneous expenses" /></Field></div>
            </div>

            <div>
              <label className="flex cursor-pointer items-center gap-3 font-semibold">
                <input type="checkbox" className="h-4 w-4 accent-[var(--accent)]" disabled={!form.managerId} checked={form.managerIsApprover} onChange={(e) => setForm({ ...form, managerIsApprover: e.target.checked })} />
                Is manager an approver?
              </label>
              <Hint>If checked, the request goes to {nameOf(Number(form.managerId)) || 'the manager'} first, before going to the other approvers. A manager rejection rejects the request.</Hint>
            </div>

            <div>
              <div className="mb-3 flex items-center justify-between"><h3 className="font-semibold">Approvers</h3>
                <button className="btn-secondary btn-sm" onClick={() => setForm({ ...form, approvers: [...form.approvers, { userId: '', required: false }] })}><Plus size={14} />Add approver</button>
              </div>
              {form.approvers.length === 0 ? <p className="rounded-xl border border-dashed border-border p-6 text-center text-sm text-muted">No approvers yet.</p> : (
                <div className="overflow-hidden rounded-xl border border-border">
                  <table className="w-full">
                    <thead className="bg-surface2/50"><tr><th className="th w-12">#</th><th className="th">User</th><th className="th text-center">Required</th><th className="th" /></tr></thead>
                    <tbody>
                      {form.approvers.map((a, i) => (
                        <tr key={i} className="border-t border-border">
                          <td className="td font-bold text-muted">{i + 1}</td>
                          <td className="td">
                            <select className="input !py-2" value={a.userId} onChange={(e) => upd(i, { userId: Number(e.target.value) })}>
                              <option value="">Select user…</option>
                              {eligible(a.userId).map((u) => <option key={u.id} value={u.id}>{u.name}</option>)}
                            </select>
                          </td>
                          <td className="td text-center"><input type="checkbox" className="h-4 w-4 accent-[var(--accent)]" checked={a.required} onChange={(e) => upd(i, { required: e.target.checked })} /></td>
                          <td className="td"><div className="flex justify-end gap-1">
                            <button className="btn-ghost btn-sm" disabled={i === 0} onClick={() => move(i, -1)} aria-label="Move up"><ArrowUp size={14} /></button>
                            <button className="btn-ghost btn-sm" disabled={i === form.approvers.length - 1} onClick={() => move(i, 1)} aria-label="Move down"><ArrowDown size={14} /></button>
                            <button className="btn-ghost btn-sm !text-red" onClick={() => setForm({ ...form, approvers: form.approvers.filter((_, j) => j !== i) })} aria-label="Remove"><Trash2 size={14} /></button>
                          </div></td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
              <Hint>Required: if a required approver rejects, the expense is auto-rejected, and every required approver must approve in any combination of scenarios.</Hint>
            </div>

            <div>
              <label className="flex cursor-pointer items-center gap-3 font-semibold">
                <input type="checkbox" className="h-4 w-4 accent-[var(--accent)]" checked={form.sequential} onChange={(e) => setForm({ ...form, sequential: e.target.checked })} />
                Approvers sequence
              </label>
              <Hint>Ticked: the order above matters — the request goes to approver 1 first, and only after they approve/reject does it move to approver 2, and so on. Not ticked: all approvers are asked at the same time.</Hint>
            </div>

            <div>
              <Field label="Minimum approval percentage">
                <div className="flex items-center gap-2"><input type="number" min="0" max="100" className="input !w-28" value={form.minApprovalPercentage} onChange={(e) => setForm({ ...form, minApprovalPercentage: e.target.value })} placeholder="100" /><span className="font-semibold text-muted">%</span></div>
              </Field>
              <Hint>The percentage of approvers (including the manager, if they are an approver) that must approve for the request to be approved. Leave blank for 100% (everyone). It is rejected as soon as the percentage can no longer be reached.</Hint>
            </div>

            <div className="flex flex-wrap justify-between gap-3 border-t border-border pt-5">
              {hasRule ? <button className="btn-ghost !text-red" onClick={remove}><Trash2 size={16} />Remove rule</button> : <span />}
              <button className="btn-primary" disabled={busy || form.approvers.some((a) => !a.userId)} onClick={save}>{busy ? 'Saving…' : 'Save rule'}</button>
            </div>
          </div>
        )}
      </div>
    </>
  );
}
