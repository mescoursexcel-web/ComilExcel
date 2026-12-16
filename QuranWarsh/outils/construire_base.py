#!/usr/bin/env python3
"""
Construit la base SQLite du Coran (riwaya Warsh 'an Nafi') embarquée dans l'application,
à partir des données officielles du Complexe du Roi Fahd (KFGQPC), version 10.

Le texte coranique est recopié tel quel : aucun mot n'est ajouté, retiré ou corrigé.
Seuls les espaces en début et en fin de verset sont retirés.
Une colonne « texte_recherche » (sans voyelles ni signes) est ajoutée uniquement pour la recherche ;
elle n'est jamais affichée.

Usage : python3 construire_base.py <warshData_v10.json> <sortie.db> <IntegriteCoran.kt>
Le script s'arrête avec une erreur si un contrôle échoue.
"""
import hashlib
import json
import re
import sqlite3
import sys

# Nombre de versets par sourate selon le compte médinois second (compte de Warsh),
# tel qu'il figure dans les données KFGQPC. Sert de contrôle de cohérence : 6214 versets.
ATTENDU_TOTAL = 6214
ATTENDU_SOURATES = 114
ATTENDU_PAGES = 604
ATTENDU_JUZ = 30

SIGNES = re.compile(r"[ؐ-ًؚ-ٰٟۖ-ۭ٠-٩۰-۹ ‏‎ـ]")


def normaliser(t: str) -> str:
    """Forme de recherche : mêmes règles que Normalisation.kt dans l'application."""
    t = SIGNES.sub("", t)
    for a, b in (("أ", "ا"), ("إ", "ا"), ("آ", "ا"), ("ٱ", "ا"), ("ٰ", ""), ("ى", "ي"), ("ے", "ي"),
                 ("ی", "ي"), ("ئ", "ي"), ("ؤ", "و"), ("ة", "ه"), ("ک", "ك")):
        t = t.replace(a, b)
    t = t.replace("ء", "")
    t = re.sub(r"\s+", " ", t)
    return t.strip()


def erreur(msg):
    print("ERREUR :", msg)
    sys.exit(1)


