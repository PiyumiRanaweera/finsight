// Lets the app open without a connection. Only the app's own code is stored:
// API responses hold financial data and are never cached.
const CACHE = "finsight-v2"; // raise this when the icons change: their file names stay the same

self.addEventListener("install", (event) => {
  event.waitUntil(caches.open(CACHE).then((c) => c.add("/")).then(() => self.skipWaiting()));
});

self.addEventListener("activate", (event) => {
  event.waitUntil(caches.keys()
    .then((keys) => Promise.all(keys.filter((k) => k !== CACHE).map((k) => caches.delete(k))))
    .then(() => self.clients.claim()));
});

async function store(key, response) {
  if (response.ok) await (await caches.open(CACHE)).put(key, response.clone());
  return response;
}

self.addEventListener("push", (event) => {
  const { title, body, link } = event.data.json();
  event.waitUntil(Promise.all([
    self.registration.showNotification(title, {
      body, icon: "/icons/icon-192.png", badge: "/icons/badge-96.png", data: { link },
    }),
    // An open app updates its bell
    self.clients.matchAll({ type: "window" }).then((all) => all.forEach((c) => c.postMessage("notification"))),
  ]));
});

self.addEventListener("notificationclick", (event) => {
  event.notification.close();
  const url = new URL(event.notification.data?.link ?? "/", location.origin).href;
  event.waitUntil(self.clients.matchAll({ type: "window" }).then(async ([open]) => {
    if (!open) return self.clients.openWindow(url);
    await open.focus();
    return open.navigate(url);
  }));
});

self.addEventListener("fetch", (event) => {
  const { request } = event;
  const url = new URL(request.url);
  if (request.method !== "GET" || url.origin !== location.origin || url.pathname.startsWith("/api/")) return;

  if (request.mode === "navigate") {
    // Newest page when online, the stored one otherwise
    event.respondWith(fetch(request).then((r) => store("/", r)).catch(() => caches.match("/")));
  } else if (/^\/(assets|icons)\//.test(url.pathname)) {
    // File names under /assets change with their content, so a stored copy is always right
    event.respondWith(caches.match(request).then((hit) => hit || fetch(request).then((r) => store(request, r))));
  }
});
