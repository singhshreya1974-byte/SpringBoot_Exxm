// Single place for every backend call.
// While the Spring Boot APIs are not ready, the app runs on mock data.
// To use the real backend, create a file named ".env" in munim-ai-frontend with:
//   VITE_USE_MOCK=false
// (and restart `npm run dev`). Calls go to /api/... and Vite proxies them to localhost:8080.

import { mockApi } from './mockData';

export const USE_MOCK = (import.meta.env.VITE_USE_MOCK ?? 'true') === 'true';
const BASE_URL = import.meta.env.VITE_API_BASE_URL ?? '';

async function request(path, { method = 'GET', body } = {}) {
  const headers = { 'Content-Type': 'application/json' };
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

// Multipart upload (no JSON Content-Type — the browser sets the boundary)
async function upload(path, formData) {
  const headers = {};
  const token = localStorage.getItem('munim_token');
  if (token) headers.Authorization = `Bearer ${token}`;

  const res = await fetch(`${BASE_URL}${path}`, { method: 'POST', headers, body: formData });
  if (!res.ok) {
    let message = `Upload failed (${res.status})`;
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

const realApi = {
  getContacts: () => request('/api/contacts'),
  createContact: (contact) => request('/api/contacts', { method: 'POST', body: contact }),
  getContactLedger: (contactId) => request(`/api/contacts/${contactId}/ledger`),
  reverseEntry: (entryId, reason) =>
    request(`/api/ledger/${entryId}/reverse`, { method: 'POST', body: { reason } }),
  getMessages: () => request('/api/audit/messages'),
  getConfirmations: (status = 'OPEN') => request(`/api/confirmations?status=${status}`),
  resolveConfirmation: (id, choice) =>
    request(`/api/confirmations/${id}/resolve`, { method: 'POST', body: { choice } }),
  simulateMessage: (msg) =>
    request('/api/webhooks/whatsapp', { method: 'POST', body: buildWhatsAppPayload(msg) }),
  // Voice note → backend fixture adapter → Whisper → LLM → ledger
  simulateAudio: ({ from, messageId, blob, fileName, transcript, language }) => {
    const form = new FormData();
    form.append('file', blob, fileName);
    form.append('from', from);
    form.append('messageId', messageId);
    if (language) form.append('language', language);
    if (transcript) form.append('clientTranscript', transcript); // optional hint, backend may ignore
    return upload('/api/webhooks/fixture/audio', form);
  },
};

export const api = USE_MOCK ? mockApi : realApi;