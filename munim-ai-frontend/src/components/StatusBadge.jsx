const STATUS_CLASS = {
  COMMITTED: 'success',
  CONFIRMED: 'success',
  AWAITING_CONFIRMATION: 'warn',
  OPEN: 'warn',
  DUPLICATE: 'muted',
  EXPIRED: 'muted',
  REJECTED: 'danger',
  FAILED: 'danger',
  RECEIVED: 'info',
  TRANSCRIBED: 'info',
  PARSED: 'info',
  SENT: 'info',
};

export default function StatusBadge({ status }) {
  if (!status) return null;
  return (
    <span className={`badge badge-${STATUS_CLASS[status] ?? 'muted'}`}>
      {status.replaceAll('_', ' ').toLowerCase()}
    </span>
  );
}