// Keeps the app usable without a network after the first visit.
const CACHE = "yatzo";
const STATIC = [
    "/", "/webApp.js", "/passkeys.js", "/splash.js", "/offline.js",
    "/manifest.webmanifest", "/icon.svg", "/icon-192.png",
];
const HASHED = /\/[0-9a-f]{16,}\.\w+$/; // the content never changes
const LIVE = /^\/(api|ws|admin|healthz|\.well-known)(\/|$)/;
const SLOW_NETWORK = 4000;

self.addEventListener("install", () => self.skipWaiting());
self.addEventListener("activate", (event) => event.waitUntil(self.clients.claim()));

self.addEventListener("message", (event) => {
    if (event.data?.keep) event.waitUntil(keep(event.data.keep));
});

/** Stores the files of the running version, then drops those of older ones. */
async function keep(files) {
    const cache = await caches.open(CACHE);
    const wanted = [...new Set([...STATIC, ...files.filter((path) => !LIVE.test(path) && path !== "/sw.js")])];
    const missing = [];
    for (const path of wanted) {
        if (!(HASHED.test(path) && await cache.match(path))) missing.push(path);
    }
    await cache.addAll(missing);
    for (const request of await cache.keys()) {
        if (!wanted.includes(new URL(request.url).pathname)) await cache.delete(request);
    }
}

self.addEventListener("fetch", (event) => {
    const url = new URL(event.request.url);
    if (event.request.method !== "GET" || url.origin !== location.origin || LIVE.test(url.pathname)) return;
    const key = event.request.mode === "navigate" ? "/" : url.pathname;
    event.respondWith(HASHED.test(key) ? cacheFirst(key, event.request) : networkFirst(key, event.request));
});

async function cacheFirst(key, request) {
    return (await caches.match(key)) ?? fetch(request);
}

async function networkFirst(key, request) {
    const network = fetch(request);
    const cached = await caches.match(key);
    if (!cached) return network;
    const late = new Promise((resolve) => setTimeout(resolve, SLOW_NETWORK, cached));
    return Promise.race([network, late]).catch(() => cached);
}
