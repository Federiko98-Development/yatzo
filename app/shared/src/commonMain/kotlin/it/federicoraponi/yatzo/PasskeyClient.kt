package it.federicoraponi.yatzo

/** Platform passkey prompt. Requests and responses are WebAuthn JSON. */
interface PasskeyClient {
    suspend fun create(optionsJson: String): String
    suspend fun get(optionsJson: String): String
}

class PasskeyException(message: String) : Exception(message) {
    /** This device already has a passkey of the account. Browsers and Android spell it differently. */
    val alreadyHere = "InvalidStateError" in message || "INVALID_STATE_ERROR" in message
}
