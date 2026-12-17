"use strict";
// Outils d'interface communs : échappement, notifications, fenêtres, éléments décoratifs, actions sur un verset.

const esc = (t) => String(t ?? "").replace(/[&<>"']/g, c => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
const $ = (sel, el = document) => el.querySelector(sel);
const $$ = (sel, el = document) => [...el.querySelectorAll(sel)];
const nomSourate = (s) => Coran.sourate(s).nomLat;
const refLisible = (x) => `${nomSourate(x.s)} ${x.s}:${x.v}`;
const dateCourte = (ms) => new Date(ms).toLocaleString("fr-FR", { dateStyle: "medium", timeStyle: "short" });

function toast(texte) {
  const t = document.createElement("div");
  t.className = "toast";
  t.innerHTML = ic("coche") + esc(texte);
  $("#toasts").appendChild(t);
  setTimeout(() => t.remove(), 3200);
}

/** Ouvre une fenêtre. boutons : [{ texte, classe, action (renvoie false pour garder la fenêtre ouverte) }]. */
function fenetre(titre, corpsHtml, boutons = [{ texte: "Fermer" }], init) {
  const d = $("#fenetre");
  d.innerHTML = `<div class="tete">${esc(titre)}</div><div class="corps">${corpsHtml}</div><div class="pied"></div>`;
  const pied = $(".pied", d);
  boutons.forEach(b => {
    const el = document.createElement("button");
    el.className = "btn " + (b.classe || "");
    el.innerHTML = (b.icone ? ic(b.icone) : "") + esc(b.texte);
    el.onclick = () => { const r = b.action ? b.action(d) : undefined; if (r !== false) d.close(); };
    pied.appendChild(el);
  });
  if (!boutons.length) pied.remove();
  d.showModal();
  if (init) init(d);
  return d;
}
const fermerFenetre = () => $("#fenetre").close();

function confirmer(titre, texte, libelle, action) {
  fenetre(titre, `<p>${esc(texte)}</p>`, [{ texte: "Annuler" }, { texte: libelle, classe: "principal", action }]);
}

/** Motif géométrique (étoiles à huit branches) en arrière-plan. */
function motif(couleur = "#c9a227", pas = 46) {
  const r = pas * 0.32, pts = [];
  for (let k = 0; k < 16; k++) { const rr = k % 2 ? r * 0.8 : r, a = Math.PI / 8 * k - Math.PI / 2; pts.push(`${(pas / 2 + rr * Math.cos(a)).toFixed(1)},${(pas / 2 + rr * Math.sin(a)).toFixed(1)}`); }
  const id = "m" + Math.random().toString(36).slice(2, 8);
  return `<svg class="motif" width="100%" height="100%"><defs><pattern id="${id}" width="${pas}" height="${pas}" patternUnits="userSpaceOnUse"><polygon points="${pts.join(" ")}" fill="none" stroke="${couleur}" stroke-width="1.2"/></pattern></defs><rect width="100%" height="100%" fill="url(#${id})"/></svg>`;
}

function etoileSvg() {
  const pts = [];
  for (let k = 0; k < 16; k++) { const rr = k % 2 ? 13.6 : 17, a = Math.PI / 8 * k - Math.PI / 2; pts.push(`${(18 + rr * Math.cos(a)).toFixed(1)},${(18 + rr * Math.sin(a)).toFixed(1)}`); }
  return `<svg viewBox="0 0 36 36"><polygon points="${pts.join(" ")}" fill="none" stroke="currentColor" stroke-width="1.3"/></svg>`;
}
const numeroEtoile = (n) => `<span class="numero-etoile">${etoileSvg()}<span>${n}</span></span>`;

/** Cartouche de sourate (et basmala, sauf pour At-Tawba). */
function cartouche(s, taille, basmala = true) {
  const so = Coran.sourate(s);
  return `<div class="cartouche" style="font-size:${taille * 0.9}px">${motif()}<span class="petit doux">${so.nb} versets</span><span class="ar">سُورَةُ ${esc(so.nomAr)}</span><span class="petit doux">n° ${s}</span></div>` +
    (basmala && s !== 9 ? `<div class="coran basmala" style="font-size:${taille}px">${esc(Coran.basmala)}</div>` : "");
}

const texteAPartager = (x) => `${x.texte}\n\n— Sourate ${nomSourate(x.s)} (${Coran.sourate(x.s).nomAr}), verset ${x.v} · page ${x.page}\nRiwaya Warsh ‘an Nâfi‘ · AL-QURAN WARSH`;
function copierTexte(t) { navigator.clipboard.writeText(t).then(() => toast("Copié dans le presse-papiers")); }

// ---------- Actions sur un verset ----------
function actionsVerset(x, options = {}) {
  const fav = Store.estFavori(x.s, x.v), note = Store.note(x.s, x.v);
  const actions = [
    ["lecture", "Écouter à partir de ce verset", () => { Lecteur.jouer(Store.r.recitateur, x.s, x.v); }],
    ["casque", "Écouter ce verset seul", () => { Lecteur.jouer(Store.r.recitateur, x.s, x.v, repetition(x.s, x.v, x.v, 1)); }],
    ["repeter", "Répéter ce verset ou une plage…", () => setTimeout(() => dialogueRepetition(x.s, x.v, null, rep => Lecteur.jouer(Store.r.recitateur, rep.s, rep.de, rep)), 0)],
    ["etoile", fav ? "Gérer les favoris" : "Ajouter aux favoris", () => setTimeout(() => dialogueFavoris(x), 0)],
    ["note", note ? "Modifier ma note" : "Ajouter une note", () => setTimeout(() => dialogueNote(x), 0)],
    ["signet", "Placer un signet ici", () => setTimeout(() => dialogueSignet(x), 0)],
    ["copier", "Copier le verset avec sa référence", () => copierTexte(texteAPartager(x))],
  ];
  if (options.lecture) actions.push(["liste", "Ouvrir en mode lecture", () => aller(`lecture/${x.s}/${x.v}`)]);
  if (options.mushaf) actions.push(["mushaf", `Voir dans le Mushaf (page ${x.page})`, () => aller(`mushaf/${x.page}`)]);
  const corps = `<div class="petit doux">${esc(refLisible(x))} · page ${x.page} · juz ${x.juz}</div>
    <div class="coran" style="font-size:24px;max-height:140px;overflow:auto;margin:8px 0 10px">${esc(x.texte)}</div>
    ${actions.map((a, i) => `<button class="action" data-i="${i}">${ic(a[0])}<span>${esc(a[1])}</span></button>`).join("")}`;
  fenetre("Verset " + x.s + ":" + x.v, corps, [{ texte: "Fermer" }], d => {
    $$(".action", d).forEach(b => b.onclick = () => { d.close(); actions[+b.dataset.i][2](); });
  });
}

function dialogueFavoris(x) {
  const deja = new Set(Store.collectionsDe(x.s, x.v));
  const choix = new Set(deja.size ? deja : ["Favoris"]);
  const corps = `<label class="champ">Collections</label><div class="ligne" id="cols"></div>
    <label class="champ">Nouvelle collection (facultatif)</label><input type="text" id="nouvelle" style="width:100%">`;
  fenetre("Favoris · " + x.s + ":" + x.v, corps, [
    ...(deja.size ? [{ texte: "Retirer de tout", classe: "danger", action: () => { Store.definirFavoris(x.s, x.v, []); toast("Retiré des favoris"); } }] : []),
    { texte: "Annuler" },
    { texte: "Enregistrer", classe: "principal", icone: "coche", action: d => {
      const n = $("#nouvelle", d).value.trim(); if (n) choix.add(n);
      Store.definirFavoris(x.s, x.v, [...choix]); toast("Favoris enregistrés");
    } },
  ], d => {
    const dessiner = () => {
      $("#cols", d).innerHTML = Store.collections().map(c => `<button class="btn ${choix.has(c) ? "principal" : ""}" data-c="${esc(c)}">${esc(c)}</button>`).join("");
      $$("#cols button", d).forEach(b => b.onclick = () => { const c = b.dataset.c; choix.has(c) ? choix.delete(c) : choix.add(c); dessiner(); });
    };
    dessiner();
  });
}

function dialogueNote(x) {
  const n = Store.note(x.s, x.v);
  fenetre("Note personnelle · " + x.s + ":" + x.v, `<textarea id="texteNote" rows="6" style="width:100%">${esc(n ? n.texte : "")}</textarea>`, [
    { texte: "Annuler" },
    { texte: "Enregistrer", classe: "principal", icone: "coche", action: d => { const t = $("#texteNote", d).value; Store.definirNote(x.s, x.v, t); toast(t.trim() ? "Note enregistrée" : "Note supprimée"); } },
  ], d => $("#texteNote", d).focus());
}

function dialogueSignet(x) {
  fenetre("Nouveau signet", `<label class="champ">Nom du signet</label><input type="text" id="nomSignet" style="width:100%" value="${esc(refLisible(x))}">`, [
    { texte: "Annuler" },
    { texte: "Placer le signet", classe: "principal", icone: "signet", action: d => { Store.ajouterSignet($("#nomSignet", d).value.trim() || refLisible(x), x); toast("Signet placé"); } },
  ]);
}

/** Répétition d'un verset ou d'une plage : 1, 3, 5, 10 fois ou en boucle. */
function dialogueRepetition(s, v, actuelle, valider, opts = {}) {
  const nb = Coran.sourate(s).nb;
  let de = actuelle ? actuelle.de : v, a = actuelle ? actuelle.a : v, fois = actuelle ? actuelle.fois : 3;
  const corps = `<div class="petit doux">${esc(nomSourate(s))}</div><h3 id="plage" style="margin:6px 0"></h3>
    ${nb > 1 ? `<label class="champ">Premier verset</label><input type="range" id="de" min="1" max="${nb}" value="${de}">
    <label class="champ">Dernier verset</label><input type="range" id="a" min="1" max="${nb}" value="${a}">` : ""}
    <label class="champ">Nombre de fois</label><div class="choix" id="fois">${[1, 3, 5, 10, 0].map(n => `<button data-n="${n}">${n === 0 ? "∞" : n}</button>`).join("")}</div>`;
  fenetre("Répétition", corps, [
    ...(actuelle ? [{ texte: "Arrêter la répétition", action: () => valider(null) }] : []),
    { texte: "Annuler" },
    { texte: "Répéter", classe: "principal", icone: "repeter", action: () => valider(repetition(s, de, a, fois, opts)) },
  ], d => {
    const maj = () => { $("#plage", d).textContent = `Du verset ${de} au verset ${a}`; $$("#fois button", d).forEach(b => b.classList.toggle("actif", +b.dataset.n === fois)); };
    if (nb > 1) {
      $("#de", d).oninput = e => { de = +e.target.value; if (a < de) { a = de; $("#a", d).value = a; } maj(); };
      $("#a", d).oninput = e => { a = +e.target.value; if (de > a) { de = a; $("#de", d).value = de; } maj(); };
    }
    $$("#fois button", d).forEach(b => b.onclick = () => { fois = +b.dataset.n; maj(); });
    maj();
  });
}

// ---------- Barre audio (en bas de toutes les pages) ----------
function dessinerBarreAudio() {
  const e = Lecteur.e, b = $("#barreAudio");
  b.classList.toggle("visible", e.actif);
  if (!e.actif) { b.innerHTML = ""; return; }
  const dur = e.duree || 1, mn = (ms) => { const s = Math.max(0, Math.floor(ms / 1000)); return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, "0")}`; };
  const m = e.minutage;
  let msg = "";
  if (e.erreur) msg = `<div class="msg err">${esc(e.erreur)}</div>`;
  else if (m.etat === "refuse" || (m.etat === "absent" && e.enLecture)) msg = `<div class="msg">Suivi verset par verset indisponible avec ce récitateur pour cette sourate${m.raison ? " (" + esc(m.raison) + ")" : ""} : écoute de la sourate entière.</div>`;
  b.innerHTML = `
    <div class="titre"><b>${esc(nomSourate(e.s))} · ${e.v > 0 ? "verset " + e.v : "début"}</b>
      <span class="petit doux">${esc(recitateur(e.recitateur).nom)}${e.horsLigne ? " · hors connexion" : ""}${e.repetition ? " · " + esc(libelleRepetition(e.repetition)) : ""}</span>${msg}</div>
    <button class="btn plat" id="baVitesse" title="Vitesse">×${String(e.vitesse).replace(".", ",")}</button>
    <button class="btn icone plat" id="baPrec" title="Verset précédent">${ic("precedent")}</button>
    <button class="lire" id="baLire" title="${e.enLecture ? "Pause" : "Lecture"}">${ic(e.enLecture ? "pause" : "lecture", 20)}</button>
    <button class="btn icone plat" id="baSuiv" title="Verset suivant">${ic("suivant")}</button>
    <button class="btn icone plat" id="baRep" title="Répétition" ${Lecteur.synchronise ? "" : "disabled"} style="${e.repetition ? "color:var(--or)" : ""}">${ic("repeter")}</button>
    <div class="progression"><span>${mn(e.pos)}</span><input type="range" id="baPos" min="0" max="${Math.round(dur)}" value="${Math.round(e.pos)}"><span>${mn(e.duree)}</span></div>
    <button class="btn icone plat" id="baFermer" title="Arrêter l'écoute">${ic("fermer")}</button>`;
  $("#baLire").onclick = () => Lecteur.basculer();
  $("#baPrec").onclick = () => Lecteur.precedent();
  $("#baSuiv").onclick = () => Lecteur.suivant();
  $("#baFermer").onclick = () => Lecteur.arreter();
  $("#baVitesse").onclick = () => { const i = VITESSES.indexOf(e.vitesse); Lecteur.vitesse(VITESSES[(i + 1) % VITESSES.length]); };
  $("#baRep").onclick = () => dialogueRepetition(e.s, Math.max(1, e.v), e.repetition, rep => Lecteur.repeter(rep));
  $("#baPos").onchange = (ev) => Lecteur.allerA(+ev.target.value);
}
let _dernierDessinBarre = 0;
function surLecteur() {
  // La barre est redessinée au plus 4 fois par seconde (sauf changement d'état important).
  const now = Date.now();
  if (now - _dernierDessinBarre > 250 || document.activeElement?.id !== "baPos") { _dernierDessinBarre = now; dessinerBarreAudio(); }
}
