// `npm run dev` and `npm run gen:api`, with the local ports from ../.env (see local-env.mjs).
import { spawn } from "node:child_process";
import { createRequire } from "node:module";
import { dirname, join } from "node:path";
import { backendUrl, frontendPort } from "./local-env.mjs";

const require = createRequire(import.meta.url);
const bin = (pkg, file) => join(dirname(require.resolve(`${pkg}/package.json`)), file);
const openApiUrl = `${backendUrl}/v3/api-docs`;
// Each command is a list of steps, run one after another.
const commands = {
  dev: [[bin("next", "dist/bin/next"), "dev", "--port", frontendPort]],
  "gen:api": [
    // Types for openapi-fetch.
    [bin("openapi-typescript", "bin/cli.js"), openApiUrl, "-o", "src/lib/api/schema.d.ts"],
    // Zod schemas for form validation (see openapi-ts.config.ts).
    [bin("@hey-api/openapi-ts", "bin/run.js")],
  ],
};

const steps = commands[process.argv[2]];
if (!steps) {
  console.error(`Usage: node scripts/run.mjs ${Object.keys(commands).join("|")}`);
  process.exit(1);
}
// src/proxy.ts forwards /api/* to BACKEND_URL.
const env = { ...process.env, BACKEND_URL: backendUrl, OPENAPI_URL: openApiUrl };
for (const args of steps) {
  const code = await new Promise((resolve) => {
    const child = spawn(process.execPath, args, { stdio: "inherit", env });
    child.on("exit", (exit, signal) => resolve(signal ? 1 : (exit ?? 0)));
  });
  if (code !== 0) process.exit(code);
}
