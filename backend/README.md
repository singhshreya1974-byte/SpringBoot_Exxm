# Munim AI — Voice-Note Khata (Backend)

A small, runnable Spring Boot backend that turns Hindi / Hinglish / English voice notes
(and text) into a shopkeeper's ledger entries. It accepts WhatsApp-shaped webhooks,
transcribes audio, parses the intent, asks for confirmation when something is ambiguous,
and keeps an append-only ledger with reversible entries and a full audit trail.

This is a **backend only** project. All responses are JSON.

---

## What it does

1. Receives a WhatsApp webhook (Meta-shaped) or a normalized fixture message.
2. Ignores duplicate messages (deduplicated per provider message id).
3. Transcribes audio (optional Whisper adapter) or uses the text body.
4. Parses the transcript with an offline rule-based Hindi/Hinglish/English parser.
5. Matches the named contact and detects ambiguity (amount, contact, intent, high value).
6. Posts a ledger entry, or creates a **pending confirmation** when something is unclear.
7. Lets you confirm/cancel the pending entry, reverse a posted entry, and inspect the audit log.

The ledger is **append-only**: a reversal does not delete the original. It marks the
original as reversed and adds a compensating `REVERSAL` entry, so balances stay correct
and the history is preserved.

---

## Requirements

- Java 17+ (the Maven wrapper is included, so no separate Maven install is needed)
- Windows: `.\mvnw.cmd`, macOS/Linux: `./mvnw`

---

## Quick start

```powershell
cd "C:\Users\mayan\OneDrive\Desktop\Munim AI\backend"

# Run the tests
.\mvnw.cmd test

# Start the app (default port 8080)
.\mvnw.cmd spring-boot:run
```

Or build and run the jar:

```powershell
.\mvnw.cmd -q -DskipTests package
java -jar target\backend-0.0.1-SNAPSHOT.jar
```

Use a different port if 8080 is busy:

```powershell
java -jar target\backend-0.0.1-SNAPSHOT.jar --server.port=18080
```

The app is ready when you can load the dashboard:

```
http://localhost:8080/api/dashboard
```

> **Startup note (OneDrive):** on a OneDrive-synced folder the first start can take
> ~20–30 seconds while H2 creates its files. Wait for `Started BackendApplication`
> in the log before sending requests.

---

## Seeded data

On first start (`app.seed.enabled=true`) four contacts are created:

| Contact      | Phone          | Aliases                        |
| ------------ | -------------- | ------------------------------ |
| Ramesh Kumar | 919876543210   | ramesh, ramesh kumar           |
| Ramesh Gupta | 919876543211   | ramesh, ramesh gupta           |
| Sharma Ji    | 919876543212   | sharma, suresh sharma          |
| Priya Devi   | 919876543213   | priya, priya devi              |

Demo defaults:

| Setting                  | Value              |
| ------------------------ | ------------------ |
| Management API key       | `munim-demo-key`   |
| WhatsApp verify token    | `munim-demo-verify`|
| Allowlisted sender       | `919900000001`     |
| High-value threshold     | `10000`            |
| H2 file database         | `./data/munim`     |
| H2 console               | `/h2-console`      |

The allowlisted sender is the shopkeeper's own WhatsApp number; the customer is
identified by name inside the message text.

Override any of these with environment variables:

```
MUNIM_API_KEY, MUNIM_VERIFY_TOKEN, MUNIM_APP_SECRET,
MUNIM_ALLOWED_SENDERS, MUNIM_CONFIRM_THRESHOLD, MUNIM_SEED,
OPENAI_API_KEY, OPENAI_WHISPER_URL, OPENAI_WHISPER_MODEL
```

---

## Authentication

All `/api/**` routes require an `X-API-Key` header **except** the WhatsApp webhook:

```
X-API-Key: munim-demo-key
```

The webhook (`/api/webhooks/whatsapp`) is exempt and instead supports Meta's
`X-Hub-Signature-256` HMAC check when `MUNIM_APP_SECRET` is set.

> On Windows PowerShell, use `curl.exe` (not `curl`, which is an alias for
> `Invoke-WebRequest`) for the examples below.

---

## API overview

| Method | Path                                   | Purpose                              |
| ------ | -------------------------------------- | ------------------------------------ |
| GET    | `/api/webhooks/whatsapp`               | Meta webhook verification handshake  |
| POST   | `/api/webhooks/whatsapp`               | Meta-shaped or normalized webhook    |
| POST   | `/api/fixtures/whatsapp`               | Send a test message without WhatsApp |
| GET    | `/api/contacts`                        | List contacts with balances          |
| POST   | `/api/contacts`                        | Create a contact                     |
| GET    | `/api/contacts/{id}`                   | Contact detail                       |
| GET    | `/api/contacts/{id}/ledger`            | Ledger entries for a contact         |
| GET    | `/api/ledger/{id}`                     | Single ledger entry                  |
| POST   | `/api/ledger/{id}/reverse`             | Reverse an entry (compensating)      |
| GET    | `/api/confirmations`                   | Pending confirmations                |
| GET    | `/api/confirmations/{id}`              | Confirmation detail                  |
| POST   | `/api/confirmations/{id}/resolve`      | Confirm or cancel                    |
| GET    | `/api/audit/messages`                  | Paged transcript + status audit      |
| GET    | `/api/audit/messages/{id}`             | Single message audit (raw payload)   |
| GET    | `/api/dashboard`                       | Balances, contacts, recent messages  |

---

## Demo walkthrough (curl)

