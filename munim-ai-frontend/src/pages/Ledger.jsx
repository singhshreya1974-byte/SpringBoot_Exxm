import { useCallback, useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { api } from '../services/api';
import { formatDate, formatMoney, labelOf } from '../services/format';

export default function Ledger() {
  const { contactId } = useParams();
  const navigate = useNavigate();

  const [contacts, setContacts] = useState([]);
  const [ledger, setLedger] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const [reversingId, setReversingId] = useState(null);
  const [reason, setReason] = useState('');
  const [reverseError, setReverseError] = useState('');

  useEffect(() => {
    api.getContacts().then((data) => setContacts(data ?? [])).catch((e) => setError(e.message));
  }, []);

  const loadLedger = useCallback(async () => {
    if (!contactId) return;
    setLoading(true);
    try {
      const data = await api.getContactLedger(contactId);
      setLedger(data);
      setError('');
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }, [contactId]);

  useEffect(() => {
    loadLedger();
  }, [loadLedger]);

  async function confirmReverse(entryId) {
    if (!reason.trim()) {
      setReverseError('Reason is required for the audit trail');
      return;
    }
    try {
      await api.reverseEntry(entryId, reason.trim());
      setReversingId(null);
      setReason('');
      setReverseError('');
      setNotice(`Entry #${entryId} reversed. A compensating entry was added. Nothing was deleted.`);
      await loadLedger();
    } catch (e) {
      setReverseError(e.message);
    }
  }

  const entries = contactId && ledger ? ledger.entries ?? [] : [];
  const rows = entries.reduce((acc, entry) => {
    const previous = acc.length ? acc[acc.length - 1].running : 0;
    acc.push({ ...entry, running: previous + entry.amountPaise });
    return acc;
  }, []);
  const balance = ledger?.balancePaise ?? ledger?.contact?.balancePaise ?? 0;

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <h1>Ledger</h1>
          <p className="muted">Entries are never edited or deleted. Undo adds a reversal entry.</p>
        </div>
        <select
          className="select"
          value={contactId ?? ''}
          onChange={(e) => {
            setNotice('');
            navigate(e.target.value ? `/ledger/${e.target.value}` : '/ledger');
          }}
        >
          <option value="">Select a contact…</option>
          {contacts.map((c) => (
            <option key={c.id} value={c.id}>{c.name}</option>
          ))}
        </select>
      </div>

      {error && <div className="alert alert-danger">{error}</div>}
      {notice && <div className="alert alert-success">{notice}</div>}

      {!contactId && <div className="card muted">Pick a contact to see their khata.</div>}

      {contactId && loading && !ledger && <p className="muted">Loading ledger…</p>}

      {contactId && ledger && (
        <>
          <div className="stats-grid">
            <div className="stat-card">
              <span className="stat-label">Contact</span>
              <span className="stat-value small-value">{ledger.contact?.name}</span>
              <span className="stat-hint">{ledger.contact?.phone || 'No phone'}</span>
            </div>
            <div className="stat-card">
              <span className="stat-label">Current balance</span>
              <span className={`stat-value ${balance > 0 ? 'text-danger' : balance < 0 ? 'text-success' : ''}`}>
                {formatMoney(Math.abs(balance))}
              </span>
              <span className="stat-hint">
                {balance > 0 ? 'Customer owes you' : balance < 0 ? 'You owe customer' : 'All settled'}
              </span>
            </div>
            <div className="stat-card">
              <span className="stat-label">Entries</span>
              <span className="stat-value">{rows.length}</span>
              <span className="stat-hint">
                {rows.filter((r) => r.type === 'REVERSAL').length} reversals
              </span>
            </div>
          </div>

          <section className="card">
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>#</th>
                    <th>Date</th>
                    <th>Type</th>
                    <th>Description</th>
                    <th className="num">Amount</th>
                    <th className="num">Running balance</th>
                    <th>Status</th>
                    <th></th>
                  </tr>
                </thead>
                <tbody>
                  {rows.map((e) => {
                    const isReversed = Boolean(e.reversedByEntryId);
                    const canReverse = e.type !== 'REVERSAL' && !isReversed;
                    return (
                      <tr key={e.id} className={isReversed ? 'row-struck' : e.type === 'REVERSAL' ? 'row-reversal' : ''}>
                        <td className="muted">{e.id}</td>
                        <td className="muted nowrap">{formatDate(e.createdAt)}</td>
                        <td>{labelOf(e.type)}</td>
                        <td>
                          {e.description}
                          {reversingId === e.id && (
                            <div className="reverse-box">
                              <input
                                autoFocus
                                placeholder="Reason (e.g. wrong customer)"
                                value={reason}
                                onChange={(ev) => {
                                  setReason(ev.target.value);
                                  setReverseError('');
                                }}
                              />
                              <button className="btn btn-danger btn-sm" onClick={() => confirmReverse(e.id)}>
                                Confirm reverse
                              </button>
                              <button
                                className="btn btn-ghost btn-sm"
                                onClick={() => {
                                  setReversingId(null);
                                  setReason('');
                                  setReverseError('');
                                }}
                              >
                                Cancel
                              </button>
                              {reverseError && <p className="error-text">{reverseError}</p>}
                            </div>
                          )}
                        </td>
                        <td className={`num ${e.amountPaise > 0 ? 'text-danger' : 'text-success'}`}>
                          {e.amountPaise > 0 ? '+' : '−'}
                          {formatMoney(Math.abs(e.amountPaise))}
                        </td>
                        <td className="num">{formatMoney(e.running)}</td>
                        <td className="small">
                          {isReversed && <span className="badge badge-muted">reversed by #{e.reversedByEntryId}</span>}
                          {e.reversesEntryId && <span className="badge badge-info">reverses #{e.reversesEntryId}</span>}
                          {!isReversed && !e.reversesEntryId && <span className="badge badge-success">active</span>}
                        </td>
                        <td className="right">
                          {canReverse && reversingId !== e.id && (
                            <button
                              className="btn btn-ghost btn-sm"
                              onClick={() => {
                                setReversingId(e.id);
                                setReason('');
                                setReverseError('');
                                setNotice('');
                              }}
                            >
                              Reverse
                            </button>
                          )}
                        </td>
                      </tr>
                    );
                  })}
                  {rows.length === 0 && (
                    <tr>
                      <td colSpan={8} className="muted center">No entries yet.</td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>
          </section>
        </>
      )}
    </div>
  );
}