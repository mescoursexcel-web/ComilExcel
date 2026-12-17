"use strict";
// ============================================================================
// Audio Warsh : récitateurs mp3quran.net (sourates complètes, riwaya Warsh),
// minutage verset par verset vérifié (compte Warsh), répétitions, téléchargements.
// Les fichiers verset par verset d'EveryAyah ne sont pas utilisés : ils suivent la numérotation Hafs.
// ============================================================================

const RECITATEURS = [
  { id: 120, nom: "Mahmoud Khalil Al-Hussary", nomAr: "محمود خليل الحصري", serveur: "https://cdn.mp3quran.net/audio/mahmoud-husary/r3/" },
  { id: 14, nom: "Yassine Al-Jazairi", nomAr: "ياسين الجزائري", serveur: "https://cdn.mp3quran.net/audio/yassen-jazairi/r1/" },
  { id: 52, nom: "Abdulbasit Abdussamad", nomAr: "عبد الباسط عبد الصمد", serveur: "https://cdn.mp3quran.net/audio/abdulbasit-abdulsamad/r2/" },
  { id: 178, nom: "Ibrahim Al-Dossari", nomAr: "إبراهيم الدوسري", serveur: "https://cdn.mp3quran.net/audio/ibrahim-dosari/r1/" },
  { id: 80, nom: "Omar Al-Qazabri", nomAr: "عمر القزابري", serveur: "https://cdn.mp3quran.net/audio/omar-kazabri/r1/" },
  { id: 16, nom: "Al-Ayoun Al-Kouchi", nomAr: "العيون الكوشي", serveur: "https://cdn.mp3quran.net/audio/laayoun-kouchi/r1/" },
  { id: 134, nom: "Mohammed Saayed", nomAr: "محمد سايد", serveur: "https://cdn.mp3quran.net/audio/muhammad-saayed/r1/" },
  { id: 27, nom: "Rachid Belalia", nomAr: "رشيد بلعالية", serveur: "https://cdn.mp3quran.net/audio/rachid-belalia/r1/" },
  { id: 10920, nom: "Abdelmoujib Benkirane", nomAr: "عبد المجيب بنكيران", serveur: "https://cdn.mp3quran.net/audio/abdelmoujib-benkirane/r1/" },
  { id: 10926, nom: "Mustapha Gharbi", nomAr: "مصطفى الغربي", serveur: "https://cdn.mp3quran.net/audio/mustapha-gharbi/r1/" },
];
const recitateur = (id) => RECITATEURS.find(r => r.id === id) || RECITATEURS[0];
const urlSourate = (r, s) => r.serveur + String(s).padStart(3, "0") + ".mp3";
const urlMinutage = (r, s) => `https://mp3quran.net/api/v3/ayat_timing?surah=${s}&read=${r.id}`;
const VITESSES = [0.5, 0.75, 1, 1.25, 1.5, 2];

const Minutages = {
  cache: new Map(),
  /** Renvoie { etat: "valide", debuts, fins } | { etat: "refuse", raison } | { etat: "absent" }. */
  async obtenir(rid, s) {
    const k = rid + "/" + s;
    if (this.cache.has(k) && this.cache.get(k).etat !== "absent") return this.cache.get(k);
    const r = recitateur(rid);
    let texte = null;
    try {
      if (window.api) texte = await window.api.minutage(rid, s, urlMinutage(r, s));
      else { const rep = await fetch(urlMinutage(r, s)); if (rep.ok) texte = await rep.text(); }
    } catch { texte = null; }
    const res = texte == null ? { etat: "absent" } : this.valider(texte, Coran.sourate(s).nb);
    if (res.etat === "refuse" && window.api) window.api.oublierMinutage(rid, s);
    this.cache.set(k, res);
    return res;
  },
  /** N'accepte que le minutage qui compte exactement les versets Warsh, numérotés sans trou, aux temps croissants. */
  valider(texte, nb) {
    let a;
    try { a = JSON.parse(texte); } catch { return { etat: "refuse", raison: "minutage illisible" }; }
    if (!Array.isArray(a) || a.length === 0) return { etat: "refuse", raison: "aucun minutage publié pour ce récitateur" };
    if (a.length !== nb) return { etat: "refuse", raison: `${a.length} versets minutés au lieu de ${nb} (compte Warsh)` };
    const debuts = [], fins = [];
    for (let i = 0; i < a.length; i++) {
      const o = a[i];
      if (o.ayah !== i + 1) return { etat: "refuse", raison: "numérotation du minutage incohérente" };
      const d = Number(o.start_time), f = Number(o.end_time);
      if (!(d >= 0) || !(f > d)) return { etat: "refuse", raison: `temps invalides au verset ${i + 1}` };
      if (i > 0 && d < debuts[i - 1]) return { etat: "refuse", raison: `temps non croissants au verset ${i + 1}` };
      debuts.push(d); fins.push(f);
    }
    return { etat: "valide", debuts, fins };
  },
};

