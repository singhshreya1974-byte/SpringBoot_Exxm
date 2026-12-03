// In-memory fake backend so the UI works before the Spring Boot APIs are ready.
// The shapes returned here are the contract the backend team should match.

import { formatMoney } from './format';

const OWNER_NUMBERS = ['919900000001']; // allowlisted shop owner
const delay = (ms = 200) => new Promise((resolve) => setTimeout(resolve, ms));
const clone = (value) => JSON.parse(JSON.stringify(value));
const nowIso = () => new Date().toISOString();
const nextId = (list) => Math.max(0, ...list.map((item) => item.id)) + 1;

const db = {
  contacts: [
    { id: 1, name: 'Ramesh Kumar', phone: '9811111111' },
    { id: 2, name: 'Ramesh Sharma', phone: '9822222222' },
    { id: 3, name: 'Sunita Devi', phone: '9833333333' },
    { id: 4, name: 'Mohan Lal', phone: '9844444444' },
  ],
  entries: [
    { id: 1, contactId: 1, type: 'CREDIT_GIVEN', amountPaise: 50000, description: 'Ramesh Kumar ko 500 udhaar diya', createdAt: '2026-12-01T04:45:00Z', reversesEntryId: null, sourceMessageId: 1 },
    { id: 2, contactId: 3, type: 'CREDIT_GIVEN', amountPaise: 120000, description: 'Sunita ko 1200 ka saaman diya', createdAt: '2026-12-01T06:30:00Z', reversesEntryId: null, sourceMessageId: 2 },
    { id: 3, contactId: 3, type: 'PAYMENT_RECEIVED', amountPaise: -50000, description: 'Sunita se 500 mile', createdAt: '2026-12-02T05:00:00Z', reversesEntryId: null, sourceMessageId: 3 },
    { id: 4, contactId: 4, type: 'CREDIT_GIVEN', amountPaise: 30000, description: 'Mohan ko 300 diye', createdAt: '2026-12-02T09:00:00Z', reversesEntryId: null, sourceMessageId: 4 },
    { id: 5, contactId: 4, type: 'REVERSAL', amountPaise: -30000, description: 'Reversal of #4: wrong customer', createdAt: '2026-12-02T09:10:00Z', reversesEntryId: 4, sourceMessageId: null },
    { id: 6, contactId: 2, type: 'CREDIT_GIVEN', amountPaise: 75000, description: 'Ramesh Sharma ko 750 udhaar', createdAt: '2026-12-02T11:00:00Z', reversesEntryId: null, sourceMessageId: 5 },
  ],
  messages: [
    { id: 1, waMessageId: 'wamid.seed001', sender: '919876543210', type: 'AUDIO', body: null, receivedAt: '2026-12-01T04:44:50Z', status: 'COMMITTED', transcript: { text: 'Ramesh Kumar ko 500 udhaar diya', language: 'hi' }, parsed: { intent: 'CREDIT_GIVEN', contactName: 'Ramesh Kumar', amountPaise: 50000, amountSource: 'DIGITS', confidence: 0.96 }, confirmationId: null, ledgerEntryId: 1, error: null },
    { id: 2, waMessageId: 'wamid.seed002', sender: '919876543210', type: 'TEXT', body: 'Sunita ko 1200 ka saaman diya', receivedAt: '2026-12-01T06:29:40Z', status: 'COMMITTED', transcript: { text: 'Sunita ko 1200 ka saaman diya', language: 'hi-Latn' }, parsed: { intent: 'CREDIT_GIVEN', contactName: 'Sunita', amountPaise: 120000, amountSource: 'DIGITS', confidence: 0.95 }, confirmationId: null, ledgerEntryId: 2, error: null },
    { id: 3, waMessageId: 'wamid.seed003', sender: '919876543210', type: 'AUDIO', body: null, receivedAt: '2026-12-02T04:59:30Z', status: 'COMMITTED', transcript: { text: 'Sunita se 500 mile', language: 'hi' }, parsed: { intent: 'PAYMENT_RECEIVED', contactName: 'Sunita', amountPaise: 50000, amountSource: 'DIGITS', confidence: 0.93 }, confirmationId: null, ledgerEntryId: 3, error: null },
    { id: 4, waMessageId: 'wamid.seed004', sender: '919876543210', type: 'TEXT', body: 'Mohan ko 300 diye', receivedAt: '2026-12-02T08:59:45Z', status: 'COMMITTED', transcript: { text: 'Mohan ko 300 diye', language: 'hi-Latn' }, parsed: { intent: 'CREDIT_GIVEN', contactName: 'Mohan', amountPaise: 30000, amountSource: 'DIGITS', confidence: 0.94 }, confirmationId: null, ledgerEntryId: 4, error: null },
    { id: 5, waMessageId: 'wamid.seed005', sender: '919876543210', type: 'TEXT', body: 'Ramesh Sharma ko 750 udhaar', receivedAt: '2026-12-02T10:59:40Z', status: 'COMMITTED', transcript: { text: 'Ramesh Sharma ko 750 udhaar', language: 'hi-Latn' }, parsed: { intent: 'CREDIT_GIVEN', contactName: 'Ramesh Sharma', amountPaise: 75000, amountSource: 'DIGITS', confidence: 0.95 }, confirmationId: null, ledgerEntryId: 6, error: null },
    { id: 6, waMessageId: 'wamid.seed001', sender: '919876543210', type: 'AUDIO', body: null, receivedAt: '2026-12-02T11:30:00Z', status: 'DUPLICATE', duplicateOfId: 1, transcript: null, parsed: null, confirmationId: null, ledgerEntryId: null, error: null },
    { id: 7, waMessageId: 'wamid.seed007', sender: '919876543210', type: 'AUDIO', body: null, receivedAt: '2026-12-03T05:20:00Z', status: 'AWAITING_CONFIRMATION', transcript: { text: 'Ramesh ko dhai sau diye', language: 'hi' }, parsed: { intent: 'CREDIT_GIVEN', contactName: 'Ramesh', amountPaise: 25000, amountSource: 'WORDS', confidence: 0.7 }, confirmationId: 1, ledgerEntryId: null, error: null },
    { id: 8, waMessageId: 'wamid.seed008', sender: '919000000000', type: 'TEXT', body: 'Ramesh ko 10000 diye', receivedAt: '2026-12-03T06:00:00Z', status: 'REJECTED', transcript: null, parsed: null, confirmationId: null, ledgerEntryId: null, error: 'Sender not in allowlist' },
  ],
  confirmations: [
    {
      id: 1,
      messageId: 7,
      kind: 'NAME',
      question: '"Ramesh" — kaunse Ramesh? (₹250)',
      options: [
        { value: '1', label: 'Ramesh Kumar' },
        { value: '2', label: 'Ramesh Sharma' },
        { value: 'CANCEL', label: 'Cancel' },
      ],
      status: 'OPEN',
      createdAt: '2026-12-03T05:20:05Z',
      resolvedAt: null,
      resolution: null,
      pending: { intent: 'CREDIT_GIVEN', amountPaise: 25000 },
    },
  ],
};

// ---------- helpers ----------

const balanceOf = (contactId) =>
  db.entries.filter((e) => e.contactId === contactId).reduce((sum, e) => sum + e.amountPaise, 0);

function withStats(contact) {
  const entries = db.entries.filter((e) => e.contactId === contact.id);
  const lastActivityAt = entries.reduce(
    (latest, e) => (!latest || e.createdAt > latest ? e.createdAt : latest),
    null,
  );
  return { ...contact, balancePaise: balanceOf(contact.id), entryCount: entries.length, lastActivityAt };
}

// Tiny Hinglish number parser (the real one lives in the backend)
const UNITS = { ek: 1, do: 2, teen: 3, char: 4, chaar: 4, panch: 5, paanch: 5, chhe: 6, saat: 7, aath: 8, nau: 9, das: 10, bees: 20, pachas: 50, pachaas: 50 };
const FRACTIONS = { sawa: 1.25, dedh: 1.5, dhai: 2.5, dhaai: 2.5 };
const MULTIPLIERS = { sau: 100, hazar: 1000, hazaar: 1000, lakh: 100000 };

function wordsToPaise(text) {
  let total = 0;
  let current = null;
  for (const word of text.toLowerCase().split(/\s+/)) {
    if (UNITS[word] != null) current = (current ?? 0) + UNITS[word];
    else if (FRACTIONS[word] != null) current = FRACTIONS[word];
    else if (MULTIPLIERS[word] != null) {
      total += (current ?? 1) * MULTIPLIERS[word];
      current = null;
    }
  }
  if (current) total += current;
  return total ? Math.round(total * 100) : null;
}

function parseMessage(text) {
  const match = text.trim().match(/^(.+?)\s+(ko|se)\s+(.+)$/i);
  if (!match) return null;
  const [, contactName, particle, rest] = match;
  const intent = particle.toLowerCase() === 'se' ? 'PAYMENT_RECEIVED' : 'CREDIT_GIVEN';
  const digits = rest.match(/\d+(?:\.\d{1,2})?/);
  if (digits) {
    return { intent, contactName, amountPaise: Math.round(parseFloat(digits[0]) * 100), amountSource: 'DIGITS', confidence: 0.95 };
  }
  const fromWords = wordsToPaise(rest);
  if (fromWords) {
    return { intent, contactName, amountPaise: fromWords, amountSource: 'WORDS', confidence: 0.7 };
  }
  return null;
}

function findContacts(name) {
  const n = name.trim().toLowerCase();
  const exact = db.contacts.filter((c) => c.name.toLowerCase() === n);
  if (exact.length) return exact;
  return db.contacts.filter((c) => c.name.toLowerCase().startsWith(n));
}

function commitEntry(message, contactId, intent, amountPaise) {
  const entry = {
    id: nextId(db.entries),
    contactId,
    type: intent,
    amountPaise: intent === 'PAYMENT_RECEIVED' ? -amountPaise : amountPaise,
    description: message.transcript?.text ?? message.body,
    createdAt: nowIso(),
    reversesEntryId: null,
    sourceMessageId: message.id,
  };
  db.entries.push(entry);
  message.status = 'COMMITTED';
  message.ledgerEntryId = entry.id;
  return entry;
}

function createConfirmation(message, kind, question, options, pending) {
  const confirmation = {
    id: nextId(db.confirmations),
    messageId: message.id,
    kind,
    question,
    options: [...options, { value: 'CANCEL', label: 'Cancel' }],
    status: 'OPEN',
    createdAt: nowIso(),
    resolvedAt: null,
    resolution: null,
    pending,
  };
  db.confirmations.push(confirmation);
  message.status = 'AWAITING_CONFIRMATION';
  message.confirmationId = confirmation.id;
  return { status: 'AWAITING_CONFIRMATION', message: `Needs confirmation: ${question}` };
}

// ---------- fake API ----------

