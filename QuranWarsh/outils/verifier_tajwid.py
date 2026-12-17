#!/usr/bin/env python3
"""
Contrôle des leçons de tajwid (assets/tajwid_warsh.json) :
- chaque exemple renvoie à un verset existant, et le mot cité s'y trouve réellement (texte officiel KFGQPC) ;
- chaque question a une bonne réponse valide ;
- les identifiants et niveaux sont cohérents.
Aucun texte coranique n'est stocké dans les leçons en dehors des citations courtes des explications :
les exemples sont affichés à partir de la base vérifiée.

Usage : python3 verifier_tajwid.py <tajwid_warsh.json> <quran_warsh.db>
"""
import json
import os
import sqlite3
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from construire_base import normaliser  # mêmes règles que l'application


def trouver(texte, cle):
    mots = texte.split(" ")
    n = len(cle.split(" "))
    for i in range(len(mots) - n + 1):
        if normaliser(" ".join(mots[i:i + n])) == cle:
            return i
    return -1


def main(json_path, db_path):
    d = json.load(open(json_path, encoding="utf-8"))
    db = sqlite3.connect(db_path)
    versets = {(s, v): t for s, v, t in db.execute("SELECT sourate, verset, texte FROM versets")}
    niveaux = {n["id"] for n in d["niveaux"]}
    erreurs = []
    ids = set()
    nb_ex = nb_q = 0
    for l in d["lecons"]:
        if l["id"] in ids:
            erreurs.append(f"identifiant en double : {l['id']}")
        ids.add(l["id"])
        if l["niveau"] not in niveaux:
            erreurs.append(f"{l['id']} : niveau inconnu")
        for e in l["exemples"]:
            nb_ex += 1
            s, v = map(int, e["ref"].split(":"))
            t = versets.get((s, v))
            if t is None:
                erreurs.append(f"{l['id']} : verset {e['ref']} introuvable")
            elif trouver(t, normaliser(e["mot"])) < 0:
                erreurs.append(f"{l['id']} : « {e['mot']} » absent du verset {e['ref']}")
        for q in l["questions"]:
            nb_q += 1
            if not 0 <= q["bonne"] < len(q["choix"]):
                erreurs.append(f"{l['id']} : bonne réponse invalide pour « {q['q']} »")
            if "ref" in q:
                s, v = map(int, q["ref"].split(":"))
                if (s, v) not in versets:
                    erreurs.append(f"{l['id']} : verset {q['ref']} introuvable")
    if erreurs:
        print("\n".join("ERREUR : " + e for e in erreurs))
        sys.exit(1)
    print(f"Leçons de tajwid conformes : {len(d['lecons'])} leçons, {nb_ex} exemples trouvés dans le texte officiel, {nb_q} questions.")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
