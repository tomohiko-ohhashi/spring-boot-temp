import createClient, { type Middleware } from "openapi-fetch";
import { CSRF_HEADER, csrfToken, needsCsrf } from "./csrf";
import type { paths } from "./schema";

/** Adds the CSRF header to every state-changing request. */
const csrfMiddleware: Middleware = {
  async onRequest({ request }) {
    if (needsCsrf(request.method)) {
      const token = await csrfToken();
      if (token) request.headers.set(CSRF_HEADER, token);
    }
    return request;
  },
};

/**
 * Typed API client. Request and response types come from the backend's OpenAPI document
 * (`npm run gen:api`), so a renamed field in Java breaks the TypeScript build.
 */
export const api = createClient<paths>({ baseUrl: "", credentials: "same-origin" });
api.use(csrfMiddleware);
