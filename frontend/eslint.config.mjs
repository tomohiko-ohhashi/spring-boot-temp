import { defineConfig, globalIgnores } from "eslint/config";
import nextVitals from "eslint-config-next/core-web-vitals";
import nextTs from "eslint-config-next/typescript";

const eslintConfig = defineConfig([
  ...nextVitals,
  ...nextTs,
  {
    // Pages live under app/[lang]/, but URLs have no language in them (src/proxy.ts adds it), so
    // links and navigation go through wrappers typed with the real URLs (src/lib/routes.ts).
    rules: {
      "no-restricted-imports": [
        "error",
        {
          paths: [
            { name: "next/link", message: "Use @/components/link (typed with the app's URLs)." },
            {
              name: "next/navigation",
              importNames: ["useRouter", "redirect"],
              message: "Use useAppRouter from @/lib/use-app-router.",
            },
          ],
        },
      ],
    },
  },
  {
    files: ["src/components/link.tsx", "src/lib/use-app-router.ts"],
    rules: { "no-restricted-imports": "off" },
  },
  // Override default ignores of eslint-config-next.
  globalIgnores([
    // Default ignores of eslint-config-next:
    ".next/**",
    "out/**",
    "build/**",
    "next-env.d.ts",
  ]),
]);

export default eslintConfig;
