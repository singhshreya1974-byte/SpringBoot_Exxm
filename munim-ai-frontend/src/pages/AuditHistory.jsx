import { Fragment, useCallback, useEffect, useState } from 'react';
import { api } from '../services/api';
import { formatDate, formatMoney, labelOf } from '../services/format';
import StatusBadge from '../components/StatusBadge';

const STATUSES = ['ALL', 'COMMITTED', 'AWAITING_CONFIRMATION', 'DUPLICATE', 'REJECTED', 'FAILED'];

export default function AuditHistory() {
  const [messages, setMessages] = useState([]);
  const [confirmations, setConfirmations] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [filter, setFilter] = useState('ALL');
  const [query, setQuery] = useState('');
  const [expandedId, setExpandedId] = useState(null);

  const load = useCallback(async () => {
    try {
      const [m, c] = await Promise.all([api.getMessages(), api.getConfirmations('ALL')]);
      setMessages(m ?? []);
      setConfirmations(c ?? []);
      setError('');
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  const confirmationById = Object.fromEntries(confirmations.map((c) => [c.id, c]));
  const countOf = (status) =>
    status === 'ALL' ? messages.length : messages.filter((m) => m.status === status).length;

  const q = query.trim().toLowerCase();
  const filtered = messages.filter((m) => {
    if (filter !== 'ALL' && m.status !== filter) return false;
    if (!q) return true;
    return [m.waMessageId, m.sender, m.body, m.transcript?.text, m.parsed?.contactName]
      .filter(Boolean)
      .some((v) => String(v).toLowerCase().includes(q));
  });

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <h1>Audit history</h1>
          <p className="muted">Every inbound message, its transcript, what the AI understood, and what happened.</p>
        </div>
        <button className="btn btn-ghost" onClick={load}>Refresh</button>
      </div>

      {error && <div className="alert alert-danger">{error}</div>}

      <div className="chips">
        {STATUSES.map((s) => (
          <button
            key={s}
            className={`chip ${filter === s ? 'chip-active' : ''}`}
            onClick={() => setFilter(s)}
          >
            {s === 'ALL' ? 'All' : s.replaceAll('_', ' ').toLowerCase()} ({countOf(s)})
          </button>
        ))}
      </div>

      <section className="card">
        <input
          className="search"
          placeholder="Search transcript, sender, message ID…"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
        />

        {loading ? (
          <p className="muted">Loading audit log…</p>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>#</th>
                  <th>Received</th>
                  <th>Sender</th>
                  <th>Type</th>
                  <th>Transcript</th>
                  <th>Intent</th>
                  <th className="num">Amount</th>
                  <th className="num">Confidence</th>
                  <th>Status</th>
                </tr>
              </thead>
              <tbody>
                {filtered.map((m) => {
                  const open = expandedId === m.id;
                  const conf = m.confirmationId ? confirmationById[m.confirmationId] : null;
                  return (
                    <Fragment key={m.id}>
                      <tr className="clickable" onClick={() => setExpandedId(open ? null : m.id)}>
                        <td className="muted">{open ? '▾' : '▸'} {m.id}</td>
                        <td className="muted nowrap">{formatDate(m.receivedAt)}</td>
                        <td className="mono small">{m.sender}</td>
                        <td>{m.type?.toLowerCase()}</td>
                        <td className="truncate">{m.transcript?.text ?? m.body ?? '—'}</td>
                        <td>{m.parsed ? labelOf(m.parsed.intent) : '—'}</td>
                        <td className="num">{m.parsed ? formatMoney(m.parsed.amountPaise) : '—'}</td>
                        <td className="num">
                          {m.parsed?.confidence != null ? `${Math.round(m.parsed.confidence * 100)}%` : '—'}
                        </td>
                        <td><StatusBadge status={m.status} /></td>
                      </tr>

                      {open && (
                        <tr className="detail-row">
                          <td colSpan={9}>
                            <div className="detail-grid">
                              <div>
                                <h4>Message</h4>
                                <p><span className="muted">WhatsApp ID:</span> <code>{m.waMessageId}</code></p>
                                {m.duplicateOfId && (
                                  <p className="muted">Duplicate of message #{m.duplicateOfId}. Ignored, no entry created.</p>
                                )}
                                {m.error && <p className="error-text">{m.error}</p>}
                                {m.ledgerEntryId && <p>Ledger entry: <strong>#{m.ledgerEntryId}</strong></p>}
                              </div>
                              <div>
                                <h4>Transcript</h4>
                                <p>{m.transcript?.text ?? '—'}</p>
                                {m.transcript?.language && (
                                  <p className="muted small">Language: {m.transcript.language}</p>
                                )}
                              </div>
                              <div>
                                <h4>Parsed intent</h4>
                                {m.parsed ? <pre>{JSON.stringify(m.parsed, null, 2)}</pre> : <p className="muted">—</p>}
                              </div>
                              <div>
                                <h4>Confirmation</h4>
                                {conf ? (
                                  <>
                                    <p>{conf.question}</p>
                                    <p><StatusBadge status={conf.status} /></p>
                                    {conf.resolution && (
                                      <p className="muted small">
                                        Answer: {conf.options?.find((o) => o.value === conf.resolution)?.label ?? conf.resolution}
                                        {' · '}
                                        {formatDate(conf.resolvedAt)}
                                      </p>
                                    )}
                                  </>
                                ) : (
                                  <p className="muted">Not needed</p>
                                )}
                              </div>
                            </div>
                          </td>
                        </tr>
                      )}
                    </Fragment>
                  );
                })}
                {filtered.length === 0 && (
                  <tr>
                    <td colSpan={9} className="muted center">No messages match.</td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </div>
  );
}