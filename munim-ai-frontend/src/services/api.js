// Single place for every backend call.
//
// By default the app uses the real Spring Boot backend through the Vite dev
// proxy (see vite.config.js): relative "/api/..." calls are forwarded to
// http://localhost:8080. Set VITE_USE_MOCK=true in .env to run on mock data.
//
// The backend speaks "rupees + CHARGE/PAYMENT/POSTED", while the UI speaks
// "paise + CREDIT_GIVEN/PAYMENT_RECEIVED/COMMITTED". The adapter functions
// below translate between the two so the pages stay simple.

import { mockApi } from './mockData';

export const USE_MOCK = (import.meta.env.VITE_USE_MOCK ?? 'true') === 'true';
const BASE_URL = import.meta.env.VITE_API_BASE_URL ?? '';
const API_KEY = import.meta.env.VITE_API_KEY ?? 'munim-demo-key';

async function request(path, { method = 'GET', body } = {}) {
  const headers = {
    'Content-Type': 'application/json',
    'X-API-Key': API_KEY,
  };
  const token = localStorage.getItem('munim_token');
  if (token) headers.Authorization = `Bearer ${token}`;

  const res = await fetch(`${BASE_URL}${path}`, {
    method,
    headers,
    body: body ? JSON.stringify(body) : undefined,
  });

  if (!res.ok) {
    let message = `Request failed (${res.status})`;
    try {
      const data = await res.json();
      message = data.message || data.error || message;
    } catch {
      // response had no JSON body
    }
    throw new Error(message);
  }

  const text = await res.text();
  return text ? JSON.parse(text) : null;
}

// Same shape WhatsApp Cloud API sends, so the backend's fixture adapter and
// real adapter can share one parser.
export function buildWhatsAppPayload({ from, text, messageId }) {
  return {
    object: 'whatsapp_business_account',
    entry: [
      {
        id: 'fixture',
        changes: [
          {
            field: 'messages',
            value: {
              messaging_product: 'whatsapp',
              messages: [
                {
                  from,
                  id: messageId,
                  timestamp: String(Math.floor(Date.now() / 1000)),
                  type: 'text',
                  text: { body: text },
                },
              ],
            },
          },
        ],
      },
    ],
  };
}

// ---------- backend -> UI adapters ----------

const toPaise = (rupees) => Math.round(Number(rupees ?? 0) * 100);

const mapIntent = (type) => {
  switch (type) {
    case 'CHARGE':
      return 'CREDIT_GIVEN';
    case 'PAYMENT':
      return 'PAYMENT_RECEIVED';
    case 'REVERSAL':
      return 'REVERSAL';
    default:
      return null;
  }
};

const mapMessageStatus = (status) => {
  switch (status) {
    case 'POSTED':
      return 'COMMITTED';
    case 'NEEDS_CONFIRMATION':
      return 'AWAITING_CONFIRMATION';
    case 'CANCELLED':
      return 'REJECTED';
    case 'FAILED':
      return 'FAILED';
    case 'RECEIVED':
      return 'RECEIVED';
    default:
      return status;
  }
};

const mapConfirmationStatus = (status) => {
  switch (status) {
    case 'PENDING':
      return 'OPEN';
    case 'CONFIRMED':
      return 'CONFIRMED';
    case 'CANCELLED':
      return 'REJECTED';
    default:
      return status;
  }
};

const mapContact = (c) => ({
  id: c.id,
  name: c.name,
  phone: c.phone,
  aliases: c.aliases ?? [],
  active: c.active,
  balancePaise: toPaise(c.balance),
  createdAt: c.createdAt,
});

const mapLedgerEntry = (e) => ({
  id: e.id,
  contactId: e.contactId,
  contactName: e.contactName,
  type: mapIntent(e.type),
  amountPaise: toPaise(e.signedAmount),
  amount: e.amount,
  description: e.description,
  createdAt: e.createdAt,
  reversesEntryId: e.reversalOfEntryId ?? null,
  reversedByEntryId: e.reversedByEntryId ?? null,
  sourceMessageId: e.sourceMessageId ?? null,
  reversed: e.reversed,
});

