const inr = new Intl.NumberFormat('en-IN', {
  style: 'currency',
  currency: 'INR',
  maximumFractionDigits: 2,
});

// All money is stored in paise (integer). 50000 paise = ₹500.
export const formatMoney = (paise) => inr.format((paise ?? 0) / 100);

export const formatDate = (iso) =>
  iso
    ? new Date(iso).toLocaleString('en-IN', { dateStyle: 'medium', timeStyle: 'short' })
    : '—';

export const INTENT_LABELS = {
  CREDIT_GIVEN: 'Udhaar diya',
  PAYMENT_RECEIVED: 'Payment mila',
  REVERSAL: 'Reversal',
  BALANCE_QUERY: 'Balance query',
  UNDO: 'Undo',
};

export const labelOf = (value) => INTENT_LABELS[value] ?? value ?? '—';