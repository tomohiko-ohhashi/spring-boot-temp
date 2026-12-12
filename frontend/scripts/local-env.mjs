// Reads the repository's .env (git-ignored, see ../.env.example) so the frontend scripts use the
// same local ports as Docker Compose and the backend. Missing file = the usual defaults.
import { existsSync } from "node:fs";
import { fileURLToPath } from "node:url";

const envFile = fileURLToPath(new URL("../../.env", import.meta.url));
if (existsSync(envFile)) {
  process.loadEnvFile(envFile);
}

export const frontendPort = process.env.FRONTEND_PORT ?? "3000";
export const backendUrl =
  process.env.BACKEND_URL ?? `http://localhost:${process.env.BACKEND_PORT ?? "8080"}`;
