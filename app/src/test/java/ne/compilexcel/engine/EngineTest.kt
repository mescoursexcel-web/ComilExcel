package ne.compilexcel.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Tests du moteur (cahier des charges §18). Lancer : ./gradlew test */
class EngineTest {

    @Test fun nompropre() {
        assertEquals("Rabiou Adamou", TypeConverter.properName("rabiou adamou"))
        assertEquals("Collège Moderne de Niamey", TypeConverter.properName("collège moderne de niamey"))
        assertEquals("Jean-Pierre", TypeConverter.properName("jean-pierre"))
        assertEquals("Lycée d'Excellence", TypeConverter.properName("  lycée   d'excellence "))
    }

    @Test fun dates() {
        val col = ColumnDef("Date", ColumnType.DATE)
        for (s in listOf("2026-11-29", "29-11-2026", "29/11/2026", "29 novembre 2026"))
            assertEquals(s, "29/11/2026", TypeConverter.convert(RawValue.Text(s), col).value.display())
        assertEquals(AnomalyKind.DATE_INVALIDE, TypeConverter.convert(RawValue.Text("31/02/2020"), col).kind)
        assertEquals(DateOrder.MONTH_FIRST, TypeConverter.detectDateOrder(listOf(RawValue.Text("12/25/2015"))).order)
        assertTrue(!TypeConverter.detectDateOrder(listOf(RawValue.Text("05/06/2010"))).certain)
    }

    @Test fun zerosInitiaux() {
        assertEquals("00123", TypeConverter.convert(RawValue.Text("00123"), ColumnDef("M", ColumnType.MATRICULE)).value.display())
        assertEquals("090123456", TypeConverter.convert(RawValue.Text("090 12 34 56"), ColumnDef("T", ColumnType.TELEPHONE)).value.display())
    }

    @Test fun correspondancesEtCompilation() {
        val template = listOf(
            ColumnDef("Nom établissement", ColumnType.NOMPROPRE, required = true, duplicateKey = true),
            ColumnDef("Effectif", ColumnType.ENTIER),
            ColumnDef("Date de création", ColumnType.DATE),
        )
        val t1 = SourceTable("F", 1, listOf("Date de création", "Établissement", "Nombre d'élèves"), listOf(
            SourceRow(2, listOf(RawValue.Text("01/10/1998"), RawValue.Text("collège de say"), RawValue.Number(450.0))),
            SourceRow(3, listOf(RawValue.Empty, RawValue.Empty, RawValue.Empty)),
            SourceRow(4, listOf(RawValue.Text("2001-03-15"), RawValue.Text("COLLÈGE DE SAY"), RawValue.Text("12"))),
        ))
        val a = Compiler.analyse(template, SourceInput(1, "f.xlsx", t1), emptyMap())
        assertEquals(1, a.match.matches[0].sourceIndex)
        assertEquals(2, a.match.matches[1].sourceIndex)
        assertTrue(a.match.needsConfirmation) // « Établissement » ≈ « Nom établissement » : à confirmer
        val withMemory = Compiler.analyse(template, SourceInput(1, "f.xlsx", t1), mapOf(ColumnMatcher.normalize("Établissement") to "Nom établissement", ColumnMatcher.normalize("Nombre d'élèves") to "Effectif"))
        assertTrue(!withMemory.match.needsConfirmation)
        val out = Compiler.compile(template, listOf(Compiler.defaultPlan(a)))
        assertEquals(2, out.rows.size)
        assertEquals(1, out.emptyRowsRemoved)
        assertEquals(1, out.duplicateCount)
        val f = File.createTempFile("compil", ".xlsx")
        f.outputStream().use { XlsxWriter.write(listOf(out.toSheet()), it) }
        val back = Compiler.readTable(f)
        assertEquals(template.map { it.name }, back.headers)
        assertTrue(back.rows[0].cells[2] is RawValue.DateValue)
        f.delete()
    }

    @Test fun equivalencesEtMatricules() {
        val mat = ColumnDef("Matières", ColumnType.LISTE, listValues = listOf("Mathématiques = Maths, Math", "Histoire-Géographie = HG, H-G", "Français"))
        assertEquals("Mathématiques", TypeConverter.convert(RawValue.Text("Maths"), mat).value.display())
        assertEquals("Histoire-Géographie", TypeConverter.convert(RawValue.Text("H-G"), mat).value.display())
        assertEquals("Français", TypeConverter.convert(RawValue.Text("Francais"), mat).value.display())
        val ag = ColumnDef("Code/Matricule", ColumnType.MATRICULE_AGENT)
        assertEquals(null, TypeConverter.convert(RawValue.Text("159822/S"), ag).kind)
        assertEquals(null, TypeConverter.convert(RawValue.Text("S810281"), ag).kind)
        assertEquals(AnomalyKind.FORMAT_INCORRECT, TypeConverter.convert(RawValue.Text("S81028"), ag).kind)
        assertEquals("S131389 ?", TypeConverter.convert(RawValue.Text("6131389"), ag).suggestion)
    }
}