function versetA(m, pos) {
  if (!m || m.etat !== "valide" || pos < m.debuts[0]) return 0;
  let lo = 0, hi = m.debuts.length - 1;
  while (lo < hi) { const mid = (lo + hi + 1) >> 1; if (m.debuts[mid] <= pos) lo = mid; else hi = mid - 1; }
  return lo + 1;
}

const Lecteur = {
  audio: new Audio(),
  e: { actif: false, enLecture: false, chargement: false, recitateur: 120, s: 1, v: 0, pos: 0, duree: 0, minutage: { etat: "absent" }, vitesse: 1, continu: true, repetition: null, horsLigne: false, erreur: null },
  _ecouteurs: new Set(),
  _boucle: null,

  init() {
    const a = this.audio;
    a.preload = "auto";
    a.addEventListener("playing", () => this.maj({ enLecture: true, chargement: false }));
    a.addEventListener("pause", () => this.maj({ enLecture: false }));
    a.addEventListener("waiting", () => this.maj({ chargement: true }));
    a.addEventListener("canplay", () => this.maj({ chargement: false }));
    a.addEventListener("loadedmetadata", () => this.maj({ duree: a.duration * 1000 }));
    a.addEventListener("error", () => { if (this.e.actif) this.maj({ erreur: "Lecture impossible. Vérifiez la connexion Internet, ou téléchargez la sourate pour l'écouter hors connexion.", enLecture: false, chargement: false }); });
    a.addEventListener("ended", () => {
      if (this.e.continu && this.e.s < 114 && !this.e.repetition) this.jouer(this.e.recitateur, this.e.s + 1, 1);
      else this.maj({ enLecture: false });
    });
    if ("mediaSession" in navigator) {
      navigator.mediaSession.setActionHandler("play", () => this.basculer());
      navigator.mediaSession.setActionHandler("pause", () => this.basculer());
      navigator.mediaSession.setActionHandler("previoustrack", () => this.precedent());
      navigator.mediaSession.setActionHandler("nexttrack", () => this.suivant());
    }
    this.e.recitateur = Store.r.recitateur; this.e.vitesse = Store.r.vitesse; this.e.continu = Store.r.lectureContinue;
    this._boucle = setInterval(() => this.tic(), 50);
  },
  ecouter(f) { this._ecouteurs.add(f); return () => this._ecouteurs.delete(f); },
  maj(m) { Object.assign(this.e, m); this._ecouteurs.forEach(f => f(this.e)); },
  get synchronise() { return this.e.minutage.etat === "valide"; },

  async jouer(rid, s, v = 1, repetition = null) {
    const r = recitateur(rid);
    this.maj({ actif: true, recitateur: rid, s, v: 0, erreur: null, repetition, chargement: true, minutage: { etat: "absent" } });
    const m = await Minutages.obtenir(rid, s);
    const local = window.api ? await window.api.audioLocal(rid, s) : null;
    this.maj({ minutage: m, horsLigne: !!local });
    const depart = v > 1 && m.etat === "valide" ? m.debuts[v - 1] : 0;
    this.audio.src = local || urlSourate(r, s);
    this.audio.playbackRate = this.e.vitesse;
    this.audio.currentTime = depart / 1000;
    if ("mediaSession" in navigator) navigator.mediaSession.metadata = new MediaMetadata({ title: `${s}. ${Coran.sourate(s).nomLat}`, artist: r.nom, album: "AL-QURAN WARSH · riwaya Warsh" });
    try { await this.audio.play(); } catch { /* l'erreur est signalée par l'événement « error » */ }
  },
  basculer() {
    if (!this.e.actif) return;
    if (this.audio.paused) this.audio.play().catch(() => {}); else this.audio.pause();
  },
  pause() { this.audio.pause(); },
  arreter() { this.audio.pause(); this.audio.removeAttribute("src"); this.audio.load(); this.maj({ actif: false, enLecture: false, repetition: null, v: 0, pos: 0, duree: 0 }); },
  allerA(ms) { this.audio.currentTime = ms / 1000; },
  suivant() {
    const m = this.e.minutage;
    if (m.etat !== "valide") { this.allerA(this.audio.currentTime * 1000 + 10000); return; }
    if (this.e.v < m.debuts.length) this.allerA(m.debuts[this.e.v]);
    else if (this.e.s < 114) this.jouer(this.e.recitateur, this.e.s + 1, 1);
  },
  precedent() {
    const m = this.e.minutage, pos = this.audio.currentTime * 1000;
    if (m.etat !== "valide") { this.allerA(Math.max(0, pos - 10000)); return; }
    const v = this.e.v;
    if (v > 1 && pos - m.debuts[v - 1] > 1500) this.allerA(m.debuts[v - 1]);
    else if (v > 1) this.allerA(m.debuts[v - 2]);
    else this.allerA(0);
  },
  vitesse(x) { this.audio.playbackRate = x; this.maj({ vitesse: x }); Store.reglages({ vitesse: x }); },
  continu(c) { this.maj({ continu: c }); Store.reglages({ lectureContinue: c }); },
  repeter(rep) {
    this.maj({ repetition: rep });
    const m = this.e.minutage;
    if (rep && m.etat === "valide" && rep.s === this.e.s && (this.e.v < rep.de || this.e.v > rep.a)) this.allerA(m.debuts[rep.de - 1]);
    if (rep && this.audio.paused) this.audio.play().catch(() => {});
  },

  /** Suivi de la position (verset en cours) et répétitions, toutes les 50 ms. */
  tic() {
    if (!this.e.actif) return;
    const a = this.audio, pos = a.currentTime * 1000, m = this.e.minutage;
    const v = versetA(m, pos);
    let rep = this.e.repetition;
    const avant = rep;
    if (m.etat === "valide" && rep && !a.paused && rep.s === this.e.s) {
      const fin = (x) => m.fins[x - 1];
      if (rep.parVerset) {
        const c = rep.courant;
        if ((v === c && pos >= fin(c) - 40) || v === c + 1) {
          const faites = rep.faites + 1;
          if (rep.fois === 0 || faites < rep.fois) { this.allerA(m.debuts[c - 1]); rep = { ...rep, faites }; }
          else if (c < rep.a) rep = { ...rep, courant: c + 1, faites: 0 };
          else { if (rep.pauseALaFin) { a.pause(); this.allerA(m.debuts[rep.a - 1]); } rep = null; }
        } else if ((v >= c + 2 && v <= rep.a) || (v >= rep.de && v < c - 1)) rep = { ...rep, courant: v, faites: 0 };
        else if (v !== 0 && (v < rep.de || v > rep.a + 1)) this.allerA(m.debuts[c - 1]);
      } else if (v >= rep.de && (pos >= fin(rep.a) - 40 || v > rep.a)) {
        const faites = rep.faites + 1;
        if (rep.fois === 0 || faites < rep.fois) { this.allerA(m.debuts[rep.de - 1]); rep = { ...rep, faites }; }
        else { if (rep.pauseALaFin) { a.pause(); this.allerA(m.debuts[rep.a - 1]); } rep = null; }
      }
    }
    if (rep !== avant || v !== this.e.v || Math.abs(pos - this.e.pos) >= 250) this.maj({ pos, v: rep !== avant ? this.e.v : v, repetition: rep });
  },
};