Set the base URL and key once:

```powershell
$base = "http://localhost:8080"
$h = @{ "X-API-Key" = "munim-demo-key" }
```

### 1. Post a clean entry

```powershell
$body = @{
  messageId = "demo-1"
  from      = "919900000001"
  type      = "text"
  text      = "Ramesh Kumar ko 500 udhar diya"
} | ConvertTo-Json

Invoke-RestMethod -Method Post -Uri "$base/api/fixtures/whatsapp" `
  -Headers $h -ContentType "application/json" -Body $body
```

Expect `status = POSTED` and a `ledgerEntryId`.

### 2. Replay the same message (duplicate)

Send the exact same request again. Expect `duplicate = true`, the same
`messageId`/`ledgerEntryId`, and **no** second ledger entry.

### 3. Ambiguous amount → confirmation

```powershell
$amb = @{
  messageId = "demo-2"
  from      = "919900000001"
  type      = "text"
  text      = "Ramesh Kumar ko 700 ya 800 udhar diya"
} | ConvertTo-Json

$pending = Invoke-RestMethod -Method Post -Uri "$base/api/fixtures/whatsapp" `
  -Headers $h -ContentType "application/json" -Body $amb
```

Expect `status = NEEDS_CONFIRMATION`, a `pendingConfirmationId`, and no ledger entry.
Inspect it:

```powershell
Invoke-RestMethod -Uri "$base/api/confirmations/$($pending.pendingConfirmationId)" -Headers $h
```

### 4. Confirm the amount

```powershell
$resolve = @{ action = "CONFIRM"; amount = 700.00; note = "confirmed 700" } | ConvertTo-Json

Invoke-RestMethod -Method Post `
  -Uri "$base/api/confirmations/$($pending.pendingConfirmationId)/resolve" `
  -Headers $h -ContentType "application/json" -Body $resolve
```

Expect `status = CONFIRMED` and a new `ledgerEntryId`.

### 5. Reverse the original entry

```powershell
$reverse = @{ reason = "wrong customer" } | ConvertTo-Json

Invoke-RestMethod -Method Post -Uri "$base/api/ledger/1/reverse" `
  -Headers $h -ContentType "application/json" -Body $reverse
```

Expect `original.reversed = true`, a new `reversal.id`, and the balance restored.
Reversing the same entry again returns **409 Conflict**.

### 6. Audit + dashboard

```powershell
Invoke-RestMethod -Uri "$base/api/audit/messages?size=10" -Headers $h
Invoke-RestMethod -Uri "$base/api/dashboard" -Headers $h
```

The audit shows each message's transcript, status, duplicate count, pending
confirmation, and resulting ledger entries.

---

## Demo checklist mapping

| Requirement                          | Where it is proven                                   |
| ------------------------------------ | ---------------------------------------------------- |
| Replay duplicate messages            | Step 2 — `duplicate = true`, one ledger entry        |
| Confirm an ambiguous amount          | Steps 3–4 — `NEEDS_CONFIRMATION` → `CONFIRMED`       |
| Reverse with auditable trail         | Step 5 — original `reversed=true` + `REVERSAL` entry |
| Transcript + confirmation audit      | Step 6 — `/api/audit/messages`                       |
| Contact balances / dashboard         | Step 6 — `/api/dashboard`                            |

---

## Parsing rules (offline, no API key needed)

- **Intent:** `udhar / baaki / due / credit` → `CHARGE`; `jama / paid / mila / received` → `PAYMENT`.
  Devanagari equivalents (`उधार`, `बाकी`, `जमा`, `मिला`) are supported.
- **Amount:** extracts numbers with optional `₹ / rs / inr / rupees`. Multiple different
  amounts become an ambiguous-amount confirmation.
- **Contact:** full-name/alias phrase match, then token + fuzzy (Levenshtein) scoring.
  A tie between contacts becomes an ambiguous-contact confirmation.
- **High value:** amounts above `10000` require confirmation.
- Unknown intent, missing amount, or unknown contact also require confirmation.

The parser is deliberately simple and deterministic for the demo. The `IntentParser`
interface is the seam where a structured-LLM implementation can be added later.

---

## Audio / Whisper

`POST /api/fixtures/whatsapp` with `type = "audio"` and either:

- `text` — a pre-written transcript (works offline, no key), or
- `audioUrl` — a downloadable audio URL, transcribed via OpenAI Whisper when
  `OPENAI_API_KEY` is set.

Meta audio messages pass the media id as the media reference; real media download is
left as an integration point for production.

---

## Project layout

```
src/main/java/com/munim/backend
├── config        API-key filter, security
├── domain        Contact, InboundMessage, Transcript, PendingConfirmation, LedgerEntry
├── exception     ApiException + global error handler
├── parser        TextNormalizer, ContactMatcher, RuleBasedIntentParser
├── repository    Spring Data JPA repositories
├── seed          DemoDataSeeder
├── service       ingest, ledger, confirmation, audit, dashboard, transcription
└── web           controllers + DTOs
```

Key invariants:

- Money is `BigDecimal` (scale 2); balances are derived from `signedAmount` sums.
- Ledger entries are never deleted; reversal is a compensating entry.
- Duplicate provider message ids are rejected before any posting.

---

## Tests

```powershell
.\mvnw.cmd test
```

Covers: context load, Hinglish/Hindi parsing, amount and contact ambiguity,
duplicate replay, ambiguous-amount confirmation, ambiguous-contact choice,
high-value confirmation, allowlist rejection, and reversal audit trail.
