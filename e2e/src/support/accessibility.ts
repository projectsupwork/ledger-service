import AxeBuilder from "@axe-core/playwright";
import type { Page } from "@playwright/test";
import type { Result as AxeViolation } from "axe-core";

/**
 * Impact levels that fail the build. Minor and moderate findings are still
 * reported in the scan output but do not break CI — they are usually advisory
 * (e.g. colour-contrast hints on non-text decoration) and would otherwise make
 * the suite noisy enough that people start ignoring it.
 */
const BLOCKING_IMPACTS: ReadonlySet<string> = new Set(["serious", "critical"]);

/** WCAG 2.0/2.1 levels A and AA — the tier that is normally contractually required. */
const WCAG_TAGS = ["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"];

/**
 * Runs axe against the current page and returns only the violations that should
 * fail the build. Callers assert with `expect(...).toHaveNoBlockingViolations()`.
 */
export async function scanForBlockingViolations(page: Page): Promise<readonly AxeViolation[]> {
  const results = await new AxeBuilder({ page }).withTags(WCAG_TAGS).analyze();
  return results.violations.filter((violation) => BLOCKING_IMPACTS.has(violation.impact ?? ""));
}

/** Renders violations as an actionable report: what broke, where, and how to fix it. */
export function formatViolations(violations: readonly AxeViolation[]): string {
  return violations
    .map((violation) => {
      const targets = violation.nodes.map((node) => `      - ${node.target.join(" ")}`).join("\n");
      return [
        `  [${violation.impact}] ${violation.id}: ${violation.help}`,
        `    ${violation.helpUrl}`,
        targets,
      ].join("\n");
    })
    .join("\n\n");
}
