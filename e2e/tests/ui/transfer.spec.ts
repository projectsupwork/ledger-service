import { expect, test } from "../../src/fixtures";

test.describe("Transfer form", () => {
  test("transfers money between two seeded accounts and shows a success message", async ({
    seededAccountPair,
    transferPage,
  }) => {
    const [source, target] = seededAccountPair;
    await transferPage.goto();

    await transferPage.fillForm({
      sourceAccountId: source.id,
      targetAccountId: target.id,
      amount: "150",
    });
    await transferPage.submit();

    await expect(transferPage.successMessage).toContainText("150.00");
  });

  test("shows the API error when the currencies do not match", async ({ apiClient, seededAccount, transferPage }) => {
    const otherCurrencyAccount = await apiClient.createAccount({
      ownerName: "Different Currency Owner",
      currency: seededAccount.currency === "EUR" ? "USD" : "EUR",
      initialBalance: 100,
    });
    await transferPage.goto();

    await transferPage.fillForm({
      sourceAccountId: seededAccount.id,
      targetAccountId: otherCurrencyAccount.id,
      amount: "10",
    });
    await transferPage.submit();

    await expect(transferPage.errorState).toBeVisible();
  });
});
