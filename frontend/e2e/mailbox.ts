import { expect, type APIRequestContext } from "@playwright/test";

/** Mailpit's API (docker compose `mail`); MAIL_UI_PORT in ../.env moves it. */
const MAILPIT = process.env.MAILPIT_URL ?? `http://localhost:${process.env.MAIL_UI_PORT ?? "8025"}`;

/** The path and query of the link in the newest email to `address` (e.g. /verify-email?token=…). */
export async function linkInLatestEmail(request: APIRequestContext, address: string) {
  let id: string | undefined;
  await expect
    .poll(async () => {
      const search = await request.get(`${MAILPIT}/api/v1/search`, {
        params: { query: `to:"${address}"` },
      });
      id = (await search.json()).messages?.[0]?.ID;
      return id;
    })
    .toBeTruthy();
  const message = await (await request.get(`${MAILPIT}/api/v1/message/${id}`)).json();
  const link = String(message.Text).match(/https?:\/\/\S+\?token=[\w-]+/)?.[0];
  expect(link, "link in the email").toBeTruthy();
  const url = new URL(link!);
  return url.pathname + url.search;
}
