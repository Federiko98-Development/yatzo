// Removes the static splash once Compose has attached its canvas.
(() => {
    const app = document.getElementById("app");
    const ready = () => app.childElementCount > 0 || app.shadowRoot;
    const observer = new MutationObserver(check);
    const timer = setInterval(check, 200); // a shadow root does not trigger mutations
    function check() {
        if (!ready()) return;
        observer.disconnect();
        clearInterval(timer);
        document.getElementById("splash")?.remove();
    }
    observer.observe(app, { childList: true });
})();
