import Link from "next/link";
import { DatabaseIcon, LockKeyholeIcon, RocketIcon, ServerIcon } from "lucide-react";
import { buttonVariants } from "@/components/ui/button";
import { Card, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { ThemeToggle } from "@/components/layout/theme-toggle";

const features = [
  {
    icon: ServerIcon,
    title: "Spring Boot 4.2 on Java 25",
    description: "Virtual threads, MyBatis, RFC 9457 problem details and OpenAPI out of the box.",
  },
  {
    icon: DatabaseIcon,
    title: "PostgreSQL 18 + Flyway",
    description: "Versioned SQL migrations, uuidv7() keys and Testcontainers-backed tests.",
  },
  {
    icon: LockKeyholeIcon,
    title: "Secure by default",
    description: "HttpOnly session cookies, CSRF protection, account lockout and strict headers.",
  },
  {
    icon: RocketIcon,
    title: "Ready to ship",
    description: "Docker Compose locally, GitHub Actions CI and Terraform for AWS ECS Fargate.",
  },
];

export default function Home() {
  return (
    <main className="relative mx-auto flex max-w-5xl flex-col gap-12 px-6 py-20">
      <div className="absolute top-6 right-6">
        <ThemeToggle />
      </div>
      <section className="flex flex-col items-start gap-6">
        <h1 className="text-4xl font-semibold tracking-tight sm:text-5xl">
          Spring Boot + Next.js
          <br />
          <span className="text-muted-foreground">full-stack template</span>
        </h1>
        <p className="max-w-2xl text-lg text-muted-foreground">
          A production-shaped starting point: typed API from backend to frontend, real database
          migrations, authentication and infrastructure as code.
        </p>
        <div className="flex gap-3">
          <Link href="/notes" className={buttonVariants({ size: "lg" })}>
            Open the app
          </Link>
          <Link href="/register" className={buttonVariants({ size: "lg", variant: "outline" })}>
            Create an account
          </Link>
        </div>
      </section>

      <section className="grid gap-4 sm:grid-cols-2">
        {features.map(({ icon: Icon, title, description }) => (
          <Card key={title}>
            <CardHeader>
              <Icon className="mb-2 size-5 text-muted-foreground" aria-hidden />
              <CardTitle>{title}</CardTitle>
              <CardDescription>{description}</CardDescription>
            </CardHeader>
          </Card>
        ))}
      </section>
    </main>
  );
}
