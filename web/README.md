# web

Minimal React + Vite + TypeScript frontend for the ledger service. It exists to
give the Playwright suite in `/e2e` a real UI surface — three screens, no
styling investment beyond usability.

## Screens

- **Accounts** (`/accounts`) — list of accounts plus a create-account form.
- **Account detail** (`/accounts/:id`) — balance and a paginated statement.
- **Transfer** (`/transfer`) — transfer form with API error display.

## Running

```
npm install
npm run dev      # http://localhost:5173, expects the backend on :8080
npm run build    # type-checks (tsc -b) then builds
npm run lint
```

Backend base URL is configurable via `VITE_API_BASE_URL` (defaults to
`http://localhost:8080`).
