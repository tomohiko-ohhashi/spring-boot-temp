import type { Metadata } from "next";
import { Geist, Geist_Mono } from "next/font/google";
import { Announcement } from "@/components/announcement";
import { Providers } from "./providers";
import "./globals.css";

// Self-hosted at build time by next/font: no request to Google from the browser.
const geistSans = Geist({ variable: "--font-sans", subsets: ["latin"] });
const geistMono = Geist_Mono({ variable: "--font-mono", subsets: ["latin"] });

export const metadata: Metadata = {
  title: { default: "App", template: "%s | App" },
  description: "Spring Boot + Next.js application template",
};

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html
      lang="en"
      className={`${geistSans.variable} ${geistMono.variable}`}
      suppressHydrationWarning
    >
      <body className="min-h-dvh bg-background text-foreground antialiased">
        <Providers>
          <Announcement />
          {children}
        </Providers>
      </body>
    </html>
  );
}
