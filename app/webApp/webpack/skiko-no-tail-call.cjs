// Safari 27.2 turns 0 and 1 into NaN when a function called by Wasm passes them on to a float
// parameter of another Wasm function as a tail call. Every wrapper of Skiko is such a call, so on
// iPhones Compose drew nothing. A call inside `try` is never a tail call.
// Remove it when iOS 27.2 is no longer around: https://bugs.webkit.org/show_bug.cgi?id=329421
const WRAPPER = /\(\.\.\.a\) => (\((\w+) = loadedWasm\._\["\2"\]\)\(\.\.\.a\))/g;

module.exports = function (source) {
    const patched = source.replace(WRAPPER, "(...a) => { try { return $1; } catch (e) { throw e; } }");
    // Better no build than a blank page on iPhones.
    if (patched === source) throw new Error("Skiko has changed its wrappers: check if this loader is still needed");
    return patched;
};
