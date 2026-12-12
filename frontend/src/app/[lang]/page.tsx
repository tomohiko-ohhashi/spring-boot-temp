import Link from "@/components/link";
import { DatabaseIcon, LockKeyholeIcon, RocketIcon, ServerIcon } from "lucide-react";
import { buttonVariants } from "@/components/ui/button";
import { Card, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { ThemeToggle } from "@/components/layout/theme-toggle";
import { pageI18n } from "@/i18n/server";

const icons = [ServerIcon, DatabaseIcon, LockKeyholeIcon, RocketIcon];

export default async function Home({ params }: PageProps<"/[lang]">) {
  const { m } = await pageI18n(params);
  return (
    <main className="relative mx-auto flex max-w-5xl flex-col gap-12 px-6 py-20">
      <div className="absolute top-6 right-6">
        <ThemeToggle />
      </div>
      <section className="flex flex-col items-start gap-6">
        <h1 className="text-4xl font-semibold tracking-tight sm:text-5xl">
          {m.home.title1}
          <br />
          <span className="text-muted-foreground">{m.home.title2}</span>
        </h1>
        <p className="max-w-2xl text-lg text-muted-foreground">{m.home.lead}</p>
        <div className="flex gap-3">
          <Link href="/notes" className={buttonVariants({ size: "lg" })}>
            {m.home.openApp}
          </Link>
          <Link href="/register" className={buttonVariants({ size: "lg", variant: "outline" })}>
            {m.home.register}
          </Link>
        </div>
      </section>

      <section className="grid gap-4 sm:grid-cols-2">
        {m.home.features.map(({ title, description }, i) => {
          const Icon = icons[i];
          return (
            <Card key={title}>
              <CardHeader>
                <Icon className="mb-2 size-5 text-muted-foreground" aria-hidden />
                <CardTitle>{title}</CardTitle>
                <CardDescription>{description}</CardDescription>
              </CardHeader>
            </Card>
          );
        })}
      </section>
    </main>
  );
}
