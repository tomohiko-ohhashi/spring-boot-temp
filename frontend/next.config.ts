import type { NextConfig } from "next";

const isDev = process.env.NODE_ENV === "development";

// Strict CSP without nonces keeps pages statically prerendered (Cache Components / PPR).
// Next.js needs inline scripts for hydration, hence 'unsafe-inline' for script-src.
// See node_modules/next/dist/docs/app/guides/content-security-policy.md
const contentSecurityPolicy = [
  "default-src 'self'",
  `script-src 'self' 'unsafe-inline'${isDev ? " 'unsafe-eval'" : ""}`,
  "style-src 'self' 'unsafe-inline'",
  "img-src 'self' blob: data:",
  "font-src 'self'",
  "connect-src 'self'",
  "object-src 'none'",
  "base-uri 'self'",
  "form-action 'self'",
  "frame-ancestors 'none'",
].join("; ");

const securityHeaders = [
  { key: "Content-Security-Policy", value: contentSecurityPolicy },
  { key: "X-Content-Type-Options", value: "nosniff" },
  { key: "X-Frame-Options", value: "DENY" },
  { key: "Referrer-Policy", value: "strict-origin-when-cross-origin" },
  { key: "Permissions-Policy", value: "camera=(), microphone=(), geolocation=()" },
];

// The dev server only sends its scripts to localhost. 127.0.0.1 is allowed too: Chrome does not
// save passwords for http://localhost, but does for http://127.0.0.1. To open it from another
// device as well (a LAN or Tailscale address), list those hostnames in ../.env:
// ALLOWED_DEV_ORIGINS=100.64.0.1,my-pc
const allowedDevOrigins = [
  "127.0.0.1",
  ...(process.env.ALLOWED_DEV_ORIGINS ?? "")
    .split(",")
    .map((origin) => origin.trim())
    .filter(Boolean),
];

const nextConfig: NextConfig = {
  output: "standalone", // small Docker image (see Dockerfile)
  allowedDevOrigins,
  poweredByHeader: false,
  cacheComponents: true,
  partialPrefetching: true,
  reactCompiler: true,
  typedRoutes: true,
  experimental: {
    // src/proxy.ts forwards /api/* and Next.js buffers each request body up to this size; a larger
    // body would be cut off without an error. Keep it above the backend's limits (attachments:
    // app.attachments.max-size, 10MB by default), so the backend answers 413 with a clear message.
    // On AWS the load balancer sends /api/* straight to the backend, so this is for local use.
    proxyClientMaxBodySize: "50mb",
  },
  turbopack: {
    rules: {
      "*.css": {
        loaders: ["@tailwindcss/turbopack"],
      },
    },
  },
  async headers() {
    return [
      { source: "/:path*", headers: securityHeaders },
      // The Web Push service worker (public/sw.js): always fetch the newest one, and let it
      // run no code but its own. Later entries override the same header above.
      {
        source: "/sw.js",
        headers: [
          { key: "Content-Type", value: "application/javascript; charset=utf-8" },
          { key: "Cache-Control", value: "no-cache, no-store, must-revalidate" },
          { key: "Content-Security-Policy", value: "default-src 'self'; script-src 'self'" },
        ],
      },
    ];
  },
};

export default nextConfig;
