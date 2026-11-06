import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, BadgeCheck, Clock, FileEdit, Inbox, Receipt, XCircle } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import api from '../services/api';
import { Empty, PageHeader, Spinner, StatusBadge } from '../components/ui';
import { fmtDate, money } from '../lib/format';

function Kpi({ icon: Icon, label, value, sub, tone, className = '' }) {
  const tones = { gray: 'text-muted', amber: 'text-amber', green: 'text-green', red: 'text-red' };
  return (
    <div className={`card lift group flex flex-col justify-between overflow-hidden p-5 ${className}`}>
      <div className="flex items-center justify-between">
        <p className="text-xs font-medium text-muted">{label}</p>
        <Icon size={18} className={`${tones[tone]} transition `} />
      </div>
      <div>
        <p className={`mt-4 text-2xl font-bold tabular-nums tracking-tight ${tones[tone]}`}>{value}</p>
        <p className="mt-1 text-xs text-muted">{sub}</p>
      </div>
    </div>
  );
}

const PALETTE = ['#6366f1', '#0ea5e9', '#10b981', '#f59e0b', '#ef4444', '#8b5cf6', '#ec4899', '#14b8a6'];

function Bars({ data, currency }) {
  const max = Math.max(...data.map((d) => Number(d.value)), 1);
  return (
    <div className="flex h-44 items-end gap-3">
      {data.map((d, i) => (
        <div key={d.label} className="group flex h-full flex-1 flex-col items-center gap-2">
          <div className="relative flex w-full flex-1 items-end">
            <div className="bar-grow w-full rounded-t-lg bg-accent/80 transition group-hover:bg-accent" style={{ animationDelay: `${i * 80}ms`, height: `${Math.max((Number(d.value) / max) * 100, d.value > 0 ? 4 : 1)}%` }} title={money(d.value, currency)} />
          </div>
          <span className="text-xs text-muted">{d.label}</span>
        </div>
      ))}
    </div>
  );
}

function Breakdown({ data, currency }) {
  const total = data.reduce((s, d) => s + Number(d.value), 0) || 1;
  return (
    <div className="space-y-3">
      {data.slice(0, 6).map((d, i) => (
        <div key={d.label}>
          <div className="mb-1 flex justify-between text-sm"><span className="font-medium">{d.label}</span><span className="text-muted">{money(d.value, currency)}</span></div>
          <div className="h-2 overflow-hidden rounded-full bg-surface2"><div className="h-full rounded-full transition-all duration-1000" style={{ width: `${(Number(d.value) / total) * 100}%`, background: PALETTE[i % PALETTE.length],  }} /></div>
        </div>
      ))}
    </div>
  );
}

