import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Check, Inbox, X } from 'lucide-react';
import { useToast } from '../context/ToastContext';
import api, { errMsg } from '../services/api';
import { Empty, Field, Modal, PageHeader, Spinner, StatusBadge } from '../components/ui';
import { fmtDate, fmtDateTime, money } from '../lib/format';

export default function ApprovalsPage() {
  const toast = useToast();
  const [view, setView] = useState('pending');
  const [rows, setRows] = useState(null);
  const [dlg, setDlg] = useState(null);
  const [comment, setComment] = useState('');
  const [busy, setBusy] = useState(false);

  const load = useCallback(() => { setRows(null); api.get('/approvals', { params: { view } }).then((r) => setRows(r.data)); }, [view]);
  useEffect(() => { load(); }, [load]);

  const act = async () => {
    setBusy(true);
    try {
      await api.post(`/expenses/${dlg.row.expenseId}/decision`, { action: dlg.action, comment });
      toast.success(dlg.action === 'APPROVE' ? 'Expense approved' : 'Expense rejected');
      setDlg(null);
      setComment('');
      load();
    } catch (e) { toast.error(errMsg(e)); }
    setBusy(false);
  };

  return (
    <>
      <PageHeader title="Approvals to review" subtitle="Amounts are converted to your company currency at today's live rate">
        <div className="flex rounded-xl bg-surface2 p-1 text-sm font-medium">
          {[['pending', 'To review'], ['history', 'History']].map(([k, l]) => (
            <button key={k} onClick={() => setView(k)} className={`rounded-lg px-4 py-1.5 transition ${view === k ? 'bg-surface text-text shadow' : 'text-muted'}`}>{l}</button>
          ))}
        </div>
      </PageHeader>

      <div className="card overflow-hidden">
        {!rows ? <Spinner /> : rows.length === 0 ? (
          <Empty icon={Inbox} title={view === 'pending' ? 'Nothing to review' : 'No history yet'} hint={view === 'pending' ? "You're all caught up — new requests will show up here." : 'Requests you approve or reject will be listed here.'} />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-[820px]">
              <thead className="border-b border-border bg-surface2/50">
                <tr><th className="th">Approval subject</th><th className="th">Request owner</th><th className="th">Category</th><th className="th">Request status</th><th className="th text-right">Total amount ({rows[0].baseCurrency})</th><th className="th text-right">{view === 'pending' ? 'Decision' : 'My decision'}</th></tr>
              </thead>
              <tbody>
                {rows.map((r) => (
                  <tr key={r.approvalId} className="border-b border-border last:border-0 hover:bg-surface2">
                    <td className="td"><Link to={`/expenses/${r.expenseId}`} className="font-medium hover:text-accent">{r.subject}</Link><span className="block text-xs text-muted">{fmtDate(r.expenseDate)}{r.required && ' · you are a required approver'}</span></td>
                    <td className="td">{r.ownerName}</td>
                    <td className="td text-muted">{r.category}</td>
                    <td className="td"><StatusBadge status={r.requestStatus} /></td>
                    <td className="td text-right">
                      <span className="font-semibold">{money(r.amountInBase, r.baseCurrency)}</span>
                      {r.currency !== r.baseCurrency && <span className="block text-xs text-muted">{money(r.amount, r.currency)} → {r.baseCurrency}</span>}
                    </td>
                    <td className="td text-right">
                      {r.canAct ? (
                        <div className="flex justify-end gap-2">
                          <button className="btn-green btn-sm" onClick={() => setDlg({ row: r, action: 'APPROVE' })}><Check size={14} />Approve</button>
                          <button className="btn-red btn-sm" onClick={() => setDlg({ row: r, action: 'REJECT' })}><X size={14} />Reject</button>
                        </div>
                      ) : (
                        <div><StatusBadge status={r.myStatus} />{r.actedAt && <span className="mt-1 block text-xs text-muted">{fmtDateTime(r.actedAt)}</span>}</div>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {dlg && (
        <Modal title={`${dlg.action === 'APPROVE' ? 'Approve' : 'Reject'} "${dlg.row.subject}"?`} onClose={() => setDlg(null)}>
          <p className="mb-4 text-sm text-muted">{dlg.row.ownerName} · {money(dlg.row.amountInBase, dlg.row.baseCurrency)}</p>
          <Field label="Comment (optional)"><textarea rows={3} className="input" value={comment} onChange={(e) => setComment(e.target.value)} placeholder="Visible to the employee" /></Field>
          <div className="mt-5 flex justify-end gap-2">
            <button className="btn-ghost" onClick={() => setDlg(null)}>Cancel</button>
            <button className={dlg.action === 'APPROVE' ? 'btn-green' : 'btn-red'} disabled={busy} onClick={act}>Confirm</button>
          </div>
        </Modal>
      )}
    </>
  );
}
