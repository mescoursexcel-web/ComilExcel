#!/usr/bin/env python3
"""
Contrôle indépendant : compare, verset par verset, la base embarquée dans l'application
avec le fichier source officiel KFGQPC. S'arrête en erreur à la moindre différence.

Usage : python3 verifier_base.py <quran_warsh.db> <warshData_v10.json>
"""
import json
import sqlite3
import sys


def main(db_path, src_path):
    src = json.load(open(src_path, encoding="utf-8"))
    db = sqlite3.connect(db_path)
    lignes = db.execute("SELECT sourate, verset, juz, page, texte FROM versets ORDER BY id").fetchall()
    if len(lignes) != len(src):
        sys.exit(f"ERREUR : {len(lignes)} versets dans la base, {len(src)} dans la source")
    ecarts = 0
    for (s, v, j, p, t), ref in zip(lignes, src):
        attendu = ref["aya_text"].strip(" ")
        if (s, v, j, p) != (ref["sura_no"], ref["aya_no"], ref["jozz"], int(str(ref["page"]).split("-")[0])) or t != attendu:
            ecarts += 1
            print(f"Écart en {ref['sura_no']}:{ref['aya_no']}")
    nb_sourates = db.execute("SELECT COUNT(*) FROM sourates").fetchone()[0]
    if ecarts or nb_sourates != 114:
        sys.exit(f"ERREUR : {ecarts} écart(s), {nb_sourates} sourates")
    print(f"Base conforme à la source : 114 sourates, {len(lignes)} versets identiques caractère pour caractère.")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
