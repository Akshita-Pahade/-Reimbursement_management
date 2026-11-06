import { useEffect, useRef, useState } from 'react';
import { useNavigate, useParams, Link } from 'react-router-dom';
import { ArrowLeft, Check, FileText, Lock, Paperclip, Send, Shield, Trash2, X } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import api, { errMsg } from '../services/api';
import { Field, Modal, Spinner, StatusBadge } from '../components/ui';
import { fmtDateTime, money, today } from '../lib/format';

const STAGES = [['DRAFT', 'Draft'], ['WAITING_APPROVAL', 'Waiting approval'], ['APPROVED', 'Approved']];

function Stepper({ status }) {
  const rejected = status === 'REJECTED';
  const idx = rejected ? 2 : STAGES.findIndex(([k]) => k === status);
  return (
    <div className="flex items-center gap-2 overflow-x-auto text-sm font-semibold">
      {STAGES.map(([k, label], i) => {
        const last = i === 2;
        const done = i < idx || (i === idx && (status === 'APPROVED' || rejected));
        const cur = i === idx && !done;
        const text = last && rejected ? 'Rejected' : label;
        const cls = last && rejected ? 'border-red/40 bg-red-soft text-red' : done ? 'border-green/40 bg-green-soft text-green' : cur ? 'border-accent/40 bg-accent-soft text-accent' : 'border-border text-muted';
        return (
          <div key={k} className="flex items-center gap-2">
            <span className={`whitespace-nowrap rounded-full border px-3.5 py-1.5 ${cls}`}>{text}</span>
            {i < 2 && <span className="text-muted">›</span>}
          </div>
        );
      })}
    </div>
  );
}

export default function ExpenseDetailPage() {
  const { id } = useParams();
  const isNew = id === 'new';
  const { user } = useAuth();
  const toast = useToast();
  const navigate = useNavigate();
  const fileRef = useRef();
  const [e, setE] = useState(null);
  const [categories, setCategories] = useState([]);
  const [currencies, setCurrencies] = useState([]);
  const [form, setForm] = useState({ description: '', category: 'Miscellaneous', expenseDate: today(), paidBy: user.name, remarks: '', amount: '', currency: user.company.currency });
  const [pendingFile, setPendingFile] = useState(null);
  const [receiptUrl, setReceiptUrl] = useState(null);
  const [rate, setRate] = useState(null);
  const [busy, setBusy] = useState(false);
  const [decision, setDecision] = useState(null); // {action, override}
  const [comment, setComment] = useState('');
  const base = user.company.currency;

  useEffect(() => {
    api.get('/meta/categories').then((r) => setCategories(r.data));
    api.get('/meta/currencies').then((r) => setCurrencies(r.data));
  }, []);

  const hydrate = (d) => {
    setE(d);
    setForm({ description: d.description, category: d.category, expenseDate: d.expenseDate, paidBy: d.paidBy || '', remarks: d.remarks || '', amount: d.amount, currency: d.currency });
  };

  const load = () => api.get(`/expenses/${id}`).then((r) => hydrate(r.data)).catch((err) => { toast.error(errMsg(err)); navigate('/expenses'); });
  useEffect(() => { if (!isNew) load(); }, [id, isNew]); // eslint-disable-line react-hooks/exhaustive-deps

  useEffect(() => {
    if (isNew || !e?.hasReceipt) { setReceiptUrl(null); return; }
    let url;
    api.get(`/expenses/${id}/receipt`, { responseType: 'blob' }).then((r) => { url = URL.createObjectURL(r.data); setReceiptUrl({ url, type: r.data.type }); }).catch(() => {});
    return () => url && URL.revokeObjectURL(url);
  }, [id, isNew, e?.hasReceipt, e?.receiptName]);

  useEffect(() => {
    if (form.currency === base) { setRate(null); return; }
    api.get('/meta/rate', { params: { from: form.currency, to: base } }).then((r) => setRate(r.data.rate)).catch(() => setRate(null));
  }, [form.currency, base]);

  const editable = isNew || e?.editable;
  const set = (k) => (ev) => setForm({ ...form, [k]: ev.target.value });
  const payload = () => ({ ...form, amount: Number(form.amount) });

  const save = async (andSubmit = false) => {
    if (!form.description.trim()) return toast.error('Add a description');
    if (!(Number(form.amount) > 0)) return toast.error('Enter a valid amount');
    setBusy(true);
    try {
      let exp;
      if (isNew) exp = (await api.post('/expenses', payload())).data;
      else exp = (await api.put(`/expenses/${id}`, payload())).data;
      if (pendingFile) {
        const fd = new FormData();
        fd.append('file', pendingFile);
        exp = (await api.post(`/expenses/${exp.id}/receipt`, fd)).data;
        setPendingFile(null);
      }
      if (andSubmit) {
        exp = (await api.post(`/expenses/${exp.id}/submit`)).data;
        toast.success('Submitted for approval');
      } else toast.success('Draft saved');
      if (isNew) navigate(`/expenses/${exp.id}`, { replace: true }); else hydrate(exp);
    } catch (err) { toast.error(errMsg(err)); }
    setBusy(false);
  };

  const remove = async () => {
    if (!confirm('Delete this draft?')) return;
    try { await api.delete(`/expenses/${id}`); toast.success('Draft deleted'); navigate('/expenses'); } catch (err) { toast.error(errMsg(err)); }
  };

  const decide = async () => {
    setBusy(true);
    try {
      await api.post(`/expenses/${id}/${decision.override ? 'override' : 'decision'}`, { action: decision.action, comment });
      toast.success(decision.action === 'APPROVE' ? 'Approved' : 'Rejected');
      setDecision(null);
      setComment('');
      load();
    } catch (err) { toast.error(errMsg(err)); }
    setBusy(false);
  };

  if (!isNew && !e) return <Spinner />;
  const myPending = e?.approvals?.some((a) => a.approverId === user.id && a.status === 'PENDING') && e.status === 'WAITING_APPROVAL';
  const canOverride = user.role === 'ADMIN' && e?.status === 'WAITING_APPROVAL';
  const converted = rate && Number(form.amount) > 0 ? Number(form.amount) * rate : null;

  return (
    <>
      <Link to="/expenses" className="mb-4 inline-flex items-center gap-1.5 text-sm font-medium text-muted hover:text-text"><ArrowLeft size={16} />Back to expenses</Link>
      <div className="mb-6 flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight">{isNew ? 'New expense' : e.description}</h1>
          {!isNew && <p className="mt-1 text-sm text-muted">Submitted by {e.ownerName}{e.submittedAt && ` · ${fmtDateTime(e.submittedAt)}`}</p>}
        </div>
        <Stepper status={isNew ? 'DRAFT' : e.status} />
      </div>

      {!editable && !isNew && (
        <div className="mb-5 flex items-center gap-2 rounded-xl border border-border bg-surface2 px-4 py-3 text-sm text-muted"><Lock size={16} />{e.status === 'DRAFT' ? `This is ${e.ownerName}'s draft — view only.` : 'This expense has been submitted and is read-only.'}</div>
      )}

      <div className="grid gap-6 lg:grid-cols-3">
        <div className="space-y-6 lg:col-span-2">
          <div className="card p-6">
            <div className="grid gap-5 sm:grid-cols-2">
              <div className="sm:col-span-2"><Field label="Description"><input className="input" disabled={!editable} value={form.description} onChange={set('description')} placeholder="e.g. Client lunch at Taj" /></Field></div>
              <Field label="Category">
                <select className="input" disabled={!editable} value={form.category} onChange={set('category')}>
                  {[...new Set([...categories, form.category])].map((c) => <option key={c}>{c}</option>)}
                </select>
              </Field>
              <Field label="Expense date"><input type="date" max={today()} className="input" disabled={!editable} value={form.expenseDate} onChange={set('expenseDate')} /></Field>
              <Field label="Total amount" hint={converted ? `≈ ${money(converted, base)} at today's rate (1 ${form.currency} = ${rate} ${base})` : `Amounts are shown to approvers in ${base}`}>
                <div className="flex gap-2">
                  <input type="number" step="0.01" min="0" className="input" disabled={!editable} value={form.amount} onChange={set('amount')} placeholder="0.00" />
                  <select className="input !w-28" disabled={!editable} value={form.currency} onChange={set('currency')}>
                    {[...new Set([...currencies, form.currency])].map((c) => <option key={c}>{c}</option>)}
                  </select>
                </div>
              </Field>
              <Field label="Paid by"><input className="input" disabled={!editable} value={form.paidBy} onChange={set('paidBy')} /></Field>
              <div className="sm:col-span-2"><Field label="Remarks"><textarea rows={3} className="input" disabled={!editable} value={form.remarks} onChange={set('remarks')} placeholder="Anything the approver should know" /></Field></div>
            </div>
          </div>

          <div className="card overflow-hidden">
            <div className="border-b border-border px-6 py-4"><h3 className="font-semibold">Approval history</h3></div>
            {!e?.approvals?.length ? <p className="px-6 py-8 text-center text-sm text-muted">{isNew || e?.status === 'DRAFT' ? 'Approvers will be listed here once you submit.' : 'No approvers were required.'}</p> : (
              <div className="overflow-x-auto"><table className="w-full">
                <thead className="bg-surface2/50"><tr><th className="th">Approver</th><th className="th">Status</th><th className="th">Time</th><th className="th">Comment</th></tr></thead>
                <tbody>
                  {e.approvals.map((a) => (
                    <tr key={a.id} className="border-t border-border">
                      <td className="td"><span className="font-medium">{a.approverName}</span><span className="block text-xs text-muted">{a.capacity === 'MANAGER' ? 'Manager' : a.capacity === 'ADMIN' ? 'Admin override' : 'Approver'}{a.required && ' · required'}</span></td>
                      <td className="td"><StatusBadge status={a.status} /></td>
                      <td className="td text-muted">{a.actedAt ? fmtDateTime(a.actedAt) : '—'}</td>
                      <td className="td text-muted">{a.comment || '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table></div>
            )}
            {e?.minApprovalPercentage && <p className="border-t border-border px-6 py-3 text-xs text-muted">Needs at least {e.minApprovalPercentage}% of approvers to approve.</p>}
          </div>
        </div>

        <div className="space-y-6">
          <div className="card p-6">
            <h3 className="mb-4 font-semibold">Receipt</h3>
            {receiptUrl?.type?.startsWith('image/') && <a href={receiptUrl.url} target="_blank" rel="noreferrer"><img src={receiptUrl.url} alt="Receipt" className="mb-4 max-h-72 w-full rounded-xl border border-border object-contain" /></a>}
            {receiptUrl && !receiptUrl.type.startsWith('image/') && <a href={receiptUrl.url} target="_blank" rel="noreferrer" className="btn-secondary mb-4 w-full"><FileText size={16} />Open {e.receiptName}</a>}
            {pendingFile && <p className="mb-3 truncate rounded-lg bg-accent-soft px-3 py-2 text-xs text-accent">Will attach: {pendingFile.name}</p>}
            {!receiptUrl && !pendingFile && !editable && <p className="text-sm text-muted">No receipt attached.</p>}
            {editable && (
              <>
                <input ref={fileRef} type="file" accept="image/*,application/pdf" hidden onChange={(ev) => setPendingFile(ev.target.files[0] || null)} />
                <button className="btn-secondary w-full" onClick={() => fileRef.current.click()}><Paperclip size={16} />{receiptUrl || pendingFile ? 'Replace receipt' : 'Attach receipt'}</button>
              </>
            )}
          </div>

          {editable && (
            <div className="card space-y-3 p-6">
              <button className="btn-primary w-full" disabled={busy} onClick={() => save(true)}><Send size={16} />Submit for approval</button>
              <button className="btn-secondary w-full" disabled={busy} onClick={() => save(false)}>Save draft</button>
              {!isNew && <button className="btn-ghost w-full !text-red" onClick={remove}><Trash2 size={16} />Delete draft</button>}
              <p className="text-xs text-muted">Once submitted, the expense becomes read-only and goes to your approvers.</p>
            </div>
          )}

          {(myPending || canOverride) && (
            <div className="card space-y-3 p-6">
              <h3 className="font-semibold">{myPending ? 'Your decision' : 'Admin override'}</h3>
              {myPending && (
                <div className="grid grid-cols-2 gap-2">
                  <button className="btn-green" onClick={() => setDecision({ action: 'APPROVE' })}><Check size={16} />Approve</button>
                  <button className="btn-red" onClick={() => setDecision({ action: 'REJECT' })}><X size={16} />Reject</button>
                </div>
              )}
              {canOverride && (
                <div className="grid grid-cols-2 gap-2">
                  <button className="btn-secondary" onClick={() => setDecision({ action: 'APPROVE', override: true })}><Shield size={15} />Force approve</button>
                  <button className="btn-secondary" onClick={() => setDecision({ action: 'REJECT', override: true })}><Shield size={15} />Force reject</button>
                </div>
              )}
            </div>
          )}
        </div>
      </div>

      {decision && (
        <Modal title={`${decision.override ? 'Force ' : ''}${decision.action === 'APPROVE' ? 'approve' : 'reject'} this expense?`} onClose={() => setDecision(null)}>
          <Field label="Comment (optional)"><textarea rows={3} className="input" value={comment} onChange={(ev) => setComment(ev.target.value)} placeholder="Add a note for the employee" /></Field>
          <div className="mt-5 flex justify-end gap-2">
            <button className="btn-ghost" onClick={() => setDecision(null)}>Cancel</button>
            <button className={decision.action === 'APPROVE' ? 'btn-green' : 'btn-red'} disabled={busy} onClick={decide}>Confirm {decision.action === 'APPROVE' ? 'approval' : 'rejection'}</button>
          </div>
        </Modal>
      )}
    </>
  );
}
