import type { Route } from "next";
import NextLink from "next/link";
import type { AnchorHTMLAttributes, Ref } from "react";
import type { AppHref } from "@/lib/routes";

type LinkProps = Omit<AnchorHTMLAttributes<HTMLAnchorElement>, "href"> & {
  href: AppHref;
  prefetch?: boolean | null;
  replace?: boolean;
  scroll?: boolean;
  ref?: Ref<HTMLAnchorElement>;
};

/**
 * next/link for the app's pages. Use this instead of next/link (ESLint says so): Next.js checks
 * hrefs against app/[lang]/..., while the browser's URLs have no language in them.
 */
export default function Link({ href, ...props }: LinkProps) {
  return <NextLink href={href as Route} {...props} />;
}
