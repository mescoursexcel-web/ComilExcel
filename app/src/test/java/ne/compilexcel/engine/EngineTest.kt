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

    /** Défauts relevés dans la compilation des canevas BEPC 2026. */
    @Test fun canevasBepcDates() {
        val col = ColumnDef("Date de naissance", ColumnType.DATE)
        fun conv(v: String) = TypeConverter.convert(RawValue.Text(v), col)
        // Lettre O, séparateur doublé : corrigés, mais signalés
        for ((v, d) in listOf("23/O1/2011 " to "23/01/2011", "24/04/20O8" to "24/04/2008", "08//08/2008" to "08/08/2008")) {
            val c = conv(v)
            assertTrue(c.value is TypedValue.DateValue)
            assertEquals(d, c.value.display())
            assertEquals(AnomalyKind.DATE_CORRIGEE, c.kind)
        }
        // Date factice : cellule vide
        assertEquals(TypedValue.Empty, conv("00/00/0000").value)
        assertEquals(AnomalyKind.VALEUR_VIDE, conv("00/00/0000").kind)
        // Année incomplète ou trop longue : proposition
        assertEquals("19/04/2008", conv("19/04/208 ").suggestion)
        assertEquals(AnomalyKind.DATE_INVALIDE, conv("28/11/20210").kind)
        assertTrue(conv("28/11/20210").suggestion!!.contains("28/11/2010"))
        // Dates invraisemblables, même saisies comme vraies dates Excel
        val y3010 = TypeConverter.convert(RawValue.DateValue(java.time.LocalDate.of(3010, 11, 14)), col)
        assertEquals(AnomalyKind.DATE_INVALIDE, y3010.kind)
        assertEquals("14/11/2010", y3010.suggestion)
        val futur = TypeConverter.convert(RawValue.DateValue(java.time.LocalDate.now().plusYears(1)), col)
        assertEquals(AnomalyKind.DATE_INVALIDE, futur.kind)
        // Une date future reste permise hors des dates de naissance
        assertEquals(null, TypeConverter.convert(RawValue.DateValue(java.time.LocalDate.now().plusYears(1)), ColumnDef("Date de l'examen", ColumnType.DATE)).kind)
    }

    @Test fun canevasBepcTextes() {
        assertEquals("Niamey", TypeConverter.properName("Niamey."))
        assertEquals("Bangou/Tondibiah", TypeConverter.properName("Bangou/tondibiah"))
        assertEquals("Ahepe (Togo)", TypeConverter.properName("Ahepe (togo)"))
        assertTrue(TypeConverter.isPersonNameColumn("Prénom et Nom"))
        assertTrue(!TypeConverter.isPersonNameColumn("Nom de l'établissement"))
        assertEquals(ColumnType.LISTE, TypeConverter.guessType("Nationalité", emptyList()))
    }

    @Test fun canevasBepcCompilation() {
        val template = listOf(
            ColumnDef("N° d'ordre", ColumnType.ENTIER),
            ColumnDef("Prénom et Nom", ColumnType.NOMPROPRE),
            ColumnDef("Nationalité", ColumnType.TEXTE),
        )
        val t = SourceTable("F", 1, listOf("N° d'ordre", "Prénom et Nom", "Nationalité"), listOf(
            SourceRow(2, listOf(RawValue.Number(1.0), RawValue.Text("Abdoul Malik Soumana"), RawValue.Text("Nigérienne"))),
            SourceRow(3, listOf(RawValue.Number(2.0), RawValue.Text("Awa Ali"), RawValue.Text("Nigerienne"))),
            SourceRow(4, listOf(RawValue.Number(3.0), RawValue.Text("ABDOUL MALIK SOUMANA"), RawValue.Text("Nigeriénne"))),
            SourceRow(5, listOf(RawValue.Number(4.0), RawValue.Text("Issa Ali"), RawValue.Text("Nigérienne"))),
            // Lignes prénumérotées du canevas, sans élève
            SourceRow(6, listOf(RawValue.Number(5.0), RawValue.Empty, RawValue.Empty)),
            SourceRow(7, listOf(RawValue.Number(6.0), RawValue.Empty, RawValue.Empty)),
        ))
        val a = Compiler.analyse(template, SourceInput(1, "CEG Tondibiah.xlsx", t), emptyMap())
        val out = Compiler.compile(template, listOf(Compiler.defaultPlan(a)))
        assertEquals(4, out.rows.size)
        assertEquals(2, out.emptyRowsRemoved)
        assertEquals(listOf("Nigérienne"), out.rows.map { it.values[2].display() }.distinct())
        // Aucun critère coché : le nom de l'élève sert de critère de doublon
        assertEquals(listOf(1), Compiler.duplicateKeysOf(template))
        assertEquals(1, out.duplicateCount)
    }

    @Test fun etablissementAbsent() {
        val template = listOf(
            ColumnDef("N° d'ordre", ColumnType.ENTIER),
            ColumnDef("Prénom et Nom", ColumnType.NOMPROPRE),
            ColumnDef("Établissement", ColumnType.NOMPROPRE),
        )
        assertEquals(2, EstablishmentDetector.column(template))
        val rows = listOf(
            SourceRow(5, listOf(RawValue.Number(1.0), RawValue.Text("Awa Ali"))),
            SourceRow(6, listOf(RawValue.Number(2.0), RawValue.Text("Issa Ali"))),
            SourceRow(7, listOf(RawValue.Number(3.0), RawValue.Empty)),
        )
        val headers = listOf("N° d'ordre", "Prénom et Nom")
        fun run(t: SourceTable, file: String) = Compiler.analyse(template, SourceInput(1, file, t), emptyMap())

        // Nom écrit dans le titre, au-dessus du tableau
        val titre = run(SourceTable("Feuil1", 4, headers, rows, listOf("DREN/A/PL Niamey", "Établissement : | CEG Tondibiah", "Liste des candidats BEPC 2026")), "liste.xlsx")
        assertEquals("CEG Tondibiah", titre.establishment?.value)
        assertEquals(EstablishmentSource.TITRE, titre.establishment?.source)
        val out = Compiler.compile(template, listOf(Compiler.defaultPlan(titre)))
        assertEquals(listOf("CEG Tondibiah", "CEG Tondibiah"), out.rows.map { it.values[2].display() })
        assertEquals(1, out.emptyRowsRemoved) // la ligne n° 3 sans nom reste vide malgré l'établissement
        assertTrue(out.anomalies.none { it.kind == AnomalyKind.COLONNE_ABSENTE })

        // Nom dans le nom du fichier
        val fichier = run(SourceTable("Feuil1", 1, headers, rows), "Canevas_listes_candidats_BEPC_2026_CES_Diori_Hamani.xlsx")
        assertEquals("CES Diori Hamani", fichier.establishment?.value)
        assertEquals(EstablishmentSource.NOM_FICHIER, fichier.establishment?.source)

        // Liste d'établissements avec abréviation : forme officielle retenue
        val withList = template.toMutableList().also { it[2] = ColumnDef("Établissement", ColumnType.LISTE, listValues = listOf("CES Koira Kano Nord 1 = KK Nord 1, Koira Kano Nord")) }
        val abr = Compiler.analyse(withList, SourceInput(1, "liste KK Nord 1.xlsx", SourceTable("Feuil1", 1, headers, rows)), emptyMap())
        assertEquals("CES Koira Kano Nord 1", abr.establishment?.value)
        assertTrue(abr.establishment!!.inList)

        // Rien trouvé : pas de proposition, la question sera posée
        val rien = run(SourceTable("Feuil1", 1, headers, rows), "liste candidats.xlsx")
        assertEquals(null, rien.establishment)
        assertTrue(Compiler.defaultPlan(rien).fixedValues.isEmpty())
        assertEquals("CS Peralta", Compiler.compile(template, listOf(Compiler.defaultPlan(rien).copy(fixedValues = mapOf(2 to "CS Peralta")))).rows[0].values[2].display())
    }
}