def main(src, sortie, kt):
    donnees = json.load(open(src, encoding="utf-8"))
    if len(donnees) != ATTENDU_TOTAL:
        erreur(f"{len(donnees)} versets au lieu de {ATTENDU_TOTAL}")

    versets = []
    par_sourate = {}
    for v in donnees:
        page = str(v["page"]).split("-")
        texte = v["aya_text"].strip(" ")
        if not texte:
            erreur(f"verset vide {v['sura_no']}:{v['aya_no']}")
        versets.append(dict(
            sourate=int(v["sura_no"]), verset=int(v["aya_no"]), juz=int(v["jozz"]),
            page=int(page[0]), page_fin=int(page[-1]),
            ligne_debut=int(v["line_start"]), ligne_fin=int(v["line_end"]),
            texte=texte, repere=1 if "۞" in texte else 0,
            nom_ar=v["sura_name_ar"].strip(), nom_lat=v["sura_name_en"].strip(),
        ))
        par_sourate.setdefault(int(v["sura_no"]), []).append(int(v["aya_no"]))

    # Contrôles
    if sorted(par_sourate) != list(range(1, ATTENDU_SOURATES + 1)):
        erreur("sourates manquantes ou en trop")
    for s, ayas in par_sourate.items():
        if ayas != list(range(1, len(ayas) + 1)):
            erreur(f"numérotation non continue dans la sourate {s}")
    pages = {v["page"] for v in versets}
    if pages != set(range(1, ATTENDU_PAGES + 1)):
        erreur("pages manquantes")
    if {v["juz"] for v in versets} != set(range(1, ATTENDU_JUZ + 1)):
        erreur("juz manquants")
    ordre = [(v["sourate"], v["verset"]) for v in versets]
    if ordre != sorted(ordre):
        erreur("ordre des versets incorrect")
    for a, b in zip(versets, versets[1:]):
        if b["page"] < a["page"] or b["juz"] < a["juz"]:
            erreur(f"page ou juz décroissant en {b['sourate']}:{b['verset']}")
    # Chaque verset se termine par son propre numéro (chiffres arabes-indiens).
    chiffres = str.maketrans("0123456789", "٠١٢٣٤٥٦٧٨٩")
    for v in versets:
        if not v["texte"].endswith(str(v["verset"]).translate(chiffres)):
            erreur(f"le numéro final ne correspond pas en {v['sourate']}:{v['verset']}")

    # Basmala : extraite telle quelle du verset 27:30 du même texte (aucun texte saisi à la main).
    v2730 = next(v["texte"] for v in versets if v["sourate"] == 27 and v["verset"] == 30)
    i = v2730.index("بِسْمِ")
    basmala = v2730[i:].split(" ")[0].strip()

    empreinte = hashlib.sha256("\n".join(v["texte"] for v in versets).encode("utf-8")).hexdigest()

    import os
    if os.path.exists(sortie):
        os.remove(sortie)
    db = sqlite3.connect(sortie)
    db.executescript("""
        CREATE TABLE meta(cle TEXT PRIMARY KEY, valeur TEXT NOT NULL);
        CREATE TABLE sourates(numero INTEGER PRIMARY KEY, nom_ar TEXT NOT NULL, nom_lat TEXT NOT NULL,
            nb_versets INTEGER NOT NULL, page_debut INTEGER NOT NULL, juz_debut INTEGER NOT NULL);
        CREATE TABLE versets(id INTEGER PRIMARY KEY, sourate INTEGER NOT NULL, verset INTEGER NOT NULL,
            juz INTEGER NOT NULL, page INTEGER NOT NULL, page_fin INTEGER NOT NULL,
            ligne_debut INTEGER NOT NULL, ligne_fin INTEGER NOT NULL, repere INTEGER NOT NULL,
            texte TEXT NOT NULL, texte_recherche TEXT NOT NULL);
        CREATE INDEX idx_vs ON versets(sourate, verset);
        CREATE INDEX idx_page ON versets(page);
    """)
    for n, v in enumerate(versets, 1):
        db.execute("INSERT INTO versets VALUES(?,?,?,?,?,?,?,?,?,?,?)",
                   (n, v["sourate"], v["verset"], v["juz"], v["page"], v["page_fin"], v["ligne_debut"],
                    v["ligne_fin"], v["repere"], v["texte"], normaliser(v["texte"])))
    for s in range(1, 115):
        premiers = [v for v in versets if v["sourate"] == s]
        db.execute("INSERT INTO sourates VALUES(?,?,?,?,?,?)",
                   (s, premiers[0]["nom_ar"], premiers[0]["nom_lat"], len(premiers),
                    premiers[0]["page"], premiers[0]["juz"]))
    meta = {
        "source": "King Fahd Glorious Quran Printing Complex (KFGQPC) — Warsh Uthmanic Data v10 (2021-08-05)",
        "riwaya": "Warsh 'an Nafi'",
        "nb_versets": str(len(versets)),
        "empreinte_sha256": empreinte,
        "basmala": basmala,
        "version_base": "1",
    }
    db.executemany("INSERT INTO meta VALUES(?,?)", meta.items())
    db.commit()
    db.execute("VACUUM")
    db.close()

    with open(kt, "w", encoding="utf-8") as f:
        f.write(f"""package ne.quranwarsh.data

// Fichier généré par outils/construire_base.py — ne pas modifier à la main.
object IntegriteCoran {{
    const val NB_SOURATES = {ATTENDU_SOURATES}
    const val NB_VERSETS = {ATTENDU_TOTAL}
    const val NB_PAGES = {ATTENDU_PAGES}
    /** SHA-256 des 6214 textes de versets, joints par un saut de ligne. */
    const val EMPREINTE_SHA256 = "{empreinte}"
    const val VERSION_BASE = 1
}}
""")
    print(f"OK : {ATTENDU_SOURATES} sourates, {len(versets)} versets, {ATTENDU_PAGES} pages, "
          f"{sum(v['repere'] for v in versets)} repères ۞")
    print("Empreinte SHA-256 :", empreinte)
    print("Basmala :", basmala)


if __name__ == "__main__":
    main(*sys.argv[1:4])
