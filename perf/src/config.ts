/**
 * Every knob is environment-driven so the same script runs unchanged locally,
 * in CI, and against a deployed environment: `k6 run -e VUS=20 ...`.
 */

function num(name: string, fallback: number): number {
  const raw = __ENV[name];
  if (raw === undefined || raw === "") {
    return fallback;
  }
  const parsed = Number(raw);
  if (!Number.isFinite(parsed)) {
    throw new Error(`environment variable ${name} must be a number, got "${raw}"`);
  }
  return parsed;
}

function str(name: string, fallback: string): string {
  const raw = __ENV[name];
  return raw === undefined || raw === "" ? fallback : raw;
}

export const config = {
  baseUrl: str("API_BASE_URL", "http://localhost:8080").replace(/\/$/, ""),

  /** Virtual users in the measured phase. Each one owns its own account pair. */
  vus: num("VUS", 10),
  /** Duration of the measured phase, as a k6 duration string. */
  duration: str("DURATION", "30s"),
  /** Short, unmeasured phase that lets the JVM JIT and the connection pool settle. */
  warmupVus: num("WARMUP_VUS", 2),
  warmupDuration: str("WARMUP_DURATION", "10s"),

  /** Funding per source account. Large enough that no VU can run dry mid-test. */
  sourceBalance: num("SOURCE_BALANCE", 1_000_000),
  /** Amount moved by each transfer. */
  transferAmount: num("TRANSFER_AMOUNT", 1),
  currency: str("CURRENCY", "USD"),

  /** Thresholds, overridable so a slower environment can loosen them explicitly. */
  p95Ms: num("P95_MS", 250),
  p99Ms: num("P99_MS", 500),
  maxErrorRate: num("MAX_ERROR_RATE", 0.01),

  /** One in N iterations replays the previous key to exercise the idempotency path. */
  replayEvery: num("REPLAY_EVERY", 10),
} as const;

/** Tag value used to separate warm-up traffic from the traffic thresholds apply to. */
export const MEASURED_PHASE = "steady";
export const WARMUP_PHASE = "warmup";
