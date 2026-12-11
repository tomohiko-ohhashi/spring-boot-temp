// `npm run dev` and `npm run gen:api`, with the local ports from ../.env (see local-env.mjs).
import { spawn } from "node:child_process";
import { createRequire } from "node:module";
import { dirname, join } from "node:path";
import { backendUrl, frontendPort } from "./local-env.mjs";

const require = createRequire(import.meta.url);
const bin = (pkg, file) => join(dirname(require.resolve(`${pkg}/package.json`)), file);
const commands = {
  dev: [bin("next", "dist/bin/next"), "dev", "--port", frontendPort],
  "gen:api": [
    bin("openapi-typescript", "bin/cli.js"),
    `${backendUrl}/v3/api-docs`,
    "-o",
    "src/lib/api/schema.d.ts",
  ],
};

const args = commands[process.argv[2]];
if (!args) {
  console.error(`Usage: node scripts/run.mjs ${Object.keys(commands).join("|")}`);
  process.exit(1);
}
// src/proxy.ts forwards /api/* to BACKEND_URL.
const child = spawn(process.execPath, args, {
  stdio: "inherit",
  env: { ...process.env, BACKEND_URL: backendUrl },
});
child.on("exit", (code, signal) => process.exit(signal ? 1 : (code ?? 0)));