function libelleRepetition(r) {
  if (!r) return "";
  const n = r.fois === 0 ? "∞" : r.fois;
  if (r.parVerset) return `verset ${r.courant} (${r.faites + 1}/${n}) · chacun des versets ${r.de} à ${r.a}`;
  const plage = r.de === r.a ? `verset ${r.de}` : `versets ${r.de} à ${r.a}`;
  return `${plage} · ${r.fois === 0 ? "en boucle" : r.fois === 1 ? "une fois" : (r.faites + 1) + "/" + r.fois}`;
}
const repetition = (s, de, a, fois, opts = {}) => ({ s, de, a, fois, faites: 0, pauseALaFin: true, parVerset: false, courant: de, ...opts });

// ---------- Téléchargements (une sourate à la fois) ----------
const Telechargements = {
  file: [], enCours: null, lu: 0, total: 0, erreur: null, version: 0,
  _ecouteurs: new Set(),
  ecouter(f) { this._ecouteurs.add(f); return () => this._ecouteurs.delete(f); },
  notifier() { this._ecouteurs.forEach(f => f(this)); },
  init() { if (window.api) window.api.surProgression(d => { this.lu = d.lu; this.total = d.total; this.notifier(); }); },
  async ajouter(rid, sourates) {
    if (!window.api) return;
    const deja = new Set(await window.api.telecharges(rid));
    sourates.filter(s => !deja.has(s) && !this.file.some(x => x.rid === rid && x.s === s) && !(this.enCours && this.enCours.rid === rid && this.enCours.s === s))
      .forEach(s => this.file.push({ rid, s }));
    this.erreur = null;
    this.notifier();
    if (!this.enCours) this.boucle();
  },
  async boucle() {
    while (this.file.length) {
      this.enCours = this.file.shift(); this.lu = 0; this.total = 0; this.notifier();
      const { rid, s } = this.enCours;
      const res = await window.api.telecharger(rid, s, urlSourate(recitateur(rid), s));
      if (!res.ok) {
        if (res.erreur !== "annulé") this.erreur = `Sourate ${s} : ${res.erreur}. Vérifiez la connexion.`;
        this.file = []; break;
      }
      this.version++;
    }
    this.enCours = null; this.notifier();
  },
  annuler() { this.file = []; if (window.api) window.api.annulerTelechargement(); },
};
