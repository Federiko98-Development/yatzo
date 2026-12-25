// Bridges WebAuthn to Kotlin with plain strings and callbacks.
window.yatzoPasskeys = (() => {
    async function run(ceremony, ok, error) {
        try {
            if (!window.PublicKeyCredential?.parseCreationOptionsFromJSON) {
                throw new Error("Questo browser non supporta le passkey");
            }
            const credential = await ceremony();
            ok(JSON.stringify(credential.toJSON()));
        } catch (e) {
            error(`${e.name}: ${e.message}`);
        }
    }
    return {
        create: (options, ok, error) => {
            run(() => navigator.credentials.create({
                publicKey: PublicKeyCredential.parseCreationOptionsFromJSON(JSON.parse(options)),
            }), ok, error);
        },
        get: (options, ok, error) => {
            run(() => navigator.credentials.get({
                publicKey: PublicKeyCredential.parseRequestOptionsFromJSON(JSON.parse(options)),
            }), ok, error);
        },
    };
})();
