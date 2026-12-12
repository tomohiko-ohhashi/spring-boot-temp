/** The few words of the label, from the messages (m.account.devices). */
export type UserAgentWords = {
  unknownDevice: string;
  browser: string;
  on: (browser: string, os: string) => string;
};

const english: UserAgentWords = {
  unknownDevice: "Unknown device",
  browser: "Browser",
  on: (browser, os) => `${browser} on ${os}`,
};

/**
 * A short label such as "Chrome on Windows" for a User-Agent string. Good enough to tell your own
 * devices apart; not meant for analytics.
 */
export function describeUserAgent(
  userAgent: string | null | undefined,
  words: UserAgentWords = english,
): string {
  if (!userAgent) return words.unknownDevice;
  const browser =
    match(userAgent, [
      [/Edg\//, "Edge"],
      [/OPR\//, "Opera"],
      [/Firefox\//, "Firefox"],
      [/Chrome\//, "Chrome"],
      [/Safari\//, "Safari"],
    ]) ?? words.browser;
  const os = match(userAgent, [
    [/iPhone|iPad/, "iOS"],
    [/Android/, "Android"],
    [/Windows/, "Windows"],
    [/Mac OS X/, "macOS"],
    [/CrOS/, "ChromeOS"],
    [/Linux/, "Linux"],
  ]);
  return os ? words.on(browser, os) : browser;
}

function match(value: string, rules: [RegExp, string][]): string | undefined {
  return rules.find(([pattern]) => pattern.test(value))?.[1];
}
