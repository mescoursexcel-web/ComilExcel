"use strict";
// ============================================================================
// Texte du Coran (chargé depuis donnees/coran.js, vérifié par empreinte SHA-256)
// et données personnelles (même format que la sauvegarde de l'application Android).
// ============================================================================

const Normalisation = {
  signes: /[\u0610-\u061A\u064B-\u065F\u0670\u06D6-\u06ED\u0660-\u0669\u06F0-\u06F9\u00A0\u200F\u200E\u0640]/g,
  remplacements: [["أ", "ا"], ["إ", "ا"], ["آ", "ا"], ["ٱ", "ا"], ["ى", "ي"], ["ے", "ي"], ["ی", "ي"], ["ئ", "ي"], ["ؤ", "و"], ["ة", "ه"], ["ک", "ك"]],
  arabe(t) {
    let s = t.replace(this.signes, "");
    for (const [a, b] of this.remplacements) s = s.split(a).join(b);
    return s.split("ء").join("").replace(/\s+/g, " ").trim();
  },
  sansAlif(t) { return t.split("ا").join(""); },
  latin(t) { return t.normalize("NFD").replace(/\p{M}+/gu, "").replace(/[‘’'`]/g, "").replace(/-/g, " ").toLowerCase().trim(); },
  contientArabe(t) { return /[\u0600-\u06FF]/.test(t); },
};

const Coran = {
  sourates: [], versets: [], basmala: "", source: "", integre: false, empreinte: "",
  parSourate: [], parPage: [], debutsJuz: [], reperes: [],

  async charger() {
    const d = window.CORAN;
    this.source = d.source; this.basmala = d.basmala;
    this.sourates = d.sourates.map(([numero, nomAr, nomLat, nb, pageDebut, juzDebut]) => ({ numero, nomAr, nomLat, nb, pageDebut, juzDebut }));
    this.versets = d.versets.map(([s, v, juz, page, repere, texte, recherche], i) => ({
      id: i + 1, s, v, juz, page, repere: repere === 1, texte, recherche, rechercheSansAlif: Normalisation.sansAlif(recherche),
    }));
    // Contrôle d'intégrité : le texte affiché doit être exactement celui de la source officielle.
    const octets = new TextEncoder().encode(this.versets.map(x => x.texte).join("\n"));
    const hash = await crypto.subtle.digest("SHA-256", octets);
    this.empreinte = [...new Uint8Array(hash)].map(b => b.toString(16).padStart(2, "0")).join("");
    const I = window.INTEGRITE;
    this.integre = this.empreinte === I.empreinte && this.versets.length === I.nbVersets && this.sourates.length === I.nbSourates;
    this.parSourate = Array.from({ length: 115 }, () => []);
    this.parPage = Array.from({ length: 605 }, () => []);
    for (const x of this.versets) { this.parSourate[x.s].push(x); this.parPage[x.page].push(x); }
    this.debutsJuz = [];
    for (let j = 1; j <= 30; j++) this.debutsJuz.push(this.versets.find(x => x.juz === j));
    this.reperes = this.versets.filter(x => x.repere);
    return this.integre;
  },
  sourate(n) { return this.sourates[Math.min(Math.max(n, 1), 114) - 1]; },
  versetsDe(s) { return this.parSourate[Math.min(Math.max(s, 1), 114)]; },
  verset(s, v) { return this.versetsDe(s)[v - 1] || null; },
  page(p) { return this.parPage[Math.min(Math.max(p, 1), 604)]; },
};

/** Début lisible d'un verset (sans ۞ ni numéro). */
function debutVerset(x, mots = 6) {
  const liste = x.texte.replace(/۞/g, "").replace(/\u00A0/g, " ").trim().split(" ").filter(Boolean);
  const sans = /^[\u0660-\u0669]+$/.test(liste[liste.length - 1] || "") ? liste.slice(0, -1) : liste;
  return sans.slice(0, mots).join(" ") + (sans.length > mots ? " …" : "");
}

const jourEpoch = (d = new Date()) => Math.floor(Date.UTC(d.getFullYear(), d.getMonth(), d.getDate()) / 86400000);

const REGLAGES_DEFAUT = {
  theme: "systeme", tailleLecture: 30, tailleMushaf: 24, modeDefaut: "lecture", objectifPages: 4, ecranAllume: true,
  recitateur: 120, vitesse: 1, lectureContinue: true, suivreAudio: true,
  hifzVersetsParJour: 5, hifzRevisionsParJour: 20, hifzProgramme: "amma", hifzChoix: "", hifzRepetitions: 3,
  rappelActif: false, rappelMinutes: 20 * 60,
  dernierMode: "", derniereSourate: 1, dernierVerset: 1, dernierePage: 1,
  menuReduit: false,
};

/** Données personnelles, au format de la sauvegarde Android (échange possible téléphone ↔ ordinateur). */
const Store = {
  d: null,
  _minuterie: null,
  _ecouteurs: new Set(),

  vide() {
    return { application: "AL-QURAN WARSH", format: 1, reglages: { ...REGLAGES_DEFAUT }, favoris: [], notes: [], signets: [], historique: [], pages_lues: [], hifz: [], hifz_sessions: [], tajwid: [] };
  },
  async charger() {
    let d = null;
    if (window.api) d = await window.api.lireDonnees();
    else { try { d = JSON.parse(localStorage.getItem("quranwarsh") || "null"); } catch { d = null; } }
    this.d = Object.assign(this.vide(), d || {});
    this.d.reglages = Object.assign({ ...REGLAGES_DEFAUT }, this.d.reglages || {});
  },
  get r() { return this.d.reglages; },
  sauver() {
    clearTimeout(this._minuterie);
    this._minuterie = setTimeout(() => {
      this.d.date = Date.now();
      if (window.api) window.api.ecrireDonnees(this.d);
      else { try { localStorage.setItem("quranwarsh", JSON.stringify(this.d)); } catch {} }
    }, 350);
    this._ecouteurs.forEach(f => f());
  },
  ecouter(f) { this._ecouteurs.add(f); return () => this._ecouteurs.delete(f); },
  reglages(modif) { Object.assign(this.d.reglages, modif); this.sauver(); },

  // ----- Favoris, notes, signets -----
  estFavori(s, v) { return this.d.favoris.some(f => f.sourate === s && f.verset === v); },
  collectionsDe(s, v) { return this.d.favoris.filter(f => f.sourate === s && f.verset === v).map(f => f.collection); },
  collections() { return [...new Set(["Favoris", ...this.d.favoris.map(f => f.collection)])]; },
  definirFavoris(s, v, cols) {
    this.d.favoris = this.d.favoris.filter(f => !(f.sourate === s && f.verset === v));
    cols.forEach(c => this.d.favoris.unshift({ sourate: s, verset: v, collection: c, date: Date.now() }));
    this.sauver();
  },
  note(s, v) { return this.d.notes.find(n => n.sourate === s && n.verset === v); },
  definirNote(s, v, texte) {
    this.d.notes = this.d.notes.filter(n => !(n.sourate === s && n.verset === v));
    if (texte.trim()) this.d.notes.unshift({ sourate: s, verset: v, texte: texte.trim(), date: Date.now() });
    this.sauver();
  },
  ajouterSignet(nom, x) { this.d.signets.unshift({ id: Date.now(), nom, sourate: x.s, verset: x.v, page: x.page, date: Date.now() }); this.sauver(); },
  supprimerSignet(i) { this.d.signets.splice(i, 1); this.sauver(); },

  // ----- Historique et progression -----
  noterPassage(s, v, page, mode) {
    this.d.historique = this.d.historique.filter(h => mode === "mushaf" ? !(h.mode === "mushaf" && h.page === page) : !(h.mode === "lecture" && h.sourate === s));
    this.d.historique.unshift({ sourate: s, verset: v, page, mode, date: Date.now() });
    this.d.historique = this.d.historique.slice(0, 300);
    this.sauver();
  },
  marquerPage(page) {
    this.d.pages_lues = this.d.pages_lues.filter(p => p.page !== page);
    this.d.pages_lues.push({ page, date: Date.now() });
    this.sauver();
  },
  pagesParJour(n = 7) {
    const res = [];
    const auj = new Date(); auj.setHours(0, 0, 0, 0);
    for (let k = n - 1; k >= 0; k--) {
      const debut = auj.getTime() - k * 86400000, fin = debut + 86400000;
      res.push(this.d.pages_lues.filter(p => p.date >= debut && p.date < fin).length);
    }
    return res;
  },
  positionLecture(x) {
    Object.assign(this.d.reglages, { dernierMode: "lecture", derniereSourate: x.s, dernierVerset: x.v, dernierePage: x.page });
    this.marquerPage(x.page);
  },
  positionMushaf(page) {
    const p = Coran.page(page)[0];
    Object.assign(this.d.reglages, { dernierMode: "mushaf", dernierePage: page, derniereSourate: p.s, dernierVerset: p.v });
    this.marquerPage(page);
    this.noterPassage(p.s, p.v, page, "mushaf");
  },

  // ----- Restauration (fichier de l'application Windows ou Android) -----
  importer(o) {
    if (!o || o.application !== "AL-QURAN WARSH") throw new Error("Ce fichier n'est pas une sauvegarde AL-QURAN WARSH.");
    const d = this.vide();
    for (const k of ["favoris", "notes", "signets", "historique", "pages_lues", "hifz", "hifz_sessions", "tajwid"]) if (Array.isArray(o[k])) d[k] = o[k];
    d.signets.forEach((sg, i) => { if (!sg.id) sg.id = Date.now() + i; });
    d.reglages = Object.assign({ ...REGLAGES_DEFAUT }, this.d.reglages, o.reglages || {});
    this.d = d;
    this.sauver();
    return ["favoris", "notes", "signets", "historique", "pages_lues", "hifz", "hifz_sessions", "tajwid"].reduce((n, k) => n + d[k].length, 0);
  },
};

// ============================================================================
// Mémorisation (révision espacée) — mêmes règles que l'application Android
// ============================================================================
const Revision = {
  JOURS: [1, 1, 3, 7, 14, 30, 60], SOLIDE: 4,
  nouvelleBoite(ancienne, note) {
    if (note === 2) return Math.min((ancienne ?? 0) + 1, 6);
    if (note === 1) return ancienne == null ? 0 : Math.max(ancienne - 1, 0);
    return 0;
  },
  intervalle(boite, note) { return note < 2 ? 1 : this.JOURS[boite]; },
};

const Hifz = {
  cle: (s, v) => s * 1000 + v,
  appris() { const m = new Map(); Store.d.hifz.forEach(h => m.set(this.cle(h.sourate, h.verset), h)); return m; },
  ordre(programme, choix) {
    if (programme === "debut") return Array.from({ length: 114 }, (_, i) => i + 1);
    if (programme === "fin") return Array.from({ length: 114 }, (_, i) => 114 - i);
    if (programme === "choix") return [...new Set(choix.split(",").map(x => parseInt(x.trim(), 10)).filter(n => n >= 1 && n <= 114))];
    return [1, ...Array.from({ length: 113 }, (_, i) => 114 - i)];
  },
  prochain(appris, programme, nbParJour) {
    for (const s of programme) {
      const nb = Coran.sourate(s).nb;
      let de = 0;
      for (let v = 1; v <= nb; v++) if (!appris.has(this.cle(s, v))) { de = v; break; }
      if (!de) continue;
      let a = de;
      while (a < nb && a - de + 1 < nbParJour && !appris.has(this.cle(s, a + 1))) a++;
      return { s, de, a };
    }
    return null;
  },
  tableau() {
    const r = Store.r, auj = jourEpoch();
    const appris = this.appris();
    const liste = Store.d.hifz;
    const parSourate = {};
    liste.forEach(h => { parSourate[h.sourate] = (parSourate[h.sourate] || 0) + 1; });
    const completes = Object.keys(parSourate).map(Number).filter(s => parSourate[s] >= Coran.sourate(s).nb).sort((a, b) => a - b);
    const dus = liste.filter(h => h.prochaine <= auj).sort((a, b) => a.sourate - b.sourate || a.verset - b.verset);
    const passages = [];
    for (const h of dus) {
      const p = passages[passages.length - 1];
      if (p && p.s === h.sourate && p.a === h.verset - 1 && p.a - p.de + 1 < 15) p.a = h.verset;
      else passages.push({ s: h.sourate, de: h.verset, a: h.verset });
    }
    const nouveaux = Array(7).fill(0), revises = Array(7).fill(0);
    Store.d.hifz_sessions.forEach(sc => {
      const d = auj - jourEpoch(new Date(sc.date));
      if (d >= 0 && d <= 6) { const n = sc.a - sc.de + 1; if (sc.type === "nouveau") nouveaux[6 - d] += n; else revises[6 - d] += n; }
    });
    const programme = this.ordre(r.hifzProgramme, r.hifzChoix);
    const prochain = this.prochain(appris, programme, r.hifzVersetsParJour);
    return {
      appris: liste.length, solides: liste.filter(h => h.boite >= Revision.SOLIDE).length, completes, parSourate,
      dus: passages, nbDus: dus.length, nouveaux, revises, nouveauxAuj: nouveaux[6], revisesAuj: revises[6],
      prochain, termine: !prochain && programme.length > 0,
    };
  },
  enregistrer(p, type, note) {
    const auj = jourEpoch();
    const appris = this.appris();
    for (let v = p.de; v <= p.a; v++) {
      const ancien = appris.get(this.cle(p.s, v));
      const boite = Revision.nouvelleBoite(ancien ? ancien.boite : null, note);
      Store.d.hifz = Store.d.hifz.filter(h => !(h.sourate === p.s && h.verset === v));
      Store.d.hifz.push({ sourate: p.s, verset: v, boite, prochaine: auj + Revision.intervalle(boite, note), derniere: auj, debut: ancien ? ancien.debut : auj, nb: (ancien ? ancien.nb : 0) + 1 });
    }
    Store.d.hifz_sessions.unshift({ date: Date.now(), sourate: p.s, de: p.de, a: p.a, type, note });
    Store.sauver();
  },
};

// ============================================================================
// Tajwid
// ============================================================================
const Tajwid = {
  SEUIL: 70,
  get ecole() { return window.TAJWID; },
  lecon(id) { return this.ecole.lecons.find(l => l.id === id); },
  score(id) { const t = Store.d.tajwid.find(x => x.lecon === id); return t ? t.meilleur : null; },
  enregistrer(id, score) {
    const t = Store.d.tajwid.find(x => x.lecon === id);
    if (t) { t.meilleur = Math.max(t.meilleur, score); t.essais++; t.date = Date.now(); }
    else Store.d.tajwid.push({ lecon: id, meilleur: score, essais: 1, date: Date.now() });
    Store.sauver();
  },
  /** Position [premier mot, nombre de mots] de l'expression dans le verset (comparaison sans voyelles). */
  reperer(texte, mot) {
    const cle = Normalisation.arabe(mot), mots = texte.split(" "), n = cle.split(" ").length;
    for (let i = 0; i + n <= mots.length; i++) if (Normalisation.arabe(mots.slice(i, i + n).join(" ")) === cle) return [i, n];
    return null;
  },
};
