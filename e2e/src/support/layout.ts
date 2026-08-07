import type { Page } from "@playwright/test";

export interface HorizontalOverflow {
  /** How wide the document actually is, including anything spilling past the viewport. */
  readonly scrollWidth: number;
  /** How wide the viewport is. */
  readonly clientWidth: number;
  /** Test ids (or tag names) of the elements sticking out, to name the culprit in the failure. */
  readonly offenders: readonly string[];
}

/**
 * Measures whether the page is wider than the viewport — the failure mode that makes a
 * layout unusable on a phone, and the one a locator-based assertion cannot see: every
 * element is still present and visible, just pushed off to the side behind a sideways
 * scroll nobody expects.
 */
export async function measureHorizontalOverflow(page: Page): Promise<HorizontalOverflow> {
  return page.evaluate(() => {
    const root = document.documentElement;
    const limit = root.clientWidth;
    const offenders = [...document.body.querySelectorAll<HTMLElement>("*")]
      .filter((element) => element.getBoundingClientRect().right > limit + 1)
      .map((element) => element.dataset["testid"] ?? element.tagName.toLowerCase())
      .slice(0, 5);

    return { scrollWidth: root.scrollWidth, clientWidth: limit, offenders };
  });
}
