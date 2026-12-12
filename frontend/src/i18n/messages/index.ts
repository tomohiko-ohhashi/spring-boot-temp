import type { Locale } from "../config";
import account from "./account";
import admin from "./admin";
import auth from "./auth";
import graphql from "./graphql";
import common from "./common";
import home from "./home";
import legal from "./legal";
import notes from "./notes";
import notifications from "./notifications";
import shell from "./shell";
import shop from "./shop";
import validation from "./validation";

// Each area keeps English and Japanese side by side; Japanese is typed by the English, so a
// missing or misspelled key fails the typecheck. Add an area here when you add a file.
const areas = {
  account,
  admin,
  auth,
  common,
  graphql,
  home,
  legal,
  notes,
  notifications,
  shell,
  shop,
  validation,
};

type Areas = typeof areas;
export type Messages = { [K in keyof Areas]: Areas[K]["en"] };

function pick(locale: Locale): Messages {
  return Object.fromEntries(
    Object.entries(areas).map(([name, area]) => [name, area[locale]]),
  ) as Messages;
}

const dictionaries: Record<Locale, Messages> = { en: pick("en"), ja: pick("ja") };

/** All the text of the app in one language. */
export function getMessages(locale: Locale): Messages {
  return dictionaries[locale];
}
