// Registers the service worker, then tells it which files this page has used.
(async () => {
    if (!("serviceWorker" in navigator)) return;
    const loaded = new Promise((resolve) => {
        const timer = setInterval(() => {
            if (document.getElementById("splash")) return; // still starting
            clearInterval(timer);
            setTimeout(resolve, 2000);
        }, 500);
    });
    try {
        await navigator.serviceWorker.register("/sw.js");
        const registration = await navigator.serviceWorker.ready;
        await loaded;
        const files = performance.getEntriesByType("resource")
            .map((entry) => new URL(entry.name))
            .filter((url) => url.origin === location.origin)
            .map((url) => url.pathname);
        registration.active.postMessage({ keep: files });
    } catch (error) {
        console.warn("Offline mode is not available", error);
    }
})();
