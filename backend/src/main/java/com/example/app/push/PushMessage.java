package com.example.app.push;

/**
 * What the service worker shows (frontend/public/sw.js reads these fields). Sent encrypted, so only
 * the browser sees it.
 *
 * @param url a path inside the app to open when the notification is clicked
 */
public record PushMessage(String title, String body, String url) {

  /** Keeps a message well inside the 3993 bytes one push can carry. */
  public static PushMessage of(String title, String body, String url) {
    return new PushMessage(cut(title, 200), cut(body, 500), url.length() > 500 ? "/" : url);
  }

  private static String cut(String text, int max) {
    if (text.codePointCount(0, text.length()) <= max) {
      return text;
    }
    return text.substring(0, text.offsetByCodePoints(0, max - 1)) + "…";
  }
}
