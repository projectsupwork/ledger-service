import { useEffect, useState, type FormEvent } from "react";
import { ApiError, createAccount, listAccounts } from "../api/client";
import type { AccountResponse } from "../api/types";
import { EmptyMessage, ErrorMessage, LoadingMessage } from "../components/StatusMessage";
import { Link } from "../router";

type LoadState = "loading" | "loaded" | "error";

export function AccountsListPage() {
  const [accounts, setAccounts] = useState<readonly AccountResponse[]>([]);
  const [loadState, setLoadState] = useState<LoadState>("loading");
  const [loadError, setLoadError] = useState("");

  const [ownerName, setOwnerName] = useState("");
  const [currency, setCurrency] = useState("USD");
  const [initialBalance, setInitialBalance] = useState("0");
  const [formError, setFormError] = useState("");
  const [submitting, setSubmitting] = useState(false);

  const loadAccounts = () => {
    setLoadState("loading");
    listAccounts()
      .then((page) => {
        setAccounts(page.content);
        setLoadState("loaded");
      })
      .catch((error: unknown) => {
        setLoadError(error instanceof ApiError ? error.message : "failed to load accounts");
        setLoadState("error");
      });
  };

  useEffect(loadAccounts, []);

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setFormError("");
    setSubmitting(true);

    createAccount({ ownerName, currency, initialBalance: Number(initialBalance) })
      .then(() => {
        setOwnerName("");
        setInitialBalance("0");
        loadAccounts();
      })
      .catch((error: unknown) => {
        setFormError(error instanceof ApiError ? error.message : "failed to create account");
      })
      .finally(() => setSubmitting(false));
  };

  return (
    <section>
      <h1>Accounts</h1>

      {loadState === "loading" && <LoadingMessage label="Loading accounts…" />}
      {loadState === "error" && <ErrorMessage message={loadError} />}
      {loadState === "loaded" && accounts.length === 0 && <EmptyMessage message="No accounts yet." />}
      {loadState === "loaded" && accounts.length > 0 && (
        <table data-testid="accounts-table">
          <thead>
            <tr>
              <th>Owner</th>
              <th>Currency</th>
              <th>Balance</th>
            </tr>
          </thead>
          <tbody>
            {accounts.map((account) => (
              <tr key={account.id}>
                <td>
                  <Link className="account-link" to={`/accounts/${account.id}`}>
                    {account.ownerName}
                  </Link>
                </td>
                <td>{account.currency}</td>
                <td data-testid={`balance-${account.id}`}>{account.balance.toFixed(2)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}

      <h2>Create account</h2>
      <form onSubmit={handleSubmit} aria-label="Create account">
        <label htmlFor="owner-name">
          Owner name
          <input
            id="owner-name"
            data-testid="owner-name-input"
            value={ownerName}
            onChange={(event) => setOwnerName(event.target.value)}
            required
          />
        </label>
        <label htmlFor="currency">
          Currency
          <input
            id="currency"
            data-testid="currency-input"
            value={currency}
            onChange={(event) => setCurrency(event.target.value.toUpperCase())}
            maxLength={3}
            required
          />
        </label>
        <label htmlFor="initial-balance">
          Initial balance
          <input
            id="initial-balance"
            data-testid="initial-balance-input"
            type="number"
            min="0"
            step="0.01"
            value={initialBalance}
            onChange={(event) => setInitialBalance(event.target.value)}
            required
          />
        </label>
        {formError && <ErrorMessage message={formError} />}
        <button type="submit" data-testid="create-account-submit" disabled={submitting}>
          {submitting ? "Creating…" : "Create account"}
        </button>
      </form>
    </section>
  );
}
