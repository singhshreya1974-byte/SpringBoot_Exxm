import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../services/api';
import { formatDate, formatMoney, labelOf } from '../services/format';
import StatusBadge from '../components/StatusBadge';
import VoiceNoteInput from '../components/VoiceNoteInput';

const OWNER_NUMBER = '919876543210';
const SAMPLES = [
  'Ramesh ko 500 udhaar diya',
  'Sunita se 200 mile',
  'Mohan ko dedh sau diye',
  'Gave Mohan 450',
  'Received 300 from Sunita',
  'रमेश कुमार को 500 रुपये उधार दिए',
  'सुनीता से ५०० मिले',
  'Mohan ko 500 yaani chhe sau diye',
];
const newMessageId = () => `wamid.${Date.now()}`;

export default function Dashboard() {
  const [contacts, setContacts] = useState([]);
  const [confirmations, setConfirmations] = useState([]);
  const [messages, setMessages] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [sender, setSender] = useState(OWNER_NUMBER);
  const [text, setText] = useState('');
  const [lastSent, setLastSent] = useState(null);
  const [simResult, setSimResult] = useState(null);
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    try {
      const [c, conf, m] = await Promise.all([
        api.getContacts(),
        api.getConfirmations('OPEN'),
        api.getMessages(),
      ]);
      setContacts(c ?? []);
      setConfirmations(conf ?? []);
      setMessages(m ?? []);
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

  async function send(messageId, body) {
    if (!body.trim()) {
      setSimResult({ status: 'FAILED', message: 'Type a message first' });
      return;
    }
    setBusy(true);
    try {
      const res = await api.simulateMessage({ from: sender.trim(), text: body.trim(), messageId });
      setLastSent({ id: messageId, text: body.trim() });
      setSimResult(res ?? { status: 'SENT', message: 'Sent to webhook' });
      setText('');
      await load();
    } catch (e) {
      setSimResult({ status: 'FAILED', message: e.message });
    } finally {
      setBusy(false);
    }
  }

  async function resolve(id, choice) {
    try {
      await api.resolveConfirmation(id, choice);
      await load();
    } catch (e) {
      setError(e.message);
    }
  }

  const receivable = contacts.reduce((sum, c) => sum + Math.max(c.balancePaise ?? 0, 0), 0);
  const advance = contacts.reduce((sum, c) => sum + Math.min(c.balancePaise ?? 0, 0), 0);
  const today = new Date().toDateString();
  const todayCount = messages.filter((m) => new Date(m.receivedAt).toDateString() === today).length;

  if (loading) return <p className="muted">Loading dashboard…</p>;

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <h1>Dashboard</h1>
          <p className="muted">Shop ka poora hisaab, ek jagah.</p>
        </div>
        <button className="btn btn-ghost" onClick={load}>Refresh</button>
      </div>

      {error && <div className="alert alert-danger">{error}</div>}

      <div className="stats-grid">
        <div className="stat-card">
          <span className="stat-label">Total receivable</span>
          <span className="stat-value text-danger">{formatMoney(receivable)}</span>
          <span className="stat-hint">Customers owe the shop</span>
        </div>
        <div className="stat-card">
          <span className="stat-label">Advance held</span>
          <span className="stat-value text-success">{formatMoney(Math.abs(advance))}</span>
          <span className="stat-hint">Shop owes customers</span>
        </div>
        <div className="stat-card">
          <span className="stat-label">Contacts</span>
          <span className="stat-value">{contacts.length}</span>
          <span className="stat-hint">
            <Link to="/contacts">View all</Link>
          </span>
        </div>
        <div className="stat-card">
          <span className="stat-label">Pending confirmations</span>
          <span className="stat-value text-warn">{confirmations.length}</span>
          <span className="stat-hint">{todayCount} messages today</span>
        </div>
      </div>

      <div className="two-col">
        <div className="stack">
          <section className="card">
            <h2>Pending confirmations</h2>
            {confirmations.length === 0 ? (
              <p className="muted">Nothing to confirm. All entries are clear.</p>
            ) : (
              <ul className="confirm-list">
                {confirmations.map((c) => (
                  <li key={c.id} className="confirm-item">
                    <div className="confirm-head">
                      <strong>{c.question}</strong>
                      <span className="muted small">
                        {c.kind === 'NAME' ? 'Ambiguous name' : 'Check amount'} · message #{c.messageId}
                      </span>
                    </div>
                    <div className="btn-row">
                      {c.options.map((opt) => (
                        <button
                          key={opt.value}
                          className={opt.value === 'CANCEL' ? 'btn btn-ghost' : 'btn btn-primary'}
                          onClick={() => resolve(c.id, opt.value)}
                        >
                          {opt.label}
                        </button>
                      ))}
                    </div>
                  </li>
                ))}
              </ul>
            )}
          </section>

          <section className="card">
            <h2>Simulate WhatsApp message</h2>
            <p className="muted small">
              Sends the same payload WhatsApp would send to <code>POST /api/webhooks/whatsapp</code>.
            </p>

            <label className="field">
              <span>Sender number</span>
              <input value={sender} onChange={(e) => setSender(e.target.value)} />
            </label>

            <label className="field">
              <span>Message</span>
              <textarea
                rows={2}
                value={text}
                placeholder="e.g. Ramesh ko 500 udhaar diya"
                onChange={(e) => setText(e.target.value)}
              />
            </label>

            <div className="chips">
              {SAMPLES.map((s) => (
                <button key={s} type="button" className="chip" onClick={() => setText(s)}>
                  {s}
                </button>
              ))}
            </div>

            <div className="btn-row">
              <button className="btn btn-primary" disabled={busy} onClick={() => send(newMessageId(), text)}>
                {busy ? 'Sending…' : 'Send message'}
              </button>
              <button
                className="btn btn-ghost"
                disabled={busy || !lastSent}
                title="Sends the last message again with the same message ID"
                onClick={() => send(lastSent.id, lastSent.text)}
              >
                Replay last (duplicate test)
              </button>
            </div>

            {simResult && (
              <div className="sim-result">
                <StatusBadge status={simResult.status} />
                <span>{simResult.message}</span>
              </div>
            )}
          </section>

          <VoiceNoteInput sender={sender} onSent={load} />
        </div>

        <section className="card">
          <div className="card-head">
            <h2>Recent messages</h2>
            <Link to="/audit">Full audit →</Link>
          </div>
          <ul className="activity-list">
            {messages.slice(0, 8).map((m) => (
              <li key={m.id} className="activity-item">
                <div>
                  <div className="activity-text">
                    {m.transcript?.text ?? m.body ?? <span className="muted">(audio, not transcribed)</span>}
                  </div>
                  <div className="muted small">
                    {formatDate(m.receivedAt)} · {m.type?.toLowerCase()}
                    {m.parsed?.amountPaise != null &&
                      ` · ${labelOf(m.parsed.intent)} ${formatMoney(m.parsed.amountPaise)}`}
                  </div>
                </div>
                <StatusBadge status={m.status} />
              </li>
            ))}
            {messages.length === 0 && <li className="muted">No messages yet.</li>}
          </ul>
        </section>
      </div>
    </div>
  );
}