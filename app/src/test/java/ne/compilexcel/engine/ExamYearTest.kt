package ne.compilexcel.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExamYearTest {
    @Test fun remplaceAnnee() {
        assertEquals("Candidats BEPC 2027", ExamYear.apply("Candidats BEPC 2026", 2027))
        assertEquals("BEPC_2027_CEG", ExamYear.apply("BEPC_2026_CEG", 2027))
    }
    @Test fun ajouteAnnee() = assertEquals("Compilation Candidats 2027", ExamYear.apply("Compilation Candidats", 2027))
    @Test fun sansReglage() = assertEquals("Candidats BEPC 2026", ExamYear.apply("Candidats BEPC 2026", null))
    @Test fun plusieursAnnees() = assertEquals("Session 2026-2027", ExamYear.apply("Session 2026-2027", 2027))
    @Test fun lecture() {
        assertEquals(2027, ExamYear.parse(" 2027 "))
        assertNull(ExamYear.parse("27"))
        assertNull(ExamYear.parse(""))
    }
}