const confirmationKind = (reason) => {
  if (reason === 'AMBIGUOUS_CONTACT' || reason === 'MISSING_CONTACT') return 'NAME';
  if (reason === 'UNKNOWN_INTENT') return 'INTENT';
  return 'AMOUNT';
};

const parseCandidates = (value) => {
  if (!value) return [];
  return value
    .split('|')
    .map((part) => {
      const idx = part.indexOf(':');
      const id = idx >= 0 ? part.slice(0, idx) : part;
      const label = idx >= 0 ? part.slice(idx + 1) : part;
      return { value: String(id).trim(), label: label.trim() };
    })
    .filter((option) => option.value);
};

const mapConfirmation = (c) => {
  const kind = confirmationKind(c.reason);
  let options = [];

  if (kind === 'NAME') {
    options = parseCandidates(c.candidateContacts);
  } else if (kind === 'INTENT') {
    options = [
      { value: 'CHARGE', label: 'Udhaar diya (CHARGE)' },
      { value: 'PAYMENT', label: 'Payment mila (PAYMENT)' },
    ];
  } else {
    const amounts = (c.amountCandidates || '')
      .split(',')
      .map((value) => value.trim())
      .filter(Boolean);
    if (amounts.length) {
      options = amounts.map((amount) => ({ value: amount, label: `₹${amount}` }));
    } else if (c.parsedAmount != null) {
      options = [
        { value: 'YES', label: `Haan, ₹${Number(c.parsedAmount).toFixed(2)} sahi hai` },
      ];
    }
  }

  options.push({ value: 'CANCEL', label: 'Cancel' });

  return {
    id: c.id,
    messageId: c.messageId,
    kind,
    question: c.question,
    options,
    status: mapConfirmationStatus(c.status),
    createdAt: c.createdAt,
    resolvedAt: c.resolvedAt,
    resolution: c.resolutionNote ?? null,
    pending: {
      intent: mapIntent(c.intentType),
      amountPaise: c.parsedAmount != null ? toPaise(c.parsedAmount) : null,
      contactId: null,
    },
    reason: c.reason,
    candidateContacts: c.candidateContacts,
  };
};

const deriveParsed = (m) => {
  const confidence = m.transcript?.confidence ?? null;
  const entry = m.ledgerEntries?.[0];

  if (entry) {
    return {
      intent: mapIntent(entry.type),
      contactName: m.contactName ?? null,
      amountPaise: Math.abs(toPaise(entry.signedAmount)),
      amountSource: 'DIGITS',
      confidence,
    };
  }
  if (m.confirmation) {
    return {
      intent: mapIntent(m.confirmation.intentType),
      contactName: m.confirmation.parsedContactName ?? null,
      amountPaise:
        m.confirmation.parsedAmount != null ? toPaise(m.confirmation.parsedAmount) : null,
      amountSource: 'DIGITS',
      confidence,
    };
  }
  return null;
};

const mapAuditMessage = (m) => ({
  id: m.id,
  waMessageId: m.providerMessageId,
  sender: m.senderPhone,
  type: (m.messageType || '').toUpperCase(),
  body: m.textBody,
  receivedAt: m.receivedAt,
  status: mapMessageStatus(m.status),
  transcript: m.transcript ? { text: m.transcript.text, language: null } : null,
  parsed: deriveParsed(m),
  confirmationId: m.confirmation?.id ?? null,
  ledgerEntryId: m.ledgerEntries?.[0]?.id ?? null,
  duplicateOfId: null,
  duplicateCount: m.duplicateCount ?? 0,
  error: m.failureReason ?? null,
  rawStatus: m.status,
});

// ---------- real API ----------