export default function DashboardPage() {
  const { user } = useAuth();
  const [d, setD] = useState(null);
  useEffect(() => { api.get('/dashboard').then((r) => setD(r.data)); }, []);
  if (!d) return <Spinner />;
  const c = d.summary.baseCurrency;
  const company = d.scope === 'COMPANY';

  const total = Number(d.summary.toSubmit) + Number(d.summary.waitingApproval) + Number(d.summary.approved);
  return (
    <>
      <PageHeader title={`Hello, ${user.name.split(' ')[0]}`} subtitle={company ? 'Company-wide expense overview' : 'Your expense overview'}>
        <Link to="/expenses/new" className="btn-primary">New expense <ArrowRight size={16} /></Link>
      </PageHeader>

      <div className="stagger grid auto-rows-[minmax(130px,auto)] grid-cols-2 gap-4 lg:grid-cols-12">
        <div className="card lift relative col-span-2 row-span-2 flex flex-col justify-between overflow-hidden p-6 lg:col-span-6">
          <div className="absolute -right-16 -top-16 h-56 w-56 rounded-full bg-accent/15 blur-3xl" style={{ animation: 'floaty 8s ease-in-out infinite' }} />
          <div className="absolute -bottom-20 left-10 h-56 w-56 rounded-full bg-violet-500/10 blur-3xl" style={{ animation: 'floaty 10s ease-in-out infinite' }} />
          <p className="relative text-xs font-medium text-muted">Total tracked</p>
          <div className="relative">
            <p className="text-4xl tabular-nums font-bold tracking-tight sm:text-5xl">{money(total, c)}</p>
            <p className="mt-2 text-sm text-muted">{d.summary.draftCount + d.summary.waitingCount + d.summary.approvedCount} active · {d.summary.rejectedCount} rejected</p>
          </div>
          {d.pendingApprovals > 0 ? (
            <Link to="/approvals" className="relative flex items-center justify-between rounded-xl border border-amber/40 bg-amber-soft px-4 py-3 text-sm font-medium text-amber transition hover:brightness-110">
              <span className="flex items-center gap-2"><Inbox size={16} />{d.pendingApprovals} request{d.pendingApprovals > 1 ? 's' : ''} awaiting your approval</span><ArrowRight size={16} />
            </Link>
          ) : <p className="relative text-sm text-green">✓ Nothing awaiting your approval</p>}
        </div>

        <Kpi className="lg:col-span-3" icon={FileEdit} tone="gray" label="To submit" value={money(d.summary.toSubmit, c)} sub={`${d.summary.draftCount} draft${d.summary.draftCount === 1 ? '' : 's'}`} />
        <Kpi className="lg:col-span-3" icon={Clock} tone="amber" label="Waiting approval" value={money(d.summary.waitingApproval, c)} sub={`${d.summary.waitingCount} in review`} />
        <Kpi className="lg:col-span-3" icon={BadgeCheck} tone="green" label="Approved" value={money(d.summary.approved, c)} sub={`${d.summary.approvedCount} approved`} />
        <Kpi className="lg:col-span-3" icon={XCircle} tone="red" label="Rejected" value={money(d.summary.rejected, c)} sub={`${d.summary.rejectedCount} rejected`} />
        <div className="card col-span-2 p-5 lg:col-span-7 lg:row-span-2">
          <h3 className="mb-4 text-xs font-medium text-muted">Spend, last 6 months <span className="font-normal">({c})</span></h3>
          <Bars data={d.monthly} currency={c} />
        </div>

        <div className="card col-span-2 p-5 lg:col-span-5 lg:row-span-2">
          <h3 className="mb-4 text-xs font-medium text-muted">By category</h3>
          {d.byCategory.length ? <Breakdown data={d.byCategory} currency={c} /> : <p className="py-10 text-center text-sm text-muted">Nothing submitted yet.</p>}
        </div>

        <div className="card col-span-2 overflow-hidden lg:col-span-12">
          <div className="flex items-center justify-between border-b border-border px-6 py-4">
            <h3 className="text-xs font-medium text-muted">Recent expenses</h3>
            <Link to="/expenses" className="text-sm font-semibold text-accent hover:underline">View all →</Link>
          </div>
          {d.recent.length === 0 ? <Empty icon={Receipt} title="No expenses yet" hint="Create your first expense or upload a receipt." /> : (
            <div className="overflow-x-auto"><table className="w-full">
              <tbody>
                {d.recent.map((e) => (
                  <tr key={e.id} className="border-b border-border last:border-0">
                    <td className="td"><Link to={`/expenses/${e.id}`} className="font-medium hover:text-accent">{e.description}</Link>{company && <p className="text-xs text-muted">{e.ownerName}</p>}</td>
                    <td className="td hidden text-muted sm:table-cell">{e.category}</td>
                    <td className="td hidden text-sm text-muted md:table-cell">{fmtDate(e.expenseDate)}</td>
                    <td className="td font-semibold tabular-nums">{money(e.amount, e.currency)}</td>
                    <td className="td"><StatusBadge status={e.status} /></td>
                  </tr>
                ))}
              </tbody>
            </table></div>
          )}
        </div>
      </div>
    </>
  );
}
