#!/usr/bin/env python3
"""
Prépare les données de la version Windows à partir de la base Android déjà vérifiée
(QuranWarsh/app/src/main/assets/quran_warsh.db, contrôlée contre la source KFGQPC à chaque compilation).
Le texte est recopié tel quel. Produit :
  app/donnees/coran.js        sourates + versets (texte officiel + forme de recherche), chargé par <script>
  app/donnees/integrite.js    empreinte SHA-256 de référence (recalculée dans l'application à chaque ouverture)
  app/donnees/tajwid.js, app/donnees/warsh.ttf   leçons et police copiées depuis le projet Android
Usage : python3 preparer.py <racine du dépôt> <dossier de sortie>
"""
import hashlib, json, os, shutil, sqlite3, sys

racine, sortie = sys.argv[1], sys.argv[2]
android = os.path.join(racine, "QuranWarsh", "app", "src", "main")
db = sqlite3.connect(os.path.join(android, "assets", "quran_warsh.db"))
meta = dict(db.execute("SELECT cle, valeur FROM meta"))
sourates = [list(r) for r in db.execute("SELECT numero, nom_ar, nom_lat, nb_versets, page_debut, juz_debut FROM sourates ORDER BY numero")]
versets = [list(r) for r in db.execute("SELECT sourate, verset, juz, page, repere, texte, texte_recherche FROM versets ORDER BY id")]
assert len(sourates) == 114 and len(versets) == 6214
empreinte = hashlib.sha256("\n".join(v[5] for v in versets).encode("utf-8")).hexdigest()
assert empreinte == meta["empreinte_sha256"], "empreinte différente de la base Android"
os.makedirs(sortie, exist_ok=True)
with open(os.path.join(sortie, "coran.js"), "w", encoding="utf-8", newline="\n") as f:
    f.write("// Texte officiel KFGQPC (riwaya Warsh), généré par outils/preparer.py — ne pas modifier.\nwindow.CORAN = ")
    json.dump({"source": meta["source"], "basmala": meta["basmala"], "sourates": sourates, "versets": versets},
              f, ensure_ascii=False, separators=(",", ":"))
    f.write(";\n")
with open(os.path.join(sortie, "integrite.js"), "w", encoding="utf-8", newline="\n") as f:
    f.write("// Fichier généré par outils/preparer.py — ne pas modifier à la main.\n")
    f.write(f'window.INTEGRITE = {{ nbSourates: 114, nbVersets: 6214, nbPages: 604, empreinte: "{empreinte}" }};\n')
with open(os.path.join(android, "assets", "tajwid_warsh.json"), encoding="utf-8") as src, \
        open(os.path.join(sortie, "tajwid.js"), "w", encoding="utf-8", newline="\n") as f:
    f.write("// Leçons de tajwid (copie de QuranWarsh/app/src/main/assets/tajwid_warsh.json).\nwindow.TAJWID = ")
    f.write(src.read().strip())
    f.write(";\n")
shutil.copyfile(os.path.join(android, "res", "font", "warsh.ttf"), os.path.join(sortie, "warsh.ttf"))
print(f"OK : 114 sourates, {len(versets)} versets, empreinte {empreinte}")
