import { check, fail } from "k6";
import exec from "k6/execution";
import { Counter, Rate, Trend } from "k6/metrics";
import type { Options } from "k6/options";
import { MEASURED_PHASE, WARMUP_PHASE, config } from "../src/config.ts";
import { ledger, parseJson } from "../src/ledger-client.ts";
import type { AccountPair, SetupData, TransferResponse } from "../src/types.ts";

/**
 * Load profile for `POST /transfers`, the only write path in the ledger that has to
 * hold an invariant under concurrency (double entry + non-negative balance).
 *
 * Two phases, because a cold JVM would otherwise decide the p95:
 *   - `warmup` — short, unmeasured, lets the JIT and the Hikari pool settle.
 *   - `steady` — the measured phase; every threshold is scoped to `{phase:steady}`.
 *
 * Each VU owns a private account pair, so this measures the service's throughput,
 * not lock contention on one row. Contention is covered separately, and
 * deterministically, by the Playwright concurrency specs in `/e2e`.
 */

const transferDuration = new Trend("transfer_duration", true);
const transferSuccess = new Rate("transfer_success");
const idempotencyReplayMismatch = new Counter("idempotency_replay_mismatch");
/** Counted separately so a failed run says *why* it failed without a log dive. */
const transferConflict = new Counter("transfer_conflict");

const phaseTag = { phase: MEASURED_PHASE } as const;

export const options: Options = {
  scenarios: {
    [WARMUP_PHASE]: {
      executor: "constant-vus",
      vus: config.warmupVus,
      duration: config.warmupDuration,
      tags: { phase: WARMUP_PHASE },
      exec: "runTransfers",
    },
    [MEASURED_PHASE]: {
      executor: "constant-vus",
      vus: config.vus,
      duration: config.duration,
      startTime: config.warmupDuration,
      tags: { phase: MEASURED_PHASE },
      exec: "runTransfers",
    },
  },
  thresholds: {
    // Server-side latency of the transfer call, warm-up excluded by the tag filter.
    [`transfer_duration{phase:${MEASURED_PHASE}}`]: [
      `p(95)<${config.p95Ms}`,
      `p(99)<${config.p99Ms}`,
    ],
    [`transfer_success{phase:${MEASURED_PHASE}}`]: [`rate>${1 - config.maxErrorRate}`],
    [`http_req_failed{phase:${MEASURED_PHASE}}`]: [`rate<${config.maxErrorRate}`],
    // An idempotent replay returning a different transfer is a correctness bug, not
    // a performance one — zero tolerance, and it aborts the run.
    idempotency_replay_mismatch: [{ threshold: "count==0", abortOnFail: true }],
  },
  summaryTrendStats: ["avg", "min", "med", "p(90)", "p(95)", "p(99)", "max"],
};

/** Seeds one funded pair per VU. Runs once, outside the measured window. */
export function setup(): SetupData {
  const pairs: AccountPair[] = [];
  const runId = `perf-${Date.now()}`;
  // One pair per *allocated* VU, warm-up included: k6 numbers VUs across the whole
  // test, so sizing this to the steady VU count alone makes the highest-numbered VUs
  // wrap onto a pair another VU is already using. That is not a hypothetical — the
  // first run of this script did exactly that and spent 16% of its iterations losing
  // optimistic-lock races (409) against itself.
  for (let i = 0; i < config.vus + config.warmupVus; i += 1) {
    const source = ledger.createAccount(`${runId}-source-${i}`, config.sourceBalance, { phase: "setup" });
    const target = ledger.createAccount(`${runId}-target-${i}`, 0, { phase: "setup" });
    pairs.push({ sourceId: source.id, targetId: target.id });
  }
  return { runId, pairs };
}

/** Last key this VU used, so the next iteration can replay it. */
let previousKey: string | null = null;

export function runTransfers(data: SetupData): void {
  const pair = data.pairs[(exec.vu.idInTest - 1) % data.pairs.length];
  if (pair === undefined) {
    fail("setup produced no account pairs");
  }

  // Keys are derived, not random: `runId` keeps them unique across runs against the
  // same database, and VU + iteration keep them unique within a run — no crypto and
  // no shared counter needed on the hot path.
  const replaying = previousKey !== null && exec.scenario.iterationInTest % config.replayEvery === 0;
  const idempotencyKey =
    replaying && previousKey !== null
      ? previousKey
      : `${data.runId}-vu${exec.vu.idInTest}-it${exec.scenario.iterationInTest}`;

  const response = ledger.transfer(
    pair.sourceId,
    pair.targetId,
    config.transferAmount,
    idempotencyKey,
    replaying ? { replay: "true" } : { replay: "false" },
  );

  transferDuration.add(response.timings.duration, { ...phaseTag, replay: String(replaying) });
  const created = check(response, { "transfer returns 201": (r) => r.status === 201 });
  transferSuccess.add(created);

  if (!created) {
    if (response.status === 409) {
      transferConflict.add(1);
    }
    previousKey = null;
    return;
  }

  const transfer = parseJson<TransferResponse>(response, "transfer");
  if (replaying) {
    // A replayed key must return the original transfer, not a second one.
    const same = check(transfer, {
      "replay returns the original transfer": (t) => t.idempotencyKey === idempotencyKey,
    });
    if (!same) {
      idempotencyReplayMismatch.add(1);
    }
  }
  previousKey = idempotencyKey;
}

/**
 * Value conservation is the invariant that actually matters here: whatever the load
 * did, no money may have been created or destroyed. Checked per pair after the run.
 */
export function teardown(data: SetupData): void {
  for (const pair of data.pairs) {
    const source = ledger.getAccount(pair.sourceId, { phase: "teardown" });
    const target = ledger.getAccount(pair.targetId, { phase: "teardown" });
    const total = source.balance + target.balance;
    if (total !== config.sourceBalance) {
      fail(
        `ledger lost or created value on pair ${pair.sourceId}/${pair.targetId}: ` +
          `expected ${config.sourceBalance}, found ${total}`,
      );
    }
  }
}

// k6 requires a default export; every scenario points at `runTransfers` explicitly,
// so this only runs if someone invokes the script without the scenario config.
export default function (data: SetupData): void {
  runTransfers(data);
}
