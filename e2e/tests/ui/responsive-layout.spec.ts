import { randomUUID } from "node:crypto";
import { expect, test } from "../../src/fixtures";
import { measureHorizontalOverflow } from "../../src/support/layout";

/**
 * Runs in both the desktop and the mobile projects, but it exists for the phone: the
 * functional specs pass on a 393px viewport whether or not the layout survives it,
 * because a locator can be visible and still sit off the side of a screen behind a
 * sideways scroll. This is the assertion that would actually notice.
 *
 * Every screen is checked with content, not empty — a table overflows because of its
 * widest row, and an empty one has none.
 */
test.describe("Responsive layout", () => {
  test("no screen scrolls sideways at the viewport it is opened in", async ({
    apiClient,
    seededAccountPair,
    accountsListPage,
    accountDetailPage,
    page,
  }) => {
    const [source, target] = seededAccountPair;
    await apiClient.transfer({ sourceAccountId: source.id, targetAccountId: target.id, amount: 123.45 }, randomUUID());

    const screens: readonly [string, () => Promise<unknown>][] = [
      ["accounts list", () => accountsListPage.goto()],
      ["account detail with a statement", () => accountDetailPage.goto(source.id)],
      ["transfer form", () => page.goto("/transfer")],
    ];

    for (const [name, open] of screens) {
      await open();
      await expect(page.getByRole("heading").first()).toBeVisible();

      const overflow = await measureHorizontalOverflow(page);
      expect(
        overflow.scrollWidth,
        `${name} is ${overflow.scrollWidth - overflow.clientWidth}px wider than its ${overflow.clientWidth}px viewport; ` +
          `widest offenders: ${overflow.offenders.join(", ") || "none identified"}`,
      ).toBeLessThanOrEqual(overflow.clientWidth);
    }
  });
});