const realApi = {
  async getContacts() {
    const contacts = await request('/api/contacts');
    return Promise.all(
      (contacts ?? []).map(async (contact) => {
        const entries = await request(`/api/contacts/${contact.id}/ledger`);
        const sorted = [...(entries ?? [])].sort((a, b) =>
          String(a.createdAt).localeCompare(String(b.createdAt)),
        );
        return {
          ...mapContact(contact),
          entryCount: sorted.length,
          lastActivityAt: sorted.length ? sorted[sorted.length - 1].createdAt : null,
        };
      }),
    );
  },

  async createContact({ name, phone }) {
    const trimmed = (phone ?? '').trim();
    // The backend requires a phone; the UI treats it as optional.
    const safePhone = trimmed || `9${String(Date.now()).slice(-9)}`;
    const created = await request('/api/contacts', {
      method: 'POST',
      body: {
        name: name.trim(),
        phone: safePhone,
        aliases: [name.trim()],
      },
    });
    return { ...mapContact(created), entryCount: 0, lastActivityAt: null };
  },

  async getContactLedger(contactId) {
    const [contact, entries] = await Promise.all([
      request(`/api/contacts/${contactId}`),
      request(`/api/contacts/${contactId}/ledger`),
    ]);
    const mapped = [...(entries ?? [])]
      .sort(
        (a, b) =>
          String(a.createdAt).localeCompare(String(b.createdAt)) || a.id - b.id,
      )
      .map(mapLedgerEntry);

    return {
      contact: mapContact(contact),
      entries: mapped,
      balancePaise: toPaise(contact.balance),
    };
  },

  async reverseEntry(entryId, reason) {
    const result = await request(`/api/ledger/${entryId}/reverse`, {
      method: 'POST',
      body: { reason },
    });
    return mapLedgerEntry(result.reversal);
  },

  async getMessages() {
    const page = await request('/api/audit/messages?size=100');
    const content = page?.content ?? [];

    const rows = content.map(mapAuditMessage);
    const duplicates = content
      .filter((m) => (m.duplicateCount ?? 0) > 0)
      .map((m) => ({
        id: 1000000 + m.id,
        waMessageId: m.providerMessageId,
        sender: m.senderPhone,
        type: (m.messageType || '').toUpperCase(),
        body: `Duplicate of message #${m.id}`,
        receivedAt: m.receivedAt,
        status: 'DUPLICATE',
        transcript: null,
        parsed: null,
        confirmationId: null,
        ledgerEntryId: null,
        duplicateOfId: m.id,
        duplicateCount: 0,
        error: null,
        rawStatus: 'DUPLICATE',
      }));

    return [...rows, ...duplicates].sort((a, b) => b.id - a.id);
  },

  async getConfirmations(status = 'OPEN') {
    if (status === 'ALL') {
      // The backend only lists pending confirmations, so rebuild the full set
      // from the audit feed, which embeds each message's confirmation.
      const page = await request('/api/audit/messages?size=100');
      const seen = new Map();
      for (const message of page?.content ?? []) {
        if (message.confirmation && !seen.has(message.confirmation.id)) {
          seen.set(message.confirmation.id, mapConfirmation(message.confirmation));
        }
      }
      return [...seen.values()].sort((a, b) => b.id - a.id);
    }

    const list = await request('/api/confirmations');
    return (list ?? []).map(mapConfirmation).sort((a, b) => b.id - a.id);
  },

  async resolveConfirmation(id, choice) {
    const confirmation = await request(`/api/confirmations/${id}`);
    const kind = confirmationKind(confirmation.reason);
    let body = { action: 'CONFIRM', note: 'Resolved from Munim UI' };

    if (choice === 'CANCEL') {
      body = { action: 'CANCEL', note: 'Cancelled from Munim UI' };
    } else if (kind === 'NAME') {
      body.contactId = Number(choice);
    } else if (kind === 'INTENT') {
      body.type = choice;
    } else if (choice !== 'YES') {
      const amount = Number(choice);
      if (Number.isFinite(amount) && amount > 0) body.amount = amount;
    }

    await request(`/api/confirmations/${id}/resolve`, { method: 'POST', body });
    return { id, choice };
  },

  async simulateMessage(msg) {
    const response = await request('/api/webhooks/whatsapp', {
      method: 'POST',
      body: buildWhatsAppPayload(msg),
    });
    const result = response?.messages?.[0] ?? {};

    let status = mapMessageStatus(result.status);
    if (result.duplicate) status = 'DUPLICATE';

    const message =
      result.reply ||
      result.reason ||
      (result.duplicate
        ? 'Duplicate message ignored — no new entry'
        : `Message ${status}`);

    return { status, message, raw: result };
  },
};

export const api = USE_MOCK ? mockApi : realApi;
