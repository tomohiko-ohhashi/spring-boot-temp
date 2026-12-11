/**
 * A short label such as "Chrome on Windows" for a User-Agent string. Good enough to tell your own
 * devices apart; not meant for analytics.
 */
export function describeUserAgent(userAgent: string | null | undefined): string {
  if (!userAgent) return "Unknown device";
  const browser =
    match(userAgent, [
      [/Edg\//, "Edge"],
      [/OPR\//, "Opera"],
      [/Firefox\//, "Firefox"],
      [/Chrome\//, "Chrome"],
      [/Safari\//, "Safari"],
    ]) ?? "Browser";
  const os = match(userAgent, [
    [/iPhone|iPad/, "iOS"],
    [/Android/, "Android"],
    [/Windows/, "Windows"],
    [/Mac OS X/, "macOS"],
    [/CrOS/, "ChromeOS"],
    [/Linux/, "Linux"],
  ]);
  return os ? `${browser} on ${os}` : browser;
}

function match(value: string, rules: [RegExp, string][]): string | undefined {
  return rules.find(([pattern]) => pattern.test(value))?.[1];
}
