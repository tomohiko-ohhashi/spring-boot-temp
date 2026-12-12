import type { ReactNode } from "react";

const en = {
  title: "GraphQL sample",
  intro: (endpoint: ReactNode) => (
    <>
      The app itself uses the REST API. This page sends GraphQL to {endpoint}, which reads the same
      data: ask for exactly the fields you want, from several places, in one request.
    </>
  ),
  examples: "Examples",
  query: "Query",
  variables: "Variables (JSON)",
  run: "Run",
  ctrlEnter: "Ctrl + Enter also runs it.",
  schema: "Schema",
  response: "Response",
  stats: (millis: number, errors: number) =>
    `1 request · ${millis} ms` +
    (errors > 0 ? ` · ${errors} error${errors > 1 ? "s" : ""} (still 200)` : ""),
  empty: "Run a query to see the answer.",
  /** By example id (components/graphql/examples.ts). */
  example: {
    me: {
      label: "Me, my notes and my cart",
      rest: "REST needs 3 requests: GET /api/auth/me, GET /api/notes?size=3 and GET /api/cart.",
    },
    name: {
      label: "Only my name",
      rest: "REST: GET /api/auth/me returns every field of the user, whether you need it or not.",
    },
    products: { label: "Search products", rest: "REST: GET /api/products?q=bag." },
    create: {
      label: "Create a note",
      rest: "REST: POST /api/notes with the same JSON body. The validation rules are shared.",
    },
    error: {
      label: "A validation error",
      rest: "REST answers 400. GraphQL answers 200 and puts the problem in errors.",
    },
  } as Record<string, { label: string; rest: string }>,
};

const ja: typeof en = {
  title: "GraphQL のサンプル",
  intro: (endpoint: ReactNode) => (
    <>
      アプリ本体は REST API を使います。このページは {endpoint} に GraphQL
      を送り、同じデータを読みます。ほしい項目だけを、いくつもの場所から、1回のリクエストで聞けます。
    </>
  ),
  examples: "例",
  query: "クエリ",
  variables: "変数（JSON）",
  run: "実行",
  ctrlEnter: "Ctrl + Enter でも実行できます。",
  schema: "スキーマ",
  response: "レスポンス",
  stats: (millis: number, errors: number) =>
    `リクエスト1回・${millis} ms` + (errors > 0 ? `・エラー ${errors} 件（それでも 200）` : ""),
  empty: "クエリを実行すると、ここに答えが出ます。",
  example: {
    me: {
      label: "自分・メモ・カート",
      rest: "REST だと3回：GET /api/auth/me、GET /api/notes?size=3、GET /api/cart。",
    },
    name: {
      label: "名前だけ",
      rest: "REST：GET /api/auth/me は、要らなくてもユーザーの項目を全部返します。",
    },
    products: { label: "商品を検索", rest: "REST：GET /api/products?q=bag。" },
    create: {
      label: "メモを作る",
      rest: "REST：同じ JSON を POST /api/notes に送ります。入力チェックのルールは共通です。",
    },
    error: {
      label: "入力チェックのエラー",
      rest: "REST は 400 を返します。GraphQL は 200 を返し、問題を errors に入れます。",
    },
  },
};

const messages = { en, ja };

export default messages;
