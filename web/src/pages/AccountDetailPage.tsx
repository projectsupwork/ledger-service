import { useEffect, useState } from "react";
import { ApiError, getAccount, getStatement } from "../api/client";
import type { AccountResponse, LedgerEntryResponse } from "../api/types";
import { EmptyMessage, ErrorMessage, LoadingMessage } from "../components/StatusMessage";
import { Link } from "../router";

type LoadState = "loading" | "loaded" | "error";

const PAGE_SIZE = 10;

export function AccountDetailPage({ accountId }: { readonly accountId: string }) {
  const [account, setAccount] = useState<AccountResponse | undefined>(undefined);
  const [entries, setEntries] = useState<readonly LedgerEntryResponse[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loadState, setLoadState] = useState<LoadState>("loading");
  const [loadError, setLoadError] = useState("");

  useEffect(() => {
    setLoadState("loading");
    Promise.all([getAccount(accountId), getStatement(accountId, page, PAGE_SIZE)])
      .then(([accountResponse, statementResponse]) => {
        setAccount(accountResponse);
        setEntries(statementResponse.content);
        setTotalPages(statementResponse.totalPages);
        setLoadState("loaded");
      })
      .catch((error: unknown) => {
        setLoadError(error instanceof ApiError ? error.message : "failed to load account");
        setLoadState("error");
      });
  }, [accountId, page]);

  return (
    <section>
      <Link to="/accounts">&larr; Back to accounts</Link>

      {loadState === "loading" && <LoadingMessage label="Loading account…" />}
      {loadState === "error" && <ErrorMessage message={loadError} />}

      {loadState === "loaded" && account && (
        <>
          <h1>{account.ownerName}</h1>
          <p data-testid="account-balance">
            Balance: {account.balance.toFixed(2)} {account.currency}
          </p>

          <h2>Statement</h2>
          {entries.length === 0 ? (
            <EmptyMessage message="No transfers yet." />
          ) : (
            <table data-testid="statement-table">
              <thead>
                <tr>
                  <th>Direction</th>
                  <th>Amount</th>
                  <th>Date</th>
                </tr>
              </thead>
              <tbody>
                {entries.map((entry, index) => (
                  <tr key={`${entry.transferId}-${entry.direction}-${index}`}>
                    <td>{entry.direction}</td>
                    <td>
                      {entry.direction === "DEBIT" ? "-" : "+"}
                      {entry.amount.toFixed(2)} {entry.currency}
                    </td>
                    <td>{new Date(entry.occurredAt).toLocaleString()}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}

          {totalPages > 1 && (
            <div>
              <button
                type="button"
                data-testid="statement-prev-page"
                onClick={() => setPage((current) => Math.max(0, current - 1))}
                disabled={page === 0}
              >
                Previous
              </button>
              <span data-testid="statement-page-indicator">
                {" "}
                Page {page + 1} of {totalPages}{" "}
              </span>
              <button
                type="button"
                data-testid="statement-next-page"
                onClick={() => setPage((current) => Math.min(totalPages - 1, current + 1))}
                disabled={page >= totalPages - 1}
              >
                Next
              </button>
            </div>
          )}
        </>
      )}
    </section>
  );
}
