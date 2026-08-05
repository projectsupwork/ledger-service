import { test as base } from "@playwright/test";
import { LedgerApiClient } from "../api/ledger-api-client";
import type { AccountResponse } from "../api/types";
import { AccountDetailPage } from "../pages/account-detail-page";
import { AccountsListPage } from "../pages/accounts-list-page";
import { TransferPage } from "../pages/transfer-page";
import { buildCreateAccountRequest } from "../support/builders";

interface LedgerFixtures {
  /** Typed API client, pointed at API_BASE_URL. Used for API tests and to seed UI test state. */
  apiClient: LedgerApiClient;
  /** An account created via the API with sane defaults — never via clicking through the UI. */
  seededAccount: AccountResponse;
  /** Two accounts sharing a currency, seeded via the API, ready to transfer between. */
  seededAccountPair: readonly [AccountResponse, AccountResponse];

  accountsListPage: AccountsListPage;
  accountDetailPage: AccountDetailPage;
  transferPage: TransferPage;
}

export const test = base.extend<LedgerFixtures>({
  // Built on its own APIRequestContext, pinned to the backend's base URL, rather than
  // the built-in `request` fixture — the `ui` project's baseURL points at the web app,
  // not the API, so this fixture must not inherit it.
  apiClient: async ({ playwright }, use) => {
    const context = await playwright.request.newContext({
      baseURL: process.env["API_BASE_URL"] ?? "http://localhost:8080",
    });
    await use(new LedgerApiClient(context));
    await context.dispose();
  },

  seededAccount: async ({ apiClient }, use) => {
    const account = await apiClient.createAccount(buildCreateAccountRequest());
    await use(account);
  },

  seededAccountPair: async ({ apiClient }, use) => {
    const currency = "USD";
    const source = await apiClient.createAccount(buildCreateAccountRequest({ currency, initialBalance: 1000 }));
    const target = await apiClient.createAccount(buildCreateAccountRequest({ currency, initialBalance: 0 }));
    await use([source, target]);
  },

  accountsListPage: async ({ page }, use) => {
    await use(new AccountsListPage(page));
  },

  accountDetailPage: async ({ page }, use) => {
    await use(new AccountDetailPage(page));
  },

  transferPage: async ({ page }, use) => {
    await use(new TransferPage(page));
  },
});

export { expect } from "../support/matchers";
