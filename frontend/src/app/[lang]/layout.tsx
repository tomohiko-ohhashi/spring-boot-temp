import type { Metadata } from "next";
import { Geist, Geist_Mono } from "next/font/google";
import { Announcement } from "@/components/announcement";
import { locales } from "@/i18n/config";
import { I18nProvider } from "@/i18n/provider";
import { pageI18n } from "@/i18n/server";
import { Providers } from "./providers";
import "../globals.css";

// Self-hosted at build time by next/font: no request to Google from the browser.
const geistSans = Geist({ variable: "--font-sans", subsets: ["latin"] });
const geistMono = Geist_Mono({ variable: "--font-mono", subsets: ["latin"] });

/** Every page is prerendered once per language; src/proxy.ts picks one per visitor. */
export function generateStaticParams() {
  return locales.map((lang) => ({ lang }));
}

export async function generateMetadata({ params }: LayoutProps<"/[lang]">): Promise<Metadata> {
  const { m } = await pageI18n(params);
  return {
    title: { default: m.common.appName, template: `%s | ${m.common.appName}` },
    description: m.home.description,
  };
}

export default async function RootLayout({ children, params }: LayoutProps<"/[lang]">) {
  const { locale } = await pageI18n(params);
  return (
    <html
      lang={locale}
      className={`${geistSans.variable} ${geistMono.variable}`}
      suppressHydrationWarning
    >
      <body className="min-h-dvh bg-background text-foreground antialiased">
        <I18nProvider locale={locale}>
          <Providers>
            <Announcement />
            {children}
          </Providers>
        </I18nProvider>
      </body>
    </html>
  );
}
