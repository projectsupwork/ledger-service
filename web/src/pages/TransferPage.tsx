import { useState, type FormEvent } from "react";
import { ApiError, transferMoney } from "../api/client";
import type { TransferResponse } from "../api/types";
import { ErrorMessage } from "../components/StatusMessage";
import { Link } from "../router";

export function TransferPage() {
  const [sourceAccountId, setSourceAccountId] = useState("");
  const [targetAccountId, setTargetAccountId] = useState("");
  const [amount, setAmount] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState("");
  const [result, setResult] = useState<TransferResponse | undefined>(undefined);

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setError("");
    setResult(undefined);
    setSubmitting(true);

    transferMoney(
      { sourceAccountId, targetAccountId, amount: Number(amount) },
      crypto.randomUUID()
    )
      .then((transfer) => {
        setResult(transfer);
        setAmount("");
      })
      .catch((err: unknown) => {
        setError(err instanceof ApiError ? err.message : "failed to transfer money");
      })
      .finally(() => setSubmitting(false));
  };

  return (
    <section>
      <h1>Transfer money</h1>
      <form onSubmit={handleSubmit} aria-label="Transfer money">
        <label htmlFor="source-account-id">
          Source account id
          <input
            id="source-account-id"
            data-testid="source-account-input"
            value={sourceAccountId}
            onChange={(event) => setSourceAccountId(event.target.value)}
            required
          />
        </label>
        <label htmlFor="target-account-id">
          Target account id
          <input
            id="target-account-id"
            data-testid="target-account-input"
            value={targetAccountId}
            onChange={(event) => setTargetAccountId(event.target.value)}
            required
          />
        </label>
        <label htmlFor="amount">
          Amount
          <input
            id="amount"
            data-testid="amount-input"
            type="number"
            min="0.01"
            step="0.01"
            value={amount}
            onChange={(event) => setAmount(event.target.value)}
            required
          />
        </label>
        {error && <ErrorMessage message={error} />}
        <button type="submit" data-testid="transfer-submit" disabled={submitting}>
          {submitting ? "Transferring…" : "Transfer"}
        </button>
      </form>

      {result && (
        <p data-testid="transfer-success">
          Transferred {result.amount.toFixed(2)} {result.currency}.{" "}
          <Link to={`/accounts/${result.sourceAccountId}`}>View source account</Link>
        </p>
      )}
    </section>
  );
}
