import type { Locator, Page } from "@playwright/test";

/**
 * Page Object for the single-account detail + statement screen.
 * Exposes locators and actions only — assertions belong in the test.
 */
export class AccountDetailPage {
  readonly loadingState: Locator;
  readonly errorState: Locator;
  readonly balance: Locator;
  readonly statementTable: Locator;
  readonly emptyState: Locator;
  readonly backLink: Locator;

  readonly prevPageButton: Locator;
  readonly nextPageButton: Locator;
  readonly pageIndicator: Locator;

  constructor(private readonly page: Page) {
    this.loadingState = page.getByTestId("loading-state");
    this.errorState = page.getByTestId("error-state");
    this.balance = page.getByTestId("account-balance");
    this.statementTable = page.getByTestId("statement-table");
    this.emptyState = page.getByTestId("empty-state");
    this.backLink = page.getByRole("link", { name: /back to accounts/i });

    this.prevPageButton = page.getByTestId("statement-prev-page");
    this.nextPageButton = page.getByTestId("statement-next-page");
    this.pageIndicator = page.getByTestId("statement-page-indicator");
  }

  async goto(accountId: string): Promise<void> {
    await this.page.goto(`/accounts/${accountId}`);
  }

  async goToNextStatementPage(): Promise<void> {
    await this.nextPageButton.click();
  }

  async goToPreviousStatementPage(): Promise<void> {
    await this.prevPageButton.click();
  }
}
