// Regenerates the committed OpenAPI description from a running backend and the
// TypeScript types the frontend and the test suite share with it.
//
//   node ../openapi/generate-types.mjs src/api/schema.d.ts
//
// Node rather than a shell one-liner so the same command works on Windows and on the
// Linux CI runner, and it lives here rather than twice over so /web and /e2e cannot
// drift apart in how they generate from the very spec that exists to stop them drifting.
//
// openapi-typescript is invoked through npx at a pinned version instead of being a
// devDependency of both packages: it is a build-time CLI, never imported, and its
// published peer range still says typescript@^5.x while this repo is on 6.x — adding it
// would force `--legacy-peer-deps` on every `npm ci` to install a constraint that does
// not actually apply.

import { spawnSync } from "node:child_process";
import { mkdirSync, writeFileSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const GENERATOR = "openapi-typescript@7.13.0";
const here = dirname(fileURLToPath(import.meta.url));
const specPath = resolve(here, "openapi.json");

const output = process.argv[2];
if (!output) {
  console.error("usage: node generate-types.mjs <output .d.ts path>");
  process.exit(1);
}

const baseUrl = process.env.API_BASE_URL ?? "http://localhost:8080";
const specUrl = `${baseUrl}/v3/api-docs`;

const response = await fetch(specUrl).catch((cause) => {
  console.error(`could not reach ${specUrl} — start the stack first (docker compose up -d --wait)`);
  console.error(String(cause));
  process.exit(1);
});
if (!response.ok) {
  console.error(`${specUrl} responded ${response.status}`);
  process.exit(1);
}

// Pretty-printed with a trailing newline so the committed spec produces a readable diff
// when the contract changes — the drift check in CI is only useful if its output is.
const spec = await response.json();
mkdirSync(dirname(specPath), { recursive: true });
writeFileSync(specPath, `${JSON.stringify(spec, null, 2)}\n`);
console.log(`spec  → ${specPath}`);

const generated = spawnSync("npx", ["--yes", GENERATOR, specPath, "-o", resolve(process.cwd(), output)], {
  stdio: "inherit",
  shell: true,
});
process.exit(generated.status ?? 1);
