"use client";

import { useCurrentUser } from "@/lib/queries";
import { AccountSettings } from "./account-settings";

/** The app shell shows the page once the user is known. */
export function AccountPage() {
  const { data: user } = useCurrentUser();
  return user ? <AccountSettings key={user.id} user={user} /> : null;
}
