import { expect, test } from "../../src/fixtures";
import { buildCreateAccountRequest } from "../../src/support/builders";

test.describe("Accounts list", () => {
  test("lists a seeded account with its balance", async ({ apiClient, accountsListPage }) => {
    const account = await apiClient.createAccount(buildCreateAccountRequest());
    await accountsListPage.goto();

    await expect(accountsListPage.accountRowLink(account.id)).toBeVisible();
    await expect(accountsListPage.balanceCell(account.id)).toHaveText(account.balance.toFixed(2));
  });

  // The owner name comes from the builder rather than being written in: a fixed name
  // matches every account a previous run left behind, and the assertion then fails on
  // strict mode instead of on the thing it means to check.
  test("creates an account through the form and lists it", async ({ accountsListPage }) => {
    const { ownerName } = buildCreateAccountRequest();
    await accountsListPage.goto();

    await accountsListPage.fillCreateAccountForm({ ownerName, currency: "USD", initialBalance: "1000" });
    await accountsListPage.submitCreateAccountForm();

    await expect(accountsListPage.accountsTable.getByText(ownerName)).toBeVisible();
  });

  test("navigates to the account detail page from the list", async ({ apiClient, accountsListPage, page }) => {
    const account = await apiClient.createAccount(buildCreateAccountRequest());
    await accountsListPage.goto();

    await accountsListPage.openAccount(account.id);

    await expect(page).toHaveURL(`/accounts/${account.id}`);
  });
});
