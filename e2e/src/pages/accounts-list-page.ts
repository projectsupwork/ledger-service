import type { Locator, Page } from "@playwright/test";

export interface CreateAccountFormInput {
  readonly ownerName: string;
  readonly currency: string;
  readonly initialBalance: string;
}

/**
 * Page Object for the accounts list + create-account screen.
 * Exposes locators and actions only — assertions belong in the test.
 */
export class AccountsListPage {
  readonly accountsTable: Locator;
  readonly loadingState: Locator;
  readonly errorState: Locator;
  readonly emptyState: Locator;

  readonly ownerNameInput: Locator;
  readonly currencyInput: Locator;
  readonly initialBalanceInput: Locator;
  readonly createAccountSubmit: Locator;

  constructor(private readonly page: Page) {
    this.accountsTable = page.getByTestId("accounts-table");
    this.loadingState = page.getByTestId("loading-state");
    this.errorState = page.getByTestId("error-state");
    this.emptyState = page.getByTestId("empty-state");

    this.ownerNameInput = page.getByTestId("owner-name-input");
    this.currencyInput = page.getByTestId("currency-input");
    this.initialBalanceInput = page.getByTestId("initial-balance-input");
    this.createAccountSubmit = page.getByTestId("create-account-submit");
  }

  async goto(): Promise<void> {
    await this.page.goto("/accounts");
  }

  accountRowLink(accountId: string): Locator {
    return this.page.locator(`a[href="/accounts/${accountId}"]`);
  }

  balanceCell(accountId: string): Locator {
    return this.page.getByTestId(`balance-${accountId}`);
  }

  async openAccount(accountId: string): Promise<void> {
    await this.accountRowLink(accountId).click();
  }

  async fillCreateAccountForm(input: CreateAccountFormInput): Promise<void> {
    await this.ownerNameInput.fill(input.ownerName);
    await this.currencyInput.fill(input.currency);
    await this.initialBalanceInput.fill(input.initialBalance);
  }

  async submitCreateAccountForm(): Promise<void> {
    await this.createAccountSubmit.click();
  }
}