export const mockApi = {
  async getContacts() {
    await delay();
    return clone(db.contacts.map(withStats));
  },

  async createContact({ name, phone }) {
    await delay();
    if (!name?.trim()) throw new Error('Name is required');
    if (db.contacts.some((c) => c.name.toLowerCase() === name.trim().toLowerCase())) {
      throw new Error('A contact with this name already exists');
    }
    const contact = { id: nextId(db.contacts), name: name.trim(), phone: phone?.trim() ?? '' };
    db.contacts.push(contact);
    return clone(withStats(contact));
  },

  async getContactLedger(contactId) {
    await delay();
    const contact = db.contacts.find((c) => c.id === Number(contactId));
    if (!contact) throw new Error('Contact not found');
    const entries = db.entries
      .filter((e) => e.contactId === contact.id)
      .sort((a, b) => a.createdAt.localeCompare(b.createdAt) || a.id - b.id)
      .map((e) => ({
        ...e,
        reversedByEntryId: db.entries.find((r) => r.reversesEntryId === e.id)?.id ?? null,
      }));
    return clone({ contact: withStats(contact), entries, balancePaise: balanceOf(contact.id) });
  },

  async reverseEntry(entryId, reason) {
    await delay();
    const original = db.entries.find((e) => e.id === Number(entryId));
    if (!original) throw new Error('Entry not found');
    if (original.type === 'REVERSAL') throw new Error('A reversal cannot be reversed');
    if (db.entries.some((e) => e.reversesEntryId === original.id)) {
      throw new Error('This entry is already reversed');
    }
    const reversal = {
      id: nextId(db.entries),
      contactId: original.contactId,
      type: 'REVERSAL',
      amountPaise: -original.amountPaise,
      description: `Reversal of #${original.id}${reason ? `: ${reason}` : ''}`,
      createdAt: nowIso(),
      reversesEntryId: original.id,
      sourceMessageId: null,
    };
    db.entries.push(reversal);
    return clone(reversal);
  },

  async getMessages() {
    await delay();
    return clone([...db.messages].sort((a, b) => b.id - a.id));
  },

  async getConfirmations(status = 'OPEN') {
    await delay();
    const list = status === 'ALL' ? db.confirmations : db.confirmations.filter((c) => c.status === status);
    return clone([...list].sort((a, b) => b.id - a.id));
  },

  async resolveConfirmation(id, choice) {
    await delay();
    const confirmation = db.confirmations.find((c) => c.id === Number(id));
    if (!confirmation) throw new Error('Confirmation not found');
    if (confirmation.status !== 'OPEN') throw new Error('Confirmation already resolved');
    const message = db.messages.find((m) => m.id === confirmation.messageId);
    confirmation.resolvedAt = nowIso();
    confirmation.resolution = choice;

    if (choice === 'CANCEL') {
      confirmation.status = 'REJECTED';
      message.status = 'REJECTED';
      message.error = 'Cancelled by shop owner';
      return clone(confirmation);
    }

    const contactId = confirmation.kind === 'NAME' ? Number(choice) : confirmation.pending.contactId;
    confirmation.status = 'CONFIRMED';
    commitEntry(message, contactId, confirmation.pending.intent, confirmation.pending.amountPaise);
    return clone(confirmation);
  },

  async simulateMessage({ from, text, messageId }) {
    await delay();
    const base = {
      id: nextId(db.messages),
      waMessageId: messageId,
      sender: from,
      type: 'TEXT',
      body: text,
      receivedAt: nowIso(),
      transcript: null,
      parsed: null,
      confirmationId: null,
      ledgerEntryId: null,
      error: null,
    };

    const original = db.messages.find((m) => m.waMessageId === messageId && m.status !== 'DUPLICATE');
    if (original) {
      db.messages.push({ ...base, status: 'DUPLICATE', duplicateOfId: original.id });
      return { status: 'DUPLICATE', message: `Duplicate of message #${original.id} — ignored, no new entry` };
    }

    if (!OWNER_NUMBERS.includes(from)) {
      db.messages.push({ ...base, status: 'REJECTED', error: 'Sender not in allowlist' });
      return { status: 'REJECTED', message: 'Sender is not allowlisted' };
    }

    const message = { ...base, status: 'TRANSCRIBED', transcript: { text, language: 'hi-Latn' } };
    db.messages.push(message);

    const parsed = parseMessage(text);
    if (!parsed) {
      message.status = 'FAILED';
      message.error = 'Could not understand the message';
      return { status: 'FAILED', message: message.error };
    }
    message.parsed = parsed;

    const matches = findContacts(parsed.contactName);
    if (matches.length === 0) {
      message.status = 'FAILED';
      message.error = `No contact named "${parsed.contactName}"`;
      return { status: 'FAILED', message: message.error };
    }

    if (matches.length > 1) {
      return createConfirmation(
        message,
        'NAME',
        `"${parsed.contactName}" — kaunse? (${formatMoney(parsed.amountPaise)})`,
        matches.map((c) => ({ value: String(c.id), label: c.name })),
        { intent: parsed.intent, amountPaise: parsed.amountPaise },
      );
    }

    if (parsed.amountSource === 'WORDS') {
      return createConfirmation(
        message,
        'AMOUNT',
        `${matches[0].name}: ${formatMoney(parsed.amountPaise)} — sahi hai?`,
        [{ value: 'YES', label: 'Haan, sahi hai' }],
        { intent: parsed.intent, amountPaise: parsed.amountPaise, contactId: matches[0].id },
      );
    }

    const entry = commitEntry(message, matches[0].id, parsed.intent, parsed.amountPaise);
    return { status: 'COMMITTED', message: `Entry #${entry.id} saved for ${matches[0].name}` };
  },
};