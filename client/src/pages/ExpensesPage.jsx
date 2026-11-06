import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ArrowRight, Download, Plus, Receipt, ScanLine, Search, Upload } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import api, { errMsg } from '../services/api';
import { Empty, PageHeader, Spinner, StatusBadge } from '../components/ui';
import { fmtDate, money, today } from '../lib/format';
import { scanReceipt } from '../lib/ocr';

function Pipeline({ s }) {
  const steps = [
    { label: 'To submit', value: s.toSubmit, sub: `${s.draftCount} draft`, tone: 'text-muted' },
    { label: 'Waiting approval', value: s.waitingApproval, sub: `${s.waitingCount} in review`, tone: 'text-amber' },
    { label: 'Approved', value: s.approved, sub: `${s.approvedCount} approved`, tone: 'text-green' },
  ];
  return (
    <div className="card lift mb-6 grid items-center gap-2 p-5 sm:grid-cols-[1fr_auto_1fr_auto_1fr]">
      {steps.flatMap((x, i) => [
        <div key={x.label} className="px-2">
          <p className={`text-2xl font-bold tabular-nums tracking-tight ${x.tone}`}>{money(x.value, s.baseCurrency)}</p>
          <p className="text-sm font-medium">{x.label}</p>
          <p className="text-xs text-muted">{x.sub}</p>
        </div>,
        i < 2 && <ArrowRight key={`a${i}`} className="mx-auto hidden text-muted sm:block" size={20} />,
      ])}
    </div>
  );
}

export default function ExpensesPage() {
  const { user } = useAuth();
  const toast = useToast();
  const navigate = useNavigate();
  const fileRef = useRef();
  const [scope, setScope] = useState('mine');
  const [status, setStatus] = useState('');
  const [q, setQ] = useState('');
  const [rows, setRows] = useState(null);
  const [summary, setSummary] = useState(null);
  const [scan, setScan] = useState(null); // {progress}
  const all = scope === 'all';

  const load = useCallback(() => {
    const params = { all, status: status || undefined, q: q || undefined };
    Promise.all([api.get('/expenses', { params }), api.get('/expenses/summary', { params: { all } })])
      .then(([e, s]) => { setRows(e.data); setSummary(s.data); })
      .catch((e) => toast.error(errMsg(e)));
  }, [all, status, q, toast]);

  useEffect(() => { const t = setTimeout(load, q ? 250 : 0); return () => clearTimeout(t); }, [load, q]);

  const upload = async (file) => {
    if (!file) return;
    setScan({ progress: 0 });
    try {
      let parsed = {};
      if (file.type.startsWith('image/')) {
        try { parsed = await scanReceipt(file, (p) => setScan({ progress: p })); } catch { toast.error('OCR could not read the receipt — fill the details manually.'); }
      }
      const { data } = await api.post('/expenses', {
        description: parsed.vendor || file.name.replace(/\.[^.]+$/, '') || 'Receipt',
        category: 'Miscellaneous',
        expenseDate: parsed.date || today(),
        amount: parsed.amount || 1,
        currency: parsed.currency || user.company.currency,
      });
      const fd = new FormData();
      fd.append('file', file);
      await api.post(`/expenses/${data.id}/receipt`, fd);
      toast.success(parsed.amount ? 'Receipt scanned — please review the details.' : 'Receipt attached — please enter the details.');
      navigate(`/expenses/${data.id}`);
    } catch (e) { toast.error(errMsg(e)); }
    setScan(null);
    fileRef.current.value = '';
  };

  const exportCsv = async () => {
    const r = await api.get('/expenses/export', { params: { all }, responseType: 'blob' });
    const a = document.createElement('a');
    a.href = URL.createObjectURL(r.data);
    a.download = 'expenses.csv';
    a.click();
    URL.revokeObjectURL(a.href);
  };

  return (
    <>
      <PageHeader title="Expenses" subtitle="Create, submit and track your reimbursement requests">
        <button className="btn-secondary" onClick={exportCsv}><Download size={16} />Export</button>
        <input ref={fileRef} type="file" accept="image/*,application/pdf" hidden onChange={(e) => upload(e.target.files[0])} />
        <button className="btn-secondary" onClick={() => fileRef.current.click()}><Upload size={16} />Upload receipt</button>
        <Link to="/expenses/new" className="btn-primary"><Plus size={16} />New</Link>
      </PageHeader>

      {scan && (
        <div className="card mb-6 flex items-center gap-4 border-accent/40 bg-accent-soft p-4">
          <ScanLine className="text-accent" />
          <div className="flex-1">
            <p className="font-semibold">Reading your receipt…</p>
            <div className="mt-2 h-1.5 overflow-hidden rounded-full bg-surface"><div className="h-full bg-accent transition-all" style={{ width: `${scan.progress}%` }} /></div>
          </div>
        </div>
      )}

      {summary && <Pipeline s={summary} />}

      <div className="card overflow-hidden">
        <div className="flex flex-wrap items-center gap-3 border-b border-border p-4">
          {user.role === 'ADMIN' && (
            <div className="flex rounded-xl bg-surface2 p-1 text-sm font-medium">
              {[['mine', 'My expenses'], ['all', 'Whole company']].map(([k, l]) => (
                <button key={k} onClick={() => setScope(k)} className={`rounded-lg px-3 py-1.5 transition ${scope === k ? 'bg-surface text-text shadow' : 'text-muted'}`}>{l}</button>
              ))}
            </div>
          )}
          <div className="relative min-w-48 flex-1">
            <Search size={16} className="absolute left-3 top-1/2 -translate-y-1/2 text-muted" />
            <input className="input !pl-9" placeholder="Search description, category, person…" value={q} onChange={(e) => setQ(e.target.value)} />
          </div>
          <select className="input !w-auto" value={status} onChange={(e) => setStatus(e.target.value)}>
            <option value="">All statuses</option>
            <option value="DRAFT">Draft</option>
            <option value="WAITING_APPROVAL">Waiting approval</option>
            <option value="APPROVED">Approved</option>
            <option value="REJECTED">Rejected</option>
          </select>
        </div>

        {!rows ? <Spinner /> : rows.length === 0 ? (
          <Empty icon={Receipt} title="No expenses found" hint="Create a new expense, or upload a receipt and let OCR fill it in.">
            <Link to="/expenses/new" className="btn-primary mt-3"><Plus size={16} />New expense</Link>
          </Empty>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-[760px]">
              <thead className="border-b border-border bg-surface2/50">
                <tr><th className="th">Employee</th><th className="th">Description</th><th className="th">Date</th><th className="th">Category</th><th className="th">Paid by</th><th className="th">Remarks</th><th className="th text-right">Amount</th><th className="th">Status</th></tr>
              </thead>
              <tbody>
                {rows.map((e) => (
                  <tr key={e.id} className="cursor-pointer border-b border-border last:border-0 hover:bg-surface2" onClick={() => navigate(`/expenses/${e.id}`)}>
                    <td className="td">{e.ownerName}</td>
                    <td className="td font-medium">{e.description}</td>
                    <td className="td text-muted">{fmtDate(e.expenseDate)}</td>
                    <td className="td text-muted">{e.category}</td>
                    <td className="td text-muted">{e.paidBy}</td>
                    <td className="td max-w-40 truncate text-muted">{e.remarks || '—'}</td>
                    <td className="td text-right font-semibold">{money(e.amount, e.currency)}{e.currency !== e.baseCurrency && <span className="block text-xs font-normal text-muted">≈ {money(e.amountInBase, e.baseCurrency)}</span>}</td>
                    <td className="td"><StatusBadge status={e.status} /></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </>
  );
}
