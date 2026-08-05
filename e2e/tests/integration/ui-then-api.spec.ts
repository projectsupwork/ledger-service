import { expect, test } from "../../src/fixtures";

test("a transfer made through the UI is verified through the API", async ({ seededAccountPair, transferPage, apiClient }) => {
  const [source, target] = seededAccountPair;

  await transferPage.goto();
  await transferPage.fillForm({
    sourceAccountId: source.id,
    targetAccountId: target.id,
    amount: "42",
  });
  await transferPage.submit();
  await expect(transferPage.successMessage).toBeVisible();

  const updatedSource = await apiClient.getAccount(source.id);
  const updatedTarget = await apiClient.getAccount(target.id);
  expect(updatedSource).toHaveBalance(source.balance - 42);
  expect(updatedTarget).toHaveBalance(target.balance + 42);

  const statement = await apiClient.getStatement(source.id);
  expect(statement.content).toHaveLength(1);
  expect(statement.content[0]?.direction).toBe("DEBIT");
});
