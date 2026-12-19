package com.example.proyectoinvernadero
import org.junit.Test
import org.junit.Assert.*
class ProtocolTest {
    private val payload = "TEMP:25.4;HUM:58;VENT:1;BOMB:0;AUTO:1;TL:28;HL:30"
    @Test fun valid() { assertEquals(58, Protocol.parse(Protocol.encode(payload))?.humidity) }
    @Test fun corrupt() { assertNull(Protocol.parse(Protocol.encode(payload).replace("58", "59"))) }
    @Test fun range() { assertNull(Protocol.parse(Protocol.encode(payload.replace("58", "101")))) }
    @Test fun missing() { assertNull(Protocol.parse(Protocol.encode("TEMP:25.4"))) }
}
