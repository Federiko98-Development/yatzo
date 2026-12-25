package it.federicoraponi.yatzo

import kotlin.test.Test
import kotlin.test.assertEquals

class WebSocketUrlTest {
    @Test
    fun keepsTransportSecurity() {
        assertEquals("wss://yatzo.example/ws", webSocketUrl("https://yatzo.example", "/ws"))
        assertEquals("ws://localhost:8080/ws", webSocketUrl("http://localhost:8080", "/ws"))
    }
}
