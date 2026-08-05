import { expect, test } from "../../src/fixtures";
import { buildCreateAccountRequest } from "../../src/support/builders";

test.describe("Accounts list", () => {
  test("lists a seeded account with its balance", async ({ apiClient, accountsListPage }) => {
    const account = await apiClient.createAccount(buildCreateAccountRequest());
    await accountsListPage.goto();

    await expect(accountsListPage.accountRowLink(account.id)).toBeVisible();
    await expect(accountsListPage.balanceCell(account.id)).toHaveText(account.balance.toFixed(2));
  });

  test("creates an account through the form and lists it", async ({ accountsListPage }) => {
    await accountsListPage.goto();

    await accountsListPage.fillCreateAccountForm({
      ownerName: "Grace Hopper",
      currency: "USD",
      initialBalance: "1000",
    });
    await accountsListPage.submitCreateAccountForm();

    await expect(accountsListPage.accountsTable.getByText("Grace Hopper")).toBeVisible();
  });

  test("navigates to the account detail page from the list", async ({ apiClient, accountsListPage, page }) => {
    const account = await apiClient.createAccount(buildCreateAccountRequest());
    await accountsListPage.goto();

    await accountsListPage.openAccount(account.id);

    await expect(page).toHaveURL(`/accounts/${account.id}`);
  });
});
