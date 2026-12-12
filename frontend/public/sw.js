// Service worker for Web Push: shows the notifications the backend pushes (see the push package in
// the backend and src/lib/push.ts) and opens the app on a click. It caches nothing.
//
// The message is { title, body, url }, encrypted by the backend for this browser alone; the
// browser has already decrypted it when the push event arrives.

self.addEventListener("push", (event) => {
  let message = {};
  try {
    message = event.data ? event.data.json() : {};
  } catch {
    // Not JSON: show a generic notification rather than nothing.
  }
  const title =
    typeof message.title === "string" && message.title ? message.title : "New notification";
  event.waitUntil(
    self.registration.showNotification(title, {
      body: typeof message.body === "string" ? message.body : "",
      data: { url: insideTheApp(message.url) },
    }),
  );
});

self.addEventListener("notificationclick", (event) => {
  event.notification.close();
  const url = new URL(insideTheApp(event.notification.data?.url), self.location.origin).href;
  event.waitUntil(
    (async () => {
      // Reuse an open tab of the app if there is one.
      const tabs = await self.clients.matchAll({ type: "window", includeUncontrolled: true });
      for (const tab of tabs) {
        if (new URL(tab.url).origin === self.location.origin && "focus" in tab) {
          await tab.focus();
          return tab.navigate(url);
        }
      }
      return self.clients.openWindow(url);
    })(),
  );
});

/** Only paths of this app ("/notes"), never another site ("https://…", "//…", "/\\…"). */
function insideTheApp(url) {
  return typeof url === "string" && /^\/(?![/\\])/.test(url) ? url : "/notifications";
}
