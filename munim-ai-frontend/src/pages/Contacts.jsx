import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../services/api';
import { formatDate, formatMoney } from '../services/format';

const EMPTY_FORM = { name: '', phone: '' };

export default function Contacts() {
  const [contacts, setContacts] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [query, setQuery] = useState('');

  const [showForm, setShowForm] = useState(false);
  const [form, setForm] = useState(EMPTY_FORM);
  const [formError, setFormError] = useState('');
  const [saving, setSaving] = useState(false);

  const load = useCallback(async () => {
    try {
      const data = await api.getContacts();
      setContacts(data ?? []);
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

  async function handleAdd(e) {
    e.preventDefault();
    if (!form.name.trim()) {
      setFormError('Name is required');
      return;
    }
    if (form.phone && !/^\d{10,12}$/.test(form.phone.trim())) {
      setFormError('Phone must be 10–12 digits');
      return;
    }
    setSaving(true);
    try {
      await api.createContact({ name: form.name.trim(), phone: form.phone.trim() });
      setForm(EMPTY_FORM);
      setFormError('');
      setShowForm(false);
      await load();
    } catch (err) {
      setFormError(err.message);
    } finally {
      setSaving(false);
    }
  }

  const filtered = contacts.filter((c) =>
    `${c.name} ${c.phone ?? ''}`.toLowerCase().includes(query.trim().toLowerCase()),
  );

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <h1>Contacts</h1>
          <p className="muted">Har customer ka balance. Positive = customer owes you.</p>
        </div>
        <button className="btn btn-primary" onClick={() => setShowForm((v) => !v)}>
          {showForm ? 'Close' : '+ Add contact'}
        </button>
      </div>

      {error && <div className="alert alert-danger">{error}</div>}

      {showForm && (
        <form className="card form-inline" onSubmit={handleAdd}>
          <label className="field">
            <span>Name</span>
            <input
              value={form.name}
              onChange={(e) => {
                setForm({ ...form, name: e.target.value });
                setFormError('');
              }}
              placeholder="Ramesh Kumar"
            />
          </label>
          <label className="field">
            <span>Phone (optional)</span>
            <input
              value={form.phone}
              onChange={(e) => {
                setForm({ ...form, phone: e.target.value });
                setFormError('');
              }}
              placeholder="9811111111"
            />
          </label>
          <button className="btn btn-primary" disabled={saving}>
            {saving ? 'Saving…' : 'Save'}
          </button>
          {formError && <p className="error-text">{formError}</p>}
        </form>
      )}

      <section className="card">
        <input
          className="search"
          placeholder="Search by name or phone…"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
        />

        {loading ? (
          <p className="muted">Loading contacts…</p>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Name</th>
                  <th>Phone</th>
                  <th className="num">Balance</th>
                  <th className="num">Entries</th>
                  <th>Last activity</th>
                  <th></th>
                </tr>
              </thead>
              <tbody>
                {filtered.map((c) => (
                  <tr key={c.id}>
                    <td><strong>{c.name}</strong></td>
                    <td className="muted">{c.phone || '—'}</td>
                    <td className={`num ${c.balancePaise > 0 ? 'text-danger' : c.balancePaise < 0 ? 'text-success' : ''}`}>
                      {formatMoney(c.balancePaise)}
                    </td>
                    <td className="num">{c.entryCount ?? '—'}</td>
                    <td className="muted">{formatDate(c.lastActivityAt)}</td>
                    <td className="right">
                      <Link className="btn btn-ghost btn-sm" to={`/ledger/${c.id}`}>View ledger</Link>
                    </td>
                  </tr>
                ))}
                {filtered.length === 0 && (
                  <tr>
                    <td colSpan={6} className="muted center">No contacts found.</td>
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