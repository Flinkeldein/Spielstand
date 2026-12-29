package de.flinkeldein.spielzettel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StartGameTest {

    @Test
    fun `liest das Spiel aus eigenen Links`() {
        assertEquals("romme", StartGame.parse("spiel=romme"))
        assertEquals("rage", StartGame.parse("utm_source=webseite&spiel=Rage"))
    }

    @Test
    fun `Installation ueber die Play-Suche liefert kein Spiel`() {
        assertNull(StartGame.parse("utm_source=google-play&utm_medium=organic"))
        assertNull(StartGame.parse(""))
    }

    @Test
    fun `verwirft unbrauchbare Werte`() {
        assertNull(StartGame.parse("spiel="))
        assertNull(StartGame.parse("spiel=%ZZ"))
        assertNull(StartGame.parse("spiel=%3Cscript%3E"))
    }
}
