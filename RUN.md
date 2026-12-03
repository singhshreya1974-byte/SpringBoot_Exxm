# Running Munim AI (backend + frontend)

Two processes: the Spring Boot API on **8080** and the Vite dev server on **5173**.
The frontend calls `/api/...`, which Vite proxies to `http://localhost:8080`
(see `munim-ai-frontend/vite.config.js`), so there are no CORS issues.

## 1. Backend

```powershell
cd backend
java -jar target\backend-0.0.1-SNAPSHOT.jar
```

Wait for `Started BackendApplication` (about 10–15 s). The API is then on
<http://localhost:8080>. It uses a file-backed H2 database at
`backend\data\munim.mv.db` and seeds four demo contacts on first run.

To build from source instead:

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

## 2. Frontend

In a second terminal:

```powershell
cd munim-ai-frontend
npm.cmd install
npm.cmd run dev
```

Open <http://localhost:5173>.

> On Windows, use `npm.cmd` (not `npm`) if PowerShell blocks `npm.ps1`
> because of the execution policy.

## Configuration

`munim-ai-frontend/.env`:

```ini
VITE_USE_MOCK=false          # use the real backend
VITE_API_KEY=munim-demo-key  # must match app.security.api-key
VITE_API_BASE_URL=           # empty = use the Vite proxy
```

Set `VITE_USE_MOCK=true` to run the UI on in-memory mock data instead.

Backend defaults (override with environment variables):

| Setting | Default |
| --- | --- |
| API key (`MUNIM_API_KEY`) | `munim-demo-key` |
| WhatsApp verify token (`MUNIM_VERIFY_TOKEN`) | `munim-demo-verify` |
| Allowlisted sender (`MUNIM_ALLOWED_SENDERS`) | `919900000001` |
| Confirmation threshold (`MUNIM_CONFIRM_THRESHOLD`) | `10000` |
| Seed demo data (`MUNIM_SEED`) | `true` |

## Demo walkthrough (Dashboard)

The "Simulate WhatsApp message" box sends the same payload WhatsApp Cloud API
would post to `/api/webhooks/whatsapp`. Use sender `919900000001` and try:

1. `Ramesh Kumar ko 500 udhaar diya` → posted as a charge.
2. **Replay last (duplicate test)** → ignored as a duplicate.
3. `Ramesh ko 500 udhaar` → asks which Ramesh; pick one to confirm.
4. Open **Ledger**, reverse an entry with a reason → a compensating entry is
   added and the original is marked reversed (nothing is deleted).
5. **Audit history** shows every message, transcript, parsed intent,
   confirmation and result.

## Reset the demo database

Stop the backend, delete `backend\data\munim.mv.db`, and start it again. The
seed data is recreated on startup.
