package dev.vitreo.launcher.ui

import org.junit.Assert.*
import org.junit.Test

class SpaceRulesTest {
    @Test fun shapes() {
        fun trace(s:String)=s.fold(""){a,b->SpaceRules.add(a,b.digitToInt())}
        assertEquals("03678",trace("068"))
        assertEquals("6304258",trace("60428"))
        assertEquals("0367852",trace("0682"))
        assertEquals("048",trace("0084"))
        assertTrue(SpaceRules.valid("Pattern",trace("0682")))
        assertFalse(SpaceRules.valid("Pattern","0012"))
        assertFalse(SpaceRules.valid("PIN","0123"))
        assertFalse(SpaceRules.valid("PIN","12345a"))
        assertTrue(SpaceRules.valid("PIN","012345"))
        assertTrue(SpaceRules.valid("Password","my long phrase"))
        assertFalse(SpaceRules.valid("Password","        "))
    }
    @Test fun cooldown(){
        assertEquals(0L,SpaceRules.delayMs(4))
        assertEquals(30000L,SpaceRules.delayMs(5))
    }
    @Test fun verifier(){
        val salt=ByteArray(16){it.toByte()}
        val key=SpaceRules.derive("011022",salt)
        assertTrue(SpaceRules.matches("011022",salt,key))
        assertFalse(SpaceRules.matches("011023",salt,key))
        assertFalse(SpaceRules.matches("011022",ByteArray(16),key))
    }
}
