const en = {
  description: "Spring Boot + Next.js application template",
  title1: "Spring Boot + Next.js",
  title2: "full-stack template",
  lead: "A production-shaped starting point: typed API from backend to frontend, real database migrations, authentication and infrastructure as code.",
  openApp: "Open the app",
  register: "Create an account",
  features: [
    {
      title: "Spring Boot 4.2 on Java 25",
      description: "Virtual threads, MyBatis, RFC 9457 problem details and OpenAPI out of the box.",
    },
    {
      title: "PostgreSQL 18 + Flyway",
      description: "Versioned SQL migrations, uuidv7() keys and Testcontainers-backed tests.",
    },
    {
      title: "Secure by default",
      description: "HttpOnly session cookies, CSRF protection, account lockout and strict headers.",
    },
    {
      title: "Ready to ship",
      description: "Docker Compose locally, GitHub Actions CI and Terraform for AWS ECS Fargate.",
    },
  ],
};

const ja: typeof en = {
  description: "Spring Boot + Next.js のアプリのテンプレート",
  title1: "Spring Boot + Next.js",
  title2: "フルスタックのテンプレート",
  lead: "本番を見すえた出発点。バックエンドからフロントまで型のつながった API、本物のマイグレーション、ログインのしくみ、コードで書いたインフラ。",
  openApp: "アプリを開く",
  register: "アカウントを作る",
  features: [
    {
      title: "Java 25 の Spring Boot 4.2",
      description: "仮想スレッド、MyBatis、RFC 9457 のエラー、OpenAPI が最初から。",
    },
    {
      title: "PostgreSQL 18 + Flyway",
      description: "版のついた SQL のマイグレーション、uuidv7() のキー、Testcontainers のテスト。",
    },
    {
      title: "はじめから安全に",
      description:
        "HttpOnly のセッション Cookie、CSRF 対策、ログインの締め出し、厳しめのヘッダー。",
    },
    {
      title: "すぐ出せる",
      description: "手元は Docker Compose、CI は GitHub Actions、AWS ECS Fargate は Terraform で。",
    },
  ],
};

const messages = { en, ja };

export default messages;
