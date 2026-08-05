import type { Locator, Page } from "@playwright/test";

export interface TransferFormInput {
  readonly sourceAccountId: string;
  readonly targetAccountId: string;
  readonly amount: string;
}

/**
 * Page Object for the transfer form screen.
 * Exposes locators and actions only — assertions belong in the test.
 */
export class TransferPage {
  readonly sourceAccountInput: Locator;
  readonly targetAccountInput: Locator;
  readonly amountInput: Locator;
  readonly submitButton: Locator;
  readonly errorState: Locator;
  readonly successMessage: Locator;

  constructor(private readonly page: Page) {
    this.sourceAccountInput = page.getByTestId("source-account-input");
    this.targetAccountInput = page.getByTestId("target-account-input");
    this.amountInput = page.getByTestId("amount-input");
    this.submitButton = page.getByTestId("transfer-submit");
    this.errorState = page.getByTestId("error-state");
    this.successMessage = page.getByTestId("transfer-success");
  }

  async goto(): Promise<void> {
    await this.page.goto("/transfer");
  }

  async fillForm(input: TransferFormInput): Promise<void> {
    await this.sourceAccountInput.fill(input.sourceAccountId);
    await this.targetAccountInput.fill(input.targetAccountId);
    await this.amountInput.fill(input.amount);
  }

  async submit(): Promise<void> {
    await this.submitButton.click();
  }
}
