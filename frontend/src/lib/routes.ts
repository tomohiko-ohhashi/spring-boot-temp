import type { AppRoutes } from "../../.next/types/routes";

// Every page lives under app/[lang]/, but src/proxy.ts adds the language from a cookie, so URLs
// never show it. These types are the app's real URLs: Next.js's generated route list (written by
// `next typegen`, which `npm run typecheck` and `next dev` run) without the [lang] segment, with
// [param] segments as any text. The catch-all [...missing] (the not-found page) is left out:
// it would let any path through. Link (components/link.tsx) and useAppRouter only take these.

type WithoutLang<R> = R extends "/[lang]" ? "/" : R extends `/[lang]${infer Rest}` ? Rest : never;

type FillParams<R> = R extends `${infer Head}[${string}]${infer Tail}`
  ? `${Head}${string}${FillParams<Tail>}`
  : R;

/** A page of the app, e.g. "/notes" or `/admin/users/${id}`. */
export type AppPath = FillParams<WithoutLang<Exclude<AppRoutes, "/[lang]/[...missing]">>>;

/** A page of the app, optionally with a query or a fragment. */
export type AppHref = AppPath | `${AppPath}?${string}` | `${AppPath}#${string}`;
