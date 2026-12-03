// In-memory fake backend so the UI works before the Spring Boot APIs are ready.
// The shapes returned here are the contract the backend team should match.
// Understands Hinglish ("Ramesh ko 500 diye"), English ("Gave Ramesh 500")
// and Devanagari Hindi ("रमेश को 500 दिए").

import { formatMoney, labelOf } from './format';

const OWNER_NUMBERS = ['919876543210']; // allowlisted shop owner
const delay = (ms = 200) => new Promise((resolve) => setTimeout(resolve, ms));
const clone = (value) => JSON.parse(JSON.stringify(value));
const nowIso = () => new Date().toISOString();
const nextId = (list) => Math.max(0, ...list.map((item) => item.id)) + 1;
const toPaise = (rupees) => Math.round(rupees * 100);

const db = {
  contacts: [
    { id: 1, name: 'Ramesh Kumar', phone: '9811111111', aliases: ['रमेश कुमार'] },
    { id: 2, name: 'Ramesh Sharma', phone: '9822222222', aliases: ['रमेश शर्मा'] },
    { id: 3, name: 'Sunita Devi', phone: '9833333333', aliases: ['सुनीता देवी'] },
    { id: 4, name: 'Mohan Lal', phone: '9844444444', aliases: ['मोहन लाल'] },
  ],
  entries: [
    { id: 1, contactId: 1, type: 'CREDIT_GIVEN', amountPaise: 50000, description: 'Ramesh Kumar ko 500 udhaar diya', createdAt: '2026-12-01T04:45:00Z', reversesEntryId: null, sourceMessageId: 1 },
    { id: 2, contactId: 3, type: 'CREDIT_GIVEN', amountPaise: 120000, description: 'Sunita ko 1200 ka saaman diya', createdAt: '2026-12-01T06:30:00Z', reversesEntryId: null, sourceMessageId: 2 },
    { id: 3, contactId: 3, type: 'PAYMENT_RECEIVED', amountPaise: -50000, description: 'सुनीता से 500 मिले', createdAt: '2026-12-02T05:00:00Z', reversesEntryId: null, sourceMessageId: 3 },
    { id: 4, contactId: 4, type: 'CREDIT_GIVEN', amountPaise: 30000, description: 'Gave Mohan 300', createdAt: '2026-12-02T09:00:00Z', reversesEntryId: null, sourceMessageId: 4 },
    { id: 5, contactId: 4, type: 'REVERSAL', amountPaise: -30000, description: 'Reversal of #4: wrong customer', createdAt: '2026-12-02T09:10:00Z', reversesEntryId: 4, sourceMessageId: null },
    { id: 6, contactId: 2, type: 'CREDIT_GIVEN', amountPaise: 75000, description: 'Ramesh Sharma ko 750 udhaar', createdAt: '2026-12-02T11:00:00Z', reversesEntryId: null, sourceMessageId: 5 },
  ],
  messages: [
    { id: 1, waMessageId: 'wamid.seed001', sender: '919876543210', type: 'AUDIO', body: null, audio: { fileName: 'voice-1.ogg', durationSec: 4 }, receivedAt: '2026-12-01T04:44:50Z', status: 'COMMITTED', transcript: { text: 'Ramesh Kumar ko 500 udhaar diya', language: 'hi-Latn' }, parsed: { intent: 'CREDIT_GIVEN', contactName: 'ramesh kumar', amountPaise: 50000, amountSource: 'DIGITS', confidence: 0.95 }, confirmationId: null, ledgerEntryId: 1, error: null },
    { id: 2, waMessageId: 'wamid.seed002', sender: '919876543210', type: 'TEXT', body: 'Sunita ko 1200 ka saaman diya', receivedAt: '2026-12-01T06:29:40Z', status: 'COMMITTED', transcript: { text: 'Sunita ko 1200 ka saaman diya', language: 'hi-Latn' }, parsed: { intent: 'CREDIT_GIVEN', contactName: 'sunita', amountPaise: 120000, amountSource: 'DIGITS', confidence: 0.95 }, confirmationId: null, ledgerEntryId: 2, error: null },
    { id: 3, waMessageId: 'wamid.seed003', sender: '919876543210', type: 'AUDIO', body: null, audio: { fileName: 'voice-3.ogg', durationSec: 3 }, receivedAt: '2026-12-02T04:59:30Z', status: 'COMMITTED', transcript: { text: 'सुनीता से 500 मिले', language: 'hi' }, parsed: { intent: 'PAYMENT_RECEIVED', contactName: 'सुनीता', amountPaise: 50000, amountSource: 'DIGITS', confidence: 0.95 }, confirmationId: null, ledgerEntryId: 3, error: null },
    { id: 4, waMessageId: 'wamid.seed004', sender: '919876543210', type: 'TEXT', body: 'Gave Mohan 300', receivedAt: '2026-12-02T08:59:45Z', status: 'COMMITTED', transcript: { text: 'Gave Mohan 300', language: 'en' }, parsed: { intent: 'CREDIT_GIVEN', contactName: 'mohan', amountPaise: 30000, amountSource: 'DIGITS', confidence: 0.95 }, confirmationId: null, ledgerEntryId: 4, error: null },
    { id: 5, waMessageId: 'wamid.seed005', sender: '919876543210', type: 'TEXT', body: 'Ramesh Sharma ko 750 udhaar', receivedAt: '2026-12-02T10:59:40Z', status: 'COMMITTED', transcript: { text: 'Ramesh Sharma ko 750 udhaar', language: 'hi-Latn' }, parsed: { intent: 'CREDIT_GIVEN', contactName: 'ramesh sharma', amountPaise: 75000, amountSource: 'DIGITS', confidence: 0.95 }, confirmationId: null, ledgerEntryId: 6, error: null },
    { id: 6, waMessageId: 'wamid.seed001', sender: '919876543210', type: 'AUDIO', body: null, audio: { fileName: 'voice-1.ogg', durationSec: 4 }, receivedAt: '2026-12-02T11:30:00Z', status: 'DUPLICATE', duplicateOfId: 1, transcript: null, parsed: null, confirmationId: null, ledgerEntryId: null, error: null },
    { id: 7, waMessageId: 'wamid.seed007', sender: '919876543210', type: 'AUDIO', body: null, audio: { fileName: 'voice-7.ogg', durationSec: 3 }, receivedAt: '2026-12-03T05:20:00Z', status: 'AWAITING_CONFIRMATION', transcript: { text: 'Ramesh ko dhai sau diye', language: 'hi-Latn' }, parsed: { intent: 'CREDIT_GIVEN', contactName: 'ramesh', amountPaise: 25000, amountSource: 'WORDS', confidence: 0.75 }, confirmationId: 1, ledgerEntryId: null, error: null },
    { id: 8, waMessageId: 'wamid.seed008', sender: '919000000000', type: 'TEXT', body: 'Ramesh ko 10000 diye', receivedAt: '2026-12-03T06:00:00Z', status: 'REJECTED', transcript: null, parsed: null, confirmationId: null, ledgerEntryId: null, error: 'Sender not in allowlist' },
  ],
  confirmations: [
    {
      id: 1,
      messageId: 7,
      kind: 'NAME',
      question: '"ramesh" — kaunse? (₹250)',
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

// ======================= language parsing =======================

const DEVANAGARI_DIGITS = '०१२३४५६७८९';

// lower-case, Devanagari digits → 0-9, drop nukta, ₹/punctuation, split "500rs" → "500 rs"
export function normalize(text) {
  return (text ?? '')
    .normalize('NFD')
    .replace(/\u093C/g, '')
    .toLowerCase()
    .replace(/[०-९]/g, (d) => String(DEVANAGARI_DIGITS.indexOf(d)))
    .replace(/(\d),(?=\d)/g, '$1')
    .replace(/(\d)([a-z\u0900-\u097F])/g, '$1 $2')
    .replace(/([a-z\u0900-\u097F])(\d)/g, '$1 $2')
    .replace(/(?<!\d)\.|\.(?!\d)/g, ' ')
    .replace(/[₹,!?;:"'()[\]{}\-–—।॥/]/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
}

const UNITS = {
  ek: 1, one: 1, एक: 1,
  do: 2, two: 2, दो: 2,
  teen: 3, three: 3, तीन: 3,
  char: 4, chaar: 4, four: 4, चार: 4,
  panch: 5, paanch: 5, five: 5, पांच: 5, पाँच: 5,
  chhe: 6, chhah: 6, six: 6, छह: 6, छः: 6, छे: 6,
  saat: 7, seven: 7, सात: 7,
  aath: 8, eight: 8, आठ: 8,
  nau: 9, nine: 9, नौ: 9,
  das: 10, ten: 10, दस: 10,
  bees: 20, twenty: 20, बीस: 20,
  tees: 30, thirty: 30, तीस: 30,
  chalis: 40, chaalis: 40, forty: 40, चालीस: 40,
  pachas: 50, pachaas: 50, fifty: 50, पचास: 50,
};
const FRACTIONS = { sawa: 1.25, सवा: 1.25, dedh: 1.5, डेढ: 1.5, dhai: 2.5, dhaai: 2.5, ढाई: 2.5 };
const HALF_PREFIX = new Set(['saade', 'sadhe', 'saadhe', 'साढे']);
const MULTIPLIERS = {
  sau: 100, hundred: 100, सौ: 100,
  hazar: 1000, hazaar: 1000, thousand: 1000, k: 1000, हजार: 1000,
  lakh: 100000, lac: 100000, लाख: 100000,
};
const AMBIGUOUS_UNITS = new Set(['do', 'दो']); // "do" also means "give"

const RECEIVED_PARTICLES = new Set(['se', 'from', 'से']);
const GIVEN_PARTICLES = new Set(['ko', 'to', 'को']);
const RECEIVED_WORDS = new Set(['mile', 'mila', 'mili', 'jama', 'wapas', 'received', 'got', 'paid', 'returned', 'deposited', 'मिले', 'मिला', 'मिली', 'जमा', 'वापस', 'लौटाए']);
const GIVEN_WORDS = new Set(['diya', 'diye', 'di', 'udhaar', 'udhar', 'gave', 'given', 'lent', 'credit', 'owes', 'becha', 'दिया', 'दिए', 'दी', 'उधार', 'बेचा']);
const HINGLISH_MARKERS = new Set(['ko', 'se', 'diya', 'diye', 'mile', 'mila', 'udhaar', 'udhar', 'rupaye', 'sau', 'hazaar', 'hazar', 'ka', 'ki', 'ne', 'jama', 'wapas']);

function detectLanguage(text) {
  if (/[\u0900-\u097F]/.test(text)) return 'hi';
  return normalize(text).split(' ').some((t) => HINGLISH_MARKERS.has(t)) ? 'hi-Latn' : 'en';
}

// "1200", "1.5 lakh", "2k", "५००"
function digitsToRupees(tokens) {
  for (let i = 0; i < tokens.length; i += 1) {
    if (/^\d+(\.\d+)?$/.test(tokens[i])) {
      return parseFloat(tokens[i]) * (MULTIPLIERS[tokens[i + 1]] ?? 1);
    }
  }
  return null;
}

// "paanch sau", "dedh sau", "saade teen sau", "do hazaar paanch sau", "ढाई सौ", "five hundred"
function wordsToRupees(tokens) {
  let total = 0;
  let current = null;
  let half = false;
  let usedMultiplier = false;

  tokens.forEach((tok, i) => {
    const next = tokens[i + 1];
    const prev = tokens[i - 1] ?? '';
    if (HALF_PREFIX.has(tok)) {
      half = true;
    } else if (UNITS[tok] != null) {
      if (AMBIGUOUS_UNITS.has(tok) && MULTIPLIERS[next] == null) return;
      current = (current ?? 0) + UNITS[tok] + (half ? 0.5 : 0);
      half = false;
    } else if (FRACTIONS[tok] != null) {
      current = FRACTIONS[tok];
    } else if (MULTIPLIERS[tok] != null && !/^\d/.test(prev)) {
      if (current == null && tok === 'k') return;
      total += (current ?? 1) * MULTIPLIERS[tok];
      current = null;
      usedMultiplier = true;
    }
  });

  if (current) total += current;
  return total > 0 ? { value: total, usedMultiplier } : null;
}

export function parseMessage(text) {
  const tokens = normalize(text).split(' ').filter(Boolean);
  const language = detectLanguage(text);

  let received = 0;
  let given = 0;
  tokens.forEach((t) => {
    if (RECEIVED_PARTICLES.has(t)) received += 2;
    else if (RECEIVED_WORDS.has(t)) received += 1;
    if (GIVEN_PARTICLES.has(t)) given += 2;
    else if (GIVEN_WORDS.has(t)) given += 1;
  });
  if (received === given) {
    return { error: 'Could not tell if money was given or received', language };
  }
  const intent = received > given ? 'PAYMENT_RECEIVED' : 'CREDIT_GIVEN';

  const digits = digitsToRupees(tokens);
  const words = wordsToRupees(tokens);

  if (digits != null) {
    // Compare the number with the spoken words — if they disagree, ask before writing
    if (words?.usedMultiplier && Math.abs(words.value - digits) > 0.001) {
      return { intent, amountPaise: toPaise(digits), alternativePaise: toPaise(words.value), amountSource: 'MISMATCH', confidence: 0.5, language };
    }
    return { intent, amountPaise: toPaise(digits), amountSource: 'DIGITS', confidence: 0.95, language };
  }
  if (words) {
    return { intent, amountPaise: toPaise(words.value), amountSource: 'WORDS', confidence: 0.75, language };
  }
  return { error: 'No amount found in the message', intent, language };
}

// Finds contacts whose full name (or alias) appears in the text, else by first name
export function findContacts(text) {
  const padded = ` ${normalize(text)} `;
  const namesOf = (c) => [c.name, ...(c.aliases ?? [])].map(normalize);

  let spokenName = null;
  const full = db.contacts.filter((c) =>
    namesOf(c).some((n) => {
      if (padded.includes(` ${n} `)) {
        spokenName = n;
        return true;
      }
      return false;
    }),
  );
  if (full.length) return { matches: full, spokenName };

  const byFirst = db.contacts.filter((c) =>
    namesOf(c).some((n) => {
      const first = n.split(' ')[0];
      if (padded.includes(` ${first} `)) {
        spokenName = first;
        return true;
      }
      return false;
    }),
  );
  return { matches: byFirst, spokenName };
}

// ======================= ledger helpers =======================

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
  message.error = null;
  return entry;
}

function fail(message, error) {
  message.status = 'FAILED';
  message.error = error;
  return { status: 'FAILED', message: error };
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

// Dedupe + allowlist. Returns { message } to continue, or { result } if stopped here.
function receiveInbound({ from, messageId, type, body = null, audio = null }) {
  const base = {
    id: nextId(db.messages),
    waMessageId: messageId,
    sender: from,
    type,
    body,
    audio,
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
    return { result: { status: 'DUPLICATE', message: `Duplicate of message #${original.id} — ignored, no new entry` } };
  }

  if (!OWNER_NUMBERS.includes(from)) {
    db.messages.push({ ...base, status: 'REJECTED', error: 'Sender not in allowlist' });
    return { result: { status: 'REJECTED', message: 'Sender is not allowlisted' } };
  }

  const message = { ...base, status: 'RECEIVED' };
  db.messages.push(message);
  return { message };
}

// Transcript → intent → contact → (confirm | commit)
function processText(message, text) {
  message.transcript = { text, language: detectLanguage(text) };
  message.status = 'TRANSCRIBED';

  const parsed = parseMessage(text);
  if (parsed.error) {
    message.parsed = parsed.intent ? { intent: parsed.intent, language: parsed.language } : null;
    return fail(message, parsed.error);
  }

  const { matches, spokenName } = findContacts(text);
  message.parsed = { ...parsed, contactName: spokenName };
  if (matches.length === 0) return fail(message, 'No known contact found in the message');

  const { intent, amountPaise, alternativePaise } = parsed;

  if (matches.length > 1) {
    return createConfirmation(
      message,
      'NAME',
      `"${spokenName}" — kaunse? (${formatMoney(amountPaise)})`,
      matches.map((c) => ({ value: String(c.id), label: c.name })),
      { intent, amountPaise },
    );
  }

  const contact = matches[0];

  if (parsed.amountSource === 'MISMATCH') {
    return createConfirmation(
      message,
      'AMOUNT',
      `${contact.name}: ${formatMoney(amountPaise)} ya ${formatMoney(alternativePaise)}?`,
      [
        { value: String(amountPaise), label: formatMoney(amountPaise) },
        { value: String(alternativePaise), label: formatMoney(alternativePaise) },
      ],
      { intent, contactId: contact.id, amountPaise },
    );
  }

  if (parsed.amountSource === 'WORDS') {
    return createConfirmation(
      message,
      'AMOUNT',
      `${contact.name}: ${formatMoney(amountPaise)} — sahi hai?`,
      [{ value: String(amountPaise), label: `Haan, ${formatMoney(amountPaise)}` }],
      { intent, contactId: contact.id, amountPaise },
    );
  }

  const entry = commitEntry(message, contact.id, intent, amountPaise);
  return {
    status: 'COMMITTED',
    message: `${labelOf(intent)} ${formatMoney(amountPaise)} — entry #${entry.id} for ${contact.name}`,
  };
}

// ======================= fake API =======================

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
    const contact = { id: nextId(db.contacts), name: name.trim(), phone: phone?.trim() ?? '', aliases: [] };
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

    const { pending } = confirmation;
    const contactId = confirmation.kind === 'NAME' ? Number(choice) : pending.contactId;
    const amountPaise = confirmation.kind === 'AMOUNT' ? Number(choice) : pending.amountPaise;
    confirmation.status = 'CONFIRMED';
    commitEntry(message, contactId, pending.intent, amountPaise);
    return clone(confirmation);
  },

  // Text message (Hinglish / English / Devanagari)
  async simulateMessage({ from, text, messageId }) {
    await delay();
    const { message, result } = receiveInbound({ from, messageId, type: 'TEXT', body: text });
    if (result) return result;
    return processText(message, text);
  },

  // Voice note. In mock mode the transcript comes from the browser's speech recognition
  // (or is typed by hand); the real backend transcribes the audio with Whisper.
  async simulateAudio({ from, messageId, transcript, fileName, durationSec }) {
    await delay(400);
    const { message, result } = receiveInbound({
      from,
      messageId,
      type: 'AUDIO',
      audio: { fileName, durationSec: durationSec ?? null },
    });
    if (result) return result;
    if (!transcript?.trim()) return fail(message, 'Mock mode cannot transcribe audio — no transcript given');
    return processText(message, transcript.trim());
  },
};