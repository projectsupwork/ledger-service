import { randomUUID } from "node:crypto";
import { expect, test } from "../../src/fixtures";

test.describe("Account detail", () => {
  test("shows the balance and statement entries produced by a transfer", async ({
    apiClient,
    seededAccountPair,
    accountDetailPage,
  }) => {
    const [source, target] = seededAccountPair;
    await apiClient.transfer({ sourceAccountId: source.id, targetAccountId: target.id, amount: 100 }, randomUUID());

    await accountDetailPage.goto(source.id);

    await expect(accountDetailPage.balance).toContainText((source.balance - 100).toFixed(2));
    await expect(accountDetailPage.statementTable).toBeVisible();
    await expect(accountDetailPage.statementTable.getByText("DEBIT")).toBeVisible();
  });

  test("shows an empty statement for a freshly seeded account", async ({ seededAccount, accountDetailPage }) => {
    await accountDetailPage.goto(seededAccount.id);

    await expect(accountDetailPage.emptyState).toBeVisible();
  });

  test("paginates the statement across multiple pages", async ({ apiClient, accountDetailPage }) => {
    const source = await apiClient.createAccount({ ownerName: "Paginated Payer", currency: "USD", initialBalance: 1000 });
    const target = await apiClient.createAccount({ ownerName: "Paginated Payee", currency: "USD", initialBalance: 0 });

    // 11 transfers => 11 debit entries on the source statement, more than the page size of 10.
    for (let i = 0; i < 11; i += 1) {
      await apiClient.transfer({ sourceAccountId: source.id, targetAccountId: target.id, amount: 1 }, randomUUID());
    }

    await accountDetailPage.goto(source.id);

    await expect(accountDetailPage.pageIndicator).toHaveText(/Page 1 of 2/);
    await expect(accountDetailPage.nextPageButton).toBeEnabled();
    await expect(accountDetailPage.prevPageButton).toBeDisabled();

    await accountDetailPage.goToNextStatementPage();

    await expect(accountDetailPage.pageIndicator).toHaveText(/Page 2 of 2/);
    await expect(accountDetailPage.nextPageButton).toBeDisabled();
  });
});
