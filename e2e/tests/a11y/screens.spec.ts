import { randomUUID } from "node:crypto";
import { expect, test } from "../../src/fixtures";
import { scanForBlockingViolations } from "../../src/support/accessibility";

/**
 * Every screen is scanned in a populated state, never empty: an empty table or a
 * form that never rendered its error would pass trivially and prove nothing.
 */
test.describe("Accessibility", () => {
  test("accounts list has no serious or critical violations", async ({
    seededAccount,
    accountsListPage,
    page,
  }) => {
    await accountsListPage.goto();
    await expect(accountsListPage.accountRowLink(seededAccount.id)).toBeVisible();

    expect(await scanForBlockingViolations(page)).toHaveNoBlockingViolations();
  });

  test("account detail has no serious or critical violations", async ({
    apiClient,
    seededAccountPair,
    accountDetailPage,
    page,
  }) => {
    const [source, target] = seededAccountPair;
    await apiClient.transfer({ sourceAccountId: source.id, targetAccountId: target.id, amount: 25 }, randomUUID());

    await accountDetailPage.goto(source.id);
    await expect(accountDetailPage.statementTable).toBeVisible();

    expect(await scanForBlockingViolations(page)).toHaveNoBlockingViolations();
  });

  test("transfer form has no serious or critical violations", async ({ transferPage, page }) => {
    await transferPage.goto();
    await expect(transferPage.submitButton).toBeVisible();

    expect(await scanForBlockingViolations(page)).toHaveNoBlockingViolations();
  });

  test("transfer form error state has no serious or critical violations", async ({
    apiClient,
    seededAccount,
    transferPage,
    page,
  }) => {
    const otherCurrency = await apiClient.createAccount({
      ownerName: "A11y Currency Mismatch",
      currency: seededAccount.currency === "EUR" ? "USD" : "EUR",
      initialBalance: 0,
    });

    await transferPage.goto();
    await transferPage.fillForm({
      sourceAccountId: seededAccount.id,
      targetAccountId: otherCurrency.id,
      amount: "10",
    });
    await transferPage.submit();
    await expect(transferPage.errorState).toBeVisible();

    expect(await scanForBlockingViolations(page)).toHaveNoBlockingViolations();
  });
});
