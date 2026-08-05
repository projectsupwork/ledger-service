import { LedgerApiError } from "../api/ledger-api-client";

/**
 * Awaits `promise`, expecting it to reject with a LedgerApiError, and returns that error.
 * Keeps negative-path tests free of `.catch()` union types (`T | LedgerApiError`) while
 * still failing loudly if the request unexpectedly succeeds or throws something else.
 */
export async function expectApiError<T>(promise: Promise<T>): Promise<LedgerApiError> {
  try {
    await promise;
  } catch (err) {
    if (err instanceof LedgerApiError) {
      return err;
    }
    throw err;
  }
  throw new Error("expected the request to fail, but it succeeded");
}
