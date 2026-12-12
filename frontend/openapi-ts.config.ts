import { defineConfig } from "@hey-api/openapi-ts";

// Generates Zod schemas (src/lib/api/zod.gen.ts) from the backend's OpenAPI document, so forms
// check the same rules as the Java annotations (@NotBlank, @Size, @Pattern ...) before sending.
// Run through `npm run gen:api`, which points OPENAPI_URL at the local backend.
export default defineConfig({
  input: process.env.OPENAPI_URL ?? "http://localhost:8080/v3/api-docs",
  output: { path: "src/lib/api", clean: false },
  plugins: ["zod"],
});
