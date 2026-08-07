import { expect as baseExpect } from "@playwright/test";
import type { Result as AxeViolation } from "axe-core";
import type { AccountResponse, ProblemDetail } from "../api/types";
import { formatViolations } from "./accessibility";

declare module "@playwright/test" {
  interface Matchers<R, T> {
    /** Asserts an AccountResponse's balance equals `expected`, comparing to cent precision. */
    toHaveBalance(this: T, expected: number): R;
    /** Asserts a ProblemDetail (RFC 7807) has the given status and, optionally, a detail substring. */
    toBeProblemDetail(this: T, expectedStatus: number, detailContains?: string): R;
    /** Asserts an axe scan returned no serious or critical accessibility violations. */
    toHaveNoBlockingViolations(this: T): R;
  }
}

export const expect = baseExpect.extend({
  toHaveBalance(received: AccountResponse, expected: number) {
    const actual = Math.round(received.balance * 100);
    const wanted = Math.round(expected * 100);
    const pass = actual === wanted;
    return {
      pass,
      message: () =>
        pass
          ? `expected account ${received.id} not to have balance ${expected.toFixed(2)}`
          : `expected account ${received.id} to have balance ${expected.toFixed(2)}, got ${received.balance.toFixed(2)}`,
    };
  },

  toHaveNoBlockingViolations(received: readonly AxeViolation[]) {
    const pass = received.length === 0;
    return {
      pass,
      message: () =>
        pass
          ? "expected the page to have serious or critical accessibility violations, but it had none"
          : `expected no serious or critical accessibility violations, found ${received.length}:\n\n` +
            formatViolations(received),
    };
  },

  toBeProblemDetail(received: ProblemDetail, expectedStatus: number, detailContains?: string) {
    const statusMatches = received.status === expectedStatus;
    const detailMatches = detailContains === undefined || (received.detail ?? "").includes(detailContains);
    const pass = statusMatches && detailMatches;
    return {
      pass,
      message: () =>
        pass
          ? `expected problem detail not to match status ${expectedStatus}` +
            (detailContains ? ` and detail containing "${detailContains}"` : "")
          : `expected problem detail with status ${expectedStatus}` +
            (detailContains ? ` and detail containing "${detailContains}"` : "") +
            `, got ${JSON.stringify(received)}`,
    };
  },
});
