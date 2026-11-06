export const money = (amount, currency = 'INR') => {
  try {
    return new Intl.NumberFormat(undefined, { style: 'currency', currency, maximumFractionDigits: 2 }).format(Number(amount || 0));
  } catch {
    return `${currency} ${Number(amount || 0).toFixed(2)}`;
  }
};
export const fmtDate = (d) => (d ? new Date(d).toLocaleDateString(undefined, { day: 'numeric', month: 'short', year: 'numeric' }) : '—');
export const fmtDateTime = (d) =>
  d ? new Date(d).toLocaleString(undefined, { day: 'numeric', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' }) : '—';
export const today = () => new Date().toISOString().slice(0, 10);

export const STATUS = {
  DRAFT: { label: 'Draft', cls: 'bg-surface2 text-muted border-border' },
  WAITING_APPROVAL: { label: 'Waiting approval', cls: 'bg-amber-soft text-amber border-amber/30' },
  APPROVED: { label: 'Approved', cls: 'bg-green-soft text-green border-green/30' },
  REJECTED: { label: 'Rejected', cls: 'bg-red-soft text-red border-red/30' },
  PENDING: { label: 'Pending', cls: 'bg-amber-soft text-amber border-amber/30' },
  WAITING: { label: 'Queued', cls: 'bg-surface2 text-muted border-border' },
  SKIPPED: { label: 'Not needed', cls: 'bg-surface2 text-muted border-border' },
};
