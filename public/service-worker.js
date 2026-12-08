const CACHE_NAME = "nextbell-shell-v2";
const APP_SCOPE = self.registration.scope;
const INDEX_URL = new URL("index.html", APP_SCOPE).toString();

self.addEventListener("install", (event) => {
  event.waitUntil((async () => {
    const cache = await caches.open(CACHE_NAME);
    const pageResponse = await fetch(INDEX_URL, { cache: "reload" });
    if (!pageResponse.ok) throw new Error("Could not cache the NextBell app shell.");
    const pageText = await pageResponse.clone().text();
    await cache.put(APP_SCOPE, pageResponse.clone());
    await cache.put(INDEX_URL, pageResponse.clone());

    // Vite emits hashed JS/CSS assets into the static app shell. Precache those
    // at install time so the very first successful visit is enough for offline use.
    const assets = new Set();
    const assetPattern = /(?:src|href)=["']([^"']+)["']/g;
    let match;
    while ((match = assetPattern.exec(pageText)) !== null) {
      try {
        const assetUrl = new URL(match[1], APP_SCOPE);
        if (assetUrl.origin === self.location.origin) assets.add(assetUrl.toString());
      } catch (_) {
        // Ignore invalid or non-URL attributes.
      }
    }
    await Promise.all(Array.from(assets).map(async (assetUrl) => {
      try {
        const response = await fetch(assetUrl, { cache: "reload" });
        if (response.ok && response.type === "basic") {
          await cache.put(assetUrl, response);
        }
      } catch (_) {
        // A non-essential local asset must not block the offline app install.
      }
    }));
    await self.skipWaiting();
  })());
});

self.addEventListener("activate", (event) => {
  event.waitUntil(
    caches.keys()
      .then((keys) => Promise.all(
        keys.filter((key) => key.startsWith("nextbell-shell-") && key !== CACHE_NAME)
          .map((key) => caches.delete(key))
      ))
      .then(() => self.clients.claim())
  );
});

self.addEventListener("fetch", (event) => {
  const request = event.request;
  if (request.method !== "GET") return;

  const url = new URL(request.url);
  if (url.origin !== self.location.origin) return;

  if (request.mode === "navigate") {
    event.respondWith(
      fetch(request)
        .then(async (response) => {
          if (response && response.ok) {
            const copy = response.clone();
            const cache = await caches.open(CACHE_NAME);
            await cache.put(request, copy);
          }
          return response;
        })
        .catch(async () => {
          return (await caches.match(request)) || (await caches.match(INDEX_URL));
        })
    );
    return;
  }

  event.respondWith(
    caches.match(request).then((cached) => {
      if (cached) return cached;
      return fetch(request).then(async (response) => {
        if (response && response.ok && response.type === "basic") {
          const copy = response.clone();
          const cache = await caches.open(CACHE_NAME);
          await cache.put(request, copy);
        }
        return response;
      });
    })
  );
});
