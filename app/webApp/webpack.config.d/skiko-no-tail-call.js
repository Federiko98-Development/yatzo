// This file is copied into the build directory: look for the loader from there.
;(() => {
    const fs = require("fs");
    const path = require("path");
    const file = path.join("webApp", "webpack", "skiko-no-tail-call.cjs");
    let root = __dirname;
    while (!fs.existsSync(path.join(root, file))) {
        if (root === path.dirname(root)) throw new Error(`${file} not found`);
        root = path.dirname(root);
    }
    config.module.rules.push({ test: /[\\/]skiko\.mjs$/, use: [path.join(root, file)] });
})();
