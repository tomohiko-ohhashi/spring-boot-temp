"use client";

import { useSearchParams } from "next/navigation";
import { useEffect, useState } from "react";

/**
 * Reads `?token=` from a link sent by email, then removes it from the address bar so it does not
 * stay in the browser history or get copied along with the URL.
 */
export function useLinkToken(): string | null {
  const params = useSearchParams();
  const [token] = useState(() => params.get("token"));
  useEffect(() => {
    if (token) window.history.replaceState(null, "", window.location.pathname);
  }, [token]);
  return token;
}
