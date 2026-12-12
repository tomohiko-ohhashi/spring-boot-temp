/**
 * Splits text into parts, marking where the search appears (case-insensitively), so a list can
 * show why a result matched. A result found only through a similar word (a typo) has no mark.
 */
export function highlight(text: string, query: string): { text: string; match: boolean }[] {
  const needle = query.trim().toLocaleLowerCase();
  if (!needle) return [{ text, match: false }];
  const haystack = text.toLocaleLowerCase();
  const parts: { text: string; match: boolean }[] = [];
  let start = 0;
  // toLocaleLowerCase keeps the length for the scripts used here, so positions line up.
  for (let at = haystack.indexOf(needle); at >= 0; at = haystack.indexOf(needle, start)) {
    if (at > start) parts.push({ text: text.slice(start, at), match: false });
    parts.push({ text: text.slice(at, at + needle.length), match: true });
    start = at + needle.length;
  }
  if (start < text.length || parts.length === 0) {
    parts.push({ text: text.slice(start), match: false });
  }
  return parts;
}
