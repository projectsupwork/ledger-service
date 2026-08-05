import { randomUUID } from "node:crypto";
import { expect, test } from "../../src/fixtures";

test("an account and transfer seeded through the API are visible on the detail page", async ({
  apiClient,
  seededAccountPair,
  accountDetailPage,
}) => {
  const [source, target] = seededAccountPair;
  const transfer = await apiClient.transfer(
    { sourceAccountId: source.id, targetAccountId: target.id, amount: 30 },
    randomUUID(),
  );

  await accountDetailPage.goto(target.id);

  await expect(accountDetailPage.balance).toContainText((target.balance + transfer.amount).toFixed(2));
  await expect(accountDetailPage.statementTable.getByText("CREDIT")).toBeVisible();
});
