"use strict";
// Pages : accueil, index, lecture, Mushaf, recherche, carnet.

const PAGES = {};

// =============================== ACCUEIL ===============================
PAGES.accueil = {
  rubrique: "Lecture", titre: "Accueil",
  rendre(_p, el) {
    const r = Store.r, t = Hifz.tableau();
    const parJour = Store.pagesParJour();
    const auj = parJour[6], lues = Store.d.pages_lues.length;
    const reussies = Tajwid.ecole.lecons.filter(l => (Tajwid.score(l.id) ?? 0) >= Tajwid.SEUIL).length;
    const s = Coran.sourate(r.derniereSourate);
    const dejaLu = !!r.dernierMode;
    const vj = versetDuJour(_graineCitation);
    const suivante = !dejaLu ? 1 : Math.min(604, r.dernierePage + (r.dernierMode === "mushaf" ? 1 : 0));
    const max = Math.max(1, ...parJour);
    el.innerHTML = `
    <div class="bandeau">${motif("#e3c770")}
      <img src="icone.png" alt="" style="width:92px;height:92px;position:relative">
      <div style="position:relative;flex:1">
        <h2>AL-QURAN WARSH</h2>
        <div class="ar">القرآن الكريم برواية ورش</div>
        <div class="petit" style="opacity:.85">Riwaya Warsh ‘an Nâfi‘ · Mushaf de Médine · texte officiel du Complexe du Roi Fahd</div>
      </div>
      <div style="position:relative;text-align:right">
        <div class="petit" style="opacity:.8">${dejaLu ? "Reprendre ma lecture" : "Commencer la lecture"}</div>
        <div style="font-size:18px;font-weight:600;margin:4px 0">${dejaLu ? (r.dernierMode === "mushaf" ? "Mushaf · page " + r.dernierePage : esc(s.nomLat) + " · verset " + r.dernierVerset) : "Al-Fâtiha"}</div>
        <button class="btn or" id="reprendre">${ic("lecture")} Reprendre</button>
      </div>
    </div>
    <div class="grille g6" style="margin-top:16px">
      ${indic("mushaf", "Pages consultées", `${lues} / 604`, "mushaf/" + (dejaLu ? r.dernierePage : 1))}
      ${indic("coche", "Lecture du jour", `${auj} / ${r.objectifPages}`, "mushaf/" + suivante, true)}
      ${indic("hifz", "Versets mémorisés", t.appris, "hifz")}
      ${indic("repeter", "À réviser aujourd'hui", t.nbDus, "hifz", t.nbDus > 0)}
      ${indic("tajwid", "Leçons de tajwid réussies", `${reussies} / ${Tajwid.ecole.lecons.length}`, "tajwid")}
      ${indic("etoile", "Versets favoris", new Set(Store.d.favoris.map(f => f.sourate * 1000 + f.verset)).size, "carnet/0", true)}
    </div>
    <div class="grille g2" style="margin-top:16px">
      <div class="panneau" style="position:relative;overflow:hidden">
        <h2>${ic("etoile")} Verset à méditer <span class="espace"></span><button class="btn icone plat" id="autreVerset" title="Autre verset">${ic("repeter")}</button></h2>
        <div class="coran" style="font-size:28px;cursor:pointer" id="citation">${esc(vj.texte)}</div>
        <div class="petit doux" style="text-align:right">— ${esc(refLisible(vj))}, page ${vj.page}</div>
      </div>
      <div class="panneau">
        <h2>${ic("historique")} Lecture du jour</h2>
        <div class="ligne"><span>${auj} page(s) aujourd'hui sur un objectif de ${r.objectifPages}</span><span class="espace"></span>
          <button class="btn principal" id="lireSuite">${ic("mushaf")} Lire à partir de la page ${suivante}</button></div>
        <div class="jauge" style="margin:12px 0"><i style="width:${Math.min(100, auj * 100 / r.objectifPages)}%"></i></div>
        <div class="petit doux">Pages lues ces 7 derniers jours</div>
        <div class="graphe-barres" style="margin-top:6px">${parJour.map((n, i) => `<div>${n}<i style="height:${4 + 50 * n / max}px;background:${i === 6 ? "var(--or-vif)" : "var(--primaire)"};opacity:${i === 6 ? 1 : .6}"></i></div>`).join("")}</div>
      </div>
    </div>
    <div class="panneau" style="margin-top:16px">
      <h2>Accès rapides</h2>
      <div class="tuiles">
        ${tuile("liste", "114 sourates", "index/0")}${tuile("grille", "Juz et hizb", "index/1")}${tuile("mushaf", "Mushaf", "mushaf/" + (dejaLu ? r.dernierePage : 1))}
        ${tuile("casque", "Lecteur audio", "audio")}${tuile("hifz", "Mémorisation", "hifz")}${tuile("tajwid", "Tajwid Warsh", "tajwid")}
        ${tuile("recherche", "Recherche", "recherche")}${tuile("etoile", "Mon carnet", "carnet/0")}${tuile("reglages", "Paramètres", "parametres")}
      </div>
    </div>`;
    $("#reprendre").onclick = () => reprendre();
    $("#lireSuite").onclick = () => aller("mushaf/" + suivante);
    $("#autreVerset").onclick = () => { _graineCitation = Date.now(); afficherRoute(); };
    $("#citation").onclick = () => aller(`lecture/${vj.s}/${vj.v}`);
    $$("[data-aller]", el).forEach(b => b.onclick = () => aller(b.dataset.aller));
  },
};
let _graineCitation = null;
function versetDuJour(graine) {
  const liste = Coran.versets.filter(x => x.texte.length >= 45 && x.texte.length <= 230);
  if (graine == null) { const g = jourEpoch(); return liste[Math.floor(aleatoire(g) * liste.length)]; }
  return liste[Math.floor(Math.random() * liste.length)];
}
function aleatoire(g) { let x = Math.sin(g * 9301 + 49297) * 233280; return x - Math.floor(x); }
function indic(icone, libelle, valeur, route, or) {
  return `<div class="panneau indic" data-aller="${route}"><div class="carre ${or ? "or" : ""}">${ic(icone, 20)}</div><div><b>${valeur}</b><span>${esc(libelle)}</span></div></div>`;
}
const tuile = (icone, titre, route) => `<div class="tuile" data-aller="${route}"><div class="rond">${ic(icone, 20)}</div>${esc(titre)}</div>`;
function reprendre() {
  const r = Store.r;
  if (r.dernierMode === "mushaf") aller("mushaf/" + r.dernierePage);
  else if (r.dernierMode === "lecture") aller(`lecture/${r.derniereSourate}/${r.dernierVerset}`);
  else aller("lecture/1/1");
}
function ouvrir(s, v) {
  if (Store.r.modeDefaut === "mushaf") aller("mushaf/" + (Coran.verset(s, v) || Coran.versetsDe(s)[0]).page);
  else aller(`lecture/${s}/${v}`);
}

// =============================== INDEX ===============================
PAGES.index = {
  rubrique: "Lecture", titre: "Sourates, juz et repères",
  rendre([onglet = "0"], el) {
    el.innerHTML = `<div class="onglets">${["Sourates", "Juz", "Repères ۞"].map((t, i) => `<button data-o="${i}" class="${+onglet === i ? "actif" : ""}">${t}</button>`).join("")}</div><div id="corpsIndex"></div>`;
    $$(".onglets button", el).forEach(b => b.onclick = () => aller("index/" + b.dataset.o, true));
    const c = $("#corpsIndex", el);
    if (+onglet === 0) {
      c.innerHTML = `<div class="ligne" style="margin-bottom:12px"><input type="text" id="filtre" placeholder="Nom ou numéro de sourate" style="width:320px"></div><div class="panneau" style="padding:0"><div class="liste-lignes" id="lst"></div></div>`;
      const dessiner = () => {
        const f = $("#filtre", c).value.trim();
        const liste = !f ? Coran.sourates : Normalisation.contientArabe(f)
          ? Coran.sourates.filter(s => Normalisation.arabe(s.nomAr).includes(Normalisation.arabe(f)))
          : Coran.sourates.filter(s => String(s.numero) === f || Normalisation.latin(s.nomLat).replace(/ /g, "").includes(Normalisation.latin(f).replace(/ /g, "")));
        $("#lst", c).innerHTML = liste.map(s => `<div data-s="${s.numero}">${numeroEtoile(s.numero)}<div style="flex:1"><b>${esc(s.nomLat)}</b><div class="petit doux">${s.nb} versets · page ${s.pageDebut} · juz ${s.juzDebut}</div></div><span class="ar" style="font-size:24px;color:var(--primaire)">${esc(s.nomAr)}</span></div>`).join("") || `<div class="vide">Aucune sourate trouvée.</div>`;
        $$("#lst > div[data-s]", c).forEach(d => d.onclick = () => ouvrir(+d.dataset.s, 1));
      };
      $("#filtre", c).oninput = dessiner; dessiner(); $("#filtre", c).focus();
    } else if (+onglet === 1) {
      c.innerHTML = `<div class="panneau" style="padding:0"><div class="liste-lignes">${Coran.debutsJuz.map(x => `<div data-s="${x.s}" data-v="${x.v}">${numeroEtoile(x.juz)}<div style="flex:1"><b>Juz ${x.juz}</b><div class="petit doux">${esc(refLisible(x))} · page ${x.page}</div></div><span class="coran" style="font-size:20px;line-height:1.8">${esc(debutVerset(x, 4))}</span></div>`).join("")}</div></div>`;
      $$("[data-s]", c).forEach(d => d.onclick = () => ouvrir(+d.dataset.s, +d.dataset.v));
    } else {
      const parJuz = {};
      Coran.reperes.forEach(x => (parJuz[x.juz] = parJuz[x.juz] || []).push(x));
      c.innerHTML = `<p class="doux petit">Le signe ۞ marque, dans le texte officiel, les divisions du hizb. Cette liste reprend tous les signes présents dans le Mushaf (${Coran.reperes.length}).</p>` +
        Object.entries(parJuz).map(([j, l]) => `<div class="panneau" style="padding:0;margin-bottom:12px"><h2 style="padding:12px 14px 0">Juz ${j}</h2><div class="liste-lignes">${l.map(x => `<div data-s="${x.s}" data-v="${x.v}"><div style="flex:1">${esc(refLisible(x))} <span class="petit doux">· page ${x.page}</span></div><span class="coran" style="font-size:19px;line-height:1.8">${esc(debutVerset(x, 4))}</span></div>`).join("")}</div></div>`).join("");
      $$("[data-s]", c).forEach(d => d.onclick = () => ouvrir(+d.dataset.s, +d.dataset.v));
    }
  },
};

// =============================== LECTURE ===============================
PAGES.lecture = {
  rubrique: "Lecture",
  titre: ([s]) => `${s}. ${nomSourate(+s)}`,
  rendre([sP, vP], el) {
    const s = Math.min(Math.max(+sP || 1, 1), 114), cible = +vP || 1, so = Coran.sourate(s);
    const versets = Coran.versetsDe(s);
    const r = Store.r;
    el.innerHTML = `
      <div class="ligne" style="margin-bottom:10px">
        <span class="doux">${so.nb} versets · juz ${so.juzDebut} · page ${so.pageDebut}</span><span class="espace"></span>
        <button class="btn" id="ecouter">${ic("casque")} Écouter</button>
        <button class="btn" id="versMushaf">${ic("mushaf")} Mode Mushaf</button>
        <button class="btn icone" id="tMoins" title="Réduire le texte">${ic("texteMoins")}</button>
        <button class="btn icone" id="tPlus" title="Agrandir le texte">${ic("textePlus")}</button>
      </div>
      <div class="panneau" id="texte" style="font-size:${r.tailleLecture}px">
        ${cartouche(s, r.tailleLecture)}
        ${versets.map((x, i) => `<div class="verset ${x.v === cible && cible > 1 ? "cible" : ""}" data-v="${x.v}" id="v${x.v}">
          <div class="coran">${esc(x.texte)}</div>
          <div class="meta"><span>${s}:${x.v}</span>${i === 0 || versets[i - 1].page !== x.page ? `<span class="page">page ${x.page}</span>` : ""}<span class="espace"></span>
          ${Store.note(s, x.v) ? ic("note", 14) : ""}${Store.estFavori(s, x.v) ? `<span style="color:var(--or)">${ic("etoile", 14)}</span>` : ""}</div></div>`).join("")}
        <div class="ligne" style="justify-content:space-between;margin-top:18px">
          ${s > 1 ? `<button class="btn" id="precS">${ic("droite")} ${esc(nomSourate(s - 1))}</button>` : "<span></span>"}
          ${s < 114 ? `<button class="btn principal" id="suivS">${esc(nomSourate(s + 1))} ${ic("gauche")}</button>` : ""}
        </div>
      </div>`;
    $$(".verset", el).forEach(d => d.onclick = () => actionsVerset(Coran.verset(s, +d.dataset.v), { mushaf: true }));
    const taille = (dt) => { Store.reglages({ tailleLecture: Math.min(56, Math.max(18, Store.r.tailleLecture + dt)) }); $("#texte").style.fontSize = Store.r.tailleLecture + "px"; };
    $("#tMoins").onclick = () => taille(-2); $("#tPlus").onclick = () => taille(2);
    $("#ecouter").onclick = () => Lecteur.jouer(Store.r.recitateur, s, Store.r.derniereSourate === s ? Store.r.dernierVerset : 1);
    $("#versMushaf").onclick = () => aller("mushaf/" + ((Store.r.derniereSourate === s && Coran.verset(s, Store.r.dernierVerset)) || versets[0]).page);
    if ($("#precS")) $("#precS").onclick = () => aller(`lecture/${s - 1}/1`);
    if ($("#suivS")) $("#suivS").onclick = () => aller(`lecture/${s + 1}/1`);
    Store.noterPassage(s, cible, (Coran.verset(s, cible) || versets[0]).page, "lecture");

    const conteneur = $("#contenu");
    if (cible > 1) requestAnimationFrame(() => { const t = $("#v" + cible); if (t) conteneur.scrollTop = t.offsetTop - 80; });
    let minuterie = null;
    const surDefilement = () => {
      clearTimeout(minuterie);
      minuterie = setTimeout(() => {
        const haut = conteneur.getBoundingClientRect().top + 70;
        const premier = $$(".verset", el).find(d => d.getBoundingClientRect().bottom > haut);
        if (premier) Store.positionLecture(Coran.verset(s, +premier.dataset.v));
      }, 600);
    };
    conteneur.addEventListener("scroll", surDefilement);
    surDefilement();

    // Récitation : verset surligné, défilement automatique, sourate suivante en lecture continue.
    let dernierV = 0, sourateAudio = Lecteur.e.s;
    const surAudio = (e) => {
      if (e.actif && e.s === s + 1 && sourateAudio === s && Store.r.suivreAudio) { aller(`lecture/${s + 1}/1`); return; }
      sourateAudio = e.s;
      const v = e.actif && e.s === s ? e.v : 0;
      if (v === dernierV) return;
      $$(".verset.recite", el).forEach(d => d.classList.remove("recite"));
      dernierV = v;
      if (!v) return;
      const d = $("#v" + v); if (!d) return;
      d.classList.add("recite");
      if (Store.r.suivreAudio && e.enLecture) {
        const rc = d.getBoundingClientRect(), rcC = conteneur.getBoundingClientRect();
        if (rc.top < rcC.top + 60 || rc.bottom > rcC.bottom - 20) conteneur.scrollTo({ top: d.offsetTop - 90, behavior: "smooth" });
      }
    };
    const desabonner = Lecteur.ecouter(surAudio);
    surAudio(Lecteur.e);
    return () => { conteneur.removeEventListener("scroll", surDefilement); desabonner(); clearTimeout(minuterie); };
  },
};

// =============================== MUSHAF ===============================
PAGES.mushaf = {
  rubrique: "Lecture",
  titre: ([p]) => `Mushaf · page ${p}`,
  rendre([pP], el) {
    let page = Math.min(Math.max(+pP || 1, 1), 604);
    let choisi = null;
    const double = () => el.clientWidth >= 1050;
    const premierePaire = (p) => (p % 2 === 1 ? p : p - 1);   // page impaire à droite, paire à gauche
    const feuille = (p) => {
      if (p < 1 || p > 604) return "";
      const vs = Coran.page(p), r = Store.r;
      let html = "", bloc = [];
      const vider = () => { if (bloc.length) html += `<div class="texte" style="font-size:${r.tailleMushaf}px">${bloc.join(" ")}</div>`; bloc = []; };
      vs.forEach(x => {
        if (x.v === 1) { vider(); html += cartouche(x.s, r.tailleMushaf); }
        bloc.push(`<span class="v" data-s="${x.s}" data-v="${x.v}">${esc(x.texte)}</span>`);
      });
      vider();
      return `<div class="feuille"><div class="interieur"><div class="entete"><span>Juz ${vs[0].juz}</span><span class="ar">${esc(Coran.sourate(vs[0].s).nomAr)}</span></div>${html}<div class="numero"><span>${p}</span></div></div></div>`;
    };
    const dessiner = () => {
      const pages = double() ? [premierePaire(page), premierePaire(page) + 1] : [page];
      $("#feuilles", el).innerHTML = pages.map(feuille).join("");
      $("#titrePage").textContent = `Mushaf · page ${pages.filter(p => p <= 604).join("–")}`;
      $("#numPage", el).value = page;
      $$(".v", el).forEach(sp => sp.onclick = () => {
        choisi = Coran.verset(+sp.dataset.s, +sp.dataset.v);
        $$(".v.choisi", el).forEach(x => x.classList.remove("choisi")); sp.classList.add("choisi");
        actionsVerset(choisi, { lecture: true });
      });
      surAudio(Lecteur.e, true);
      pages.filter(p => p <= 604).forEach(p => Store.positionMushaf(p));
      history.replaceState(null, "", "#/mushaf/" + page);
    };
    const avancer = (dt) => {
      const pas = double() ? 2 : 1;
      const base = double() ? premierePaire(page) : page;
      page = Math.min(Math.max(base + dt * pas, 1), 604);
      dessiner(); $("#contenu").scrollTop = 0;
    };
    el.innerHTML = `
      <div class="ligne" style="margin-bottom:12px">
        <button class="btn" id="pSuiv" title="Page suivante (flèche gauche)">${ic("gauche")} Page suivante</button>
        <button class="btn" id="pPrec" title="Page précédente (flèche droite)">Page précédente ${ic("droite")}</button>
        <span class="petit doux">Aller à la page</span><input type="number" id="numPage" min="1" max="604" style="width:80px">
        <span class="espace"></span>
        <button class="btn" id="ecouterPage">${ic("casque")} Écouter cette page</button>
        <button class="btn" id="signetPage">${ic("signet")} Signet</button>
        <button class="btn" id="versLecture">${ic("liste")} Mode lecture</button>
        <button class="btn icone" id="tMoins" title="Réduire">${ic("texteMoins")}</button>
        <button class="btn icone" id="tPlus" title="Agrandir">${ic("textePlus")}</button>
      </div>
      <div class="mushaf" id="feuilles"></div>`;
    $("#pSuiv").onclick = () => avancer(1);
    $("#pPrec").onclick = () => avancer(-1);
    $("#numPage", el).onchange = (e) => { const p = +e.target.value; if (p >= 1 && p <= 604) { page = p; dessiner(); } };
    $("#ecouterPage").onclick = () => { const x = Coran.page(double() ? premierePaire(page) : page)[0]; Lecteur.jouer(Store.r.recitateur, x.s, x.v); };
    $("#signetPage").onclick = () => { const x = Coran.page(page)[0]; Store.ajouterSignet(`Page ${page} · ${nomSourate(x.s)}`, x); toast("Signet placé sur la page " + page); };
    $("#versLecture").onclick = () => { const x = Coran.page(page)[0]; aller(`lecture/${x.s}/${x.v}`); };
    const taille = (dt) => { Store.reglages({ tailleMushaf: Math.min(44, Math.max(14, Store.r.tailleMushaf + dt)) }); dessiner(); };
    $("#tMoins").onclick = () => taille(-1); $("#tPlus").onclick = () => taille(1);
    const clavier = (e) => {
      if (e.target.tagName === "INPUT" || $("#fenetre").open) return;
      if (e.key === "ArrowLeft") { avancer(1); e.preventDefault(); }
      else if (e.key === "ArrowRight") { avancer(-1); e.preventDefault(); }
    };
    document.addEventListener("keydown", clavier);
    let largeurAvant = double();
    const surTaille = () => { if (double() !== largeurAvant) { largeurAvant = double(); dessiner(); } };
    window.addEventListener("resize", surTaille);

    // Récitation : verset surligné, pages tournées automatiquement.
    let dernierId = 0;
    function surAudio(e, force) {
      const x = e.actif && e.v > 0 ? Coran.verset(e.s, e.v) : null;
      if (!force && (x ? x.id : 0) === dernierId) return;
      dernierId = x ? x.id : 0;
      $$(".v.recite", el).forEach(sp => sp.classList.remove("recite"));
      if (!x) return;
      const sp = $(`.v[data-s="${x.s}"][data-v="${x.v}"]`, el);
      if (sp) sp.classList.add("recite");
      else if (Store.r.suivreAudio && e.enLecture && !force) { page = x.page; dessiner(); }
    }
    const desabonner = Lecteur.ecouter((e) => surAudio(e));
    dessiner();
    return () => { document.removeEventListener("keydown", clavier); window.removeEventListener("resize", surTaille); desabonner(); };
  },
};

// =============================== RECHERCHE ===============================
function rechercher(brut) {
  const q = brut.trim();
  const res = { reference: null, page: null, juz: null, sourates: [], versets: [], total: 0 };
  if (!q) return res;
  const chiffres = q.replace(/[\u0660-\u0669]/g, c => String(c.charCodeAt(0) - 0x660));
  let m;
  if ((m = chiffres.match(/^(\d{1,3})\s*[:.,/ ]\s*(\d{1,3})$/))) { res.reference = Coran.verset(+m[1], +m[2]); res.total = res.reference ? 1 : 0; return res; }
  if ((m = chiffres.match(/^(?:p|page)\s*(\d{1,3})$/i)) && +m[1] >= 1 && +m[1] <= 604) { res.page = +m[1]; res.total = 1; return res; }
  if ((m = chiffres.match(/^(?:juz|jouz|jozz|j)\s*(\d{1,2})$/i)) && +m[1] >= 1 && +m[1] <= 30) { res.juz = +m[1]; res.total = 1; return res; }
  if (/^\d{1,3}$/.test(chiffres)) { const n = +chiffres; res.sourates = Coran.sourates.filter(s => s.numero === n); res.total = res.sourates.length; return res; }
  if (Normalisation.contientArabe(q)) {
    const nq = Normalisation.arabe(q); if (!nq) return res;
    const sq = Normalisation.sansAlif(nq);
    res.sourates = Coran.sourates.filter(s => { const n = Normalisation.arabe(s.nomAr); return n.includes(nq) || Normalisation.sansAlif(n).includes(sq); });
    const trouves = Coran.versets.filter(x => x.recherche.includes(nq) || (sq.length >= 2 && x.rechercheSansAlif.includes(sq)));
    res.versets = trouves.slice(0, 500); res.total = trouves.length;
  } else {
    const lq = Normalisation.latin(q).replace(/ /g, "");
    res.sourates = Coran.sourates.filter(s => Normalisation.latin(s.nomLat).replace(/ /g, "").includes(lq));
    res.total = res.sourates.length;
  }
  return res;
}

PAGES.recherche = {
  rubrique: "Lecture", titre: "Recherche",
  rendre([q = ""], el) {
    q = decodeURIComponent(q);
    el.innerHTML = `<div class="ligne" style="margin-bottom:14px"><input type="text" id="q" style="flex:1;font-size:16px;padding:10px 14px" placeholder="Mot arabe, nom de sourate, 36, 2:255, page 293, juz 30…" value="${esc(q)}"></div><div id="res"></div>`;
    const dessiner = () => {
      const v = $("#q", el).value, r = rechercher(v), c = $("#res", el);
      $("#rechercheRapide").value = v;
      if (!v.trim()) {
        c.innerHTML = `<div class="panneau"><h2>Exemples</h2><ul class="doux" style="line-height:2">
          <li><span class="ar" style="font-size:20px">الرحمن</span> — un mot ou une expression en arabe (sans voyelles)</li>
          <li>Baqarah, Yasin — nom d'une sourate</li><li>36 — numéro de sourate</li><li>2:255 — sourate et verset</li>
          <li>page 293 — page du Mushaf</li><li>juz 30 — début d'un juz</li></ul>
          <p class="petit doux">La recherche ignore les voyelles, les signes de lecture et les variantes de l'alif : « العالمين » retrouve « العلمين ».</p></div>`;
        return;
      }
      let html = "";
      if (r.reference) html += `<div class="panneau indic" data-go="lecture/${r.reference.s}/${r.reference.v}"><div class="carre">${ic("liste")}</div><b style="font-size:16px">Verset ${esc(refLisible(r.reference))}</b></div>`;
      if (r.page) html += `<div class="panneau indic" data-go="mushaf/${r.page}"><div class="carre">${ic("mushaf")}</div><b style="font-size:16px">Page ${r.page} du Mushaf</b></div>`;
      if (r.juz) { const x = Coran.debutsJuz[r.juz - 1]; html += `<div class="panneau indic" data-go="${Store.r.modeDefaut === "mushaf" ? "mushaf/" + x.page : `lecture/${x.s}/${x.v}`}"><div class="carre">${ic("grille")}</div><b style="font-size:16px">Juz ${r.juz} — ${esc(refLisible(x))}</b></div>`; }
      if (r.sourates.length) html += `<h3>Sourates</h3><div class="panneau" style="padding:0"><div class="liste-lignes">${r.sourates.map(s => `<div data-s="${s.numero}">${numeroEtoile(s.numero)}<b style="flex:1">${esc(s.nomLat)}</b><span class="ar" style="font-size:22px;color:var(--primaire)">${esc(s.nomAr)}</span></div>`).join("")}</div></div>`;
      if (r.versets.length) html += `<h3>Versets : ${r.total}${r.total > r.versets.length ? " (500 premiers affichés)" : ""}</h3><div class="panneau" style="padding:0">${r.versets.map(x => `<div class="verset" data-id="${x.id}"><div class="meta"><span style="color:var(--or)">${esc(refLisible(x))} · page ${x.page} · juz ${x.juz}</span></div><div class="coran" style="font-size:24px">${esc(x.texte)}</div></div>`).join("")}</div>`;
      if (!r.total) html += `<div class="vide">Aucun résultat.</div>`;
      c.innerHTML = html;
      $$("[data-go]", c).forEach(d => d.onclick = () => aller(d.dataset.go));
      $$("[data-s]", c).forEach(d => d.onclick = () => ouvrir(+d.dataset.s, 1));
      $$("[data-id]", c).forEach(d => d.onclick = () => actionsVerset(Coran.versets[+d.dataset.id - 1], { lecture: true, mushaf: true }));
    };
    let minuterie;
    $("#q", el).oninput = () => { clearTimeout(minuterie); minuterie = setTimeout(dessiner, 220); };
    dessiner();
    const champ = $("#q", el); champ.focus(); champ.setSelectionRange(champ.value.length, champ.value.length);
  },
};

// =============================== CARNET ===============================
PAGES.carnet = {
  rubrique: "Mon carnet", titre: "Favoris, notes, signets et historique",
  rendre([onglet = "0"], el) {
    const o = +onglet, d = Store.d;
    const nbFav = new Set(d.favoris.map(f => f.sourate * 1000 + f.verset)).size;
    el.innerHTML = `<div class="onglets">${[`Favoris (${nbFav})`, `Notes (${d.notes.length})`, `Signets (${d.signets.length})`, "Historique"].map((t, i) => `<button data-o="${i}" class="${o === i ? "actif" : ""}">${t}</button>`).join("")}</div><div id="corpsCarnet"></div>`;
    $$(".onglets button", el).forEach(b => b.onclick = () => aller("carnet/" + b.dataset.o, true));
    const c = $("#corpsCarnet", el);
    const rafraichir = () => afficherRoute();
    if (o === 0) {
      const cols = [...new Set(d.favoris.map(f => f.collection))];
      let filtre = sessionStorage.getItem("filtreFav") || "";
      if (filtre && !cols.includes(filtre)) filtre = "";
      const vus = new Set(), liste = [];
      d.favoris.filter(f => !filtre || f.collection === filtre).forEach(f => { const k = f.sourate * 1000 + f.verset; if (!vus.has(k)) { vus.add(k); liste.push(f); } });
      c.innerHTML = (cols.length > 1 ? `<div class="ligne" style="margin-bottom:12px"><button class="btn ${!filtre ? "principal" : ""}" data-f="">Toutes</button>${cols.map(x => `<button class="btn ${filtre === x ? "principal" : ""}" data-f="${esc(x)}">${esc(x)}</button>`).join("")}</div>` : "") +
        (liste.length ? `<div class="panneau" style="padding:0">${liste.map(f => { const x = Coran.verset(f.sourate, f.verset); return `<div class="verset" data-s="${f.sourate}" data-v="${f.verset}"><div class="meta"><span style="color:var(--or)">${esc(refLisible(x))} · ${esc(Store.collectionsDe(f.sourate, f.verset).join(" · "))}</span><span class="espace"></span><button class="btn icone plat suppr" title="Retirer">${ic("corbeille", 16)}</button></div><div class="coran" style="font-size:24px">${esc(x.texte)}</div></div>`; }).join("")}</div>`
          : `<div class="vide">${ic("etoile", 32)}<p>Aucun favori. Cliquez sur un verset puis « Ajouter aux favoris ».</p></div>`);
      $$("[data-f]", c).forEach(b => b.onclick = () => { sessionStorage.setItem("filtreFav", b.dataset.f); rafraichir(); });
      $$(".verset", c).forEach(v => {
        v.onclick = () => actionsVerset(Coran.verset(+v.dataset.s, +v.dataset.v), { lecture: true, mushaf: true });
        $(".suppr", v).onclick = (e) => { e.stopPropagation(); const s = +v.dataset.s, n = +v.dataset.v; Store.definirFavoris(s, n, filtre ? Store.collectionsDe(s, n).filter(x => x !== filtre) : []); rafraichir(); };
      });
    } else if (o === 1) {
      c.innerHTML = d.notes.length ? `<div class="panneau" style="padding:0">${d.notes.map((n, i) => { const x = Coran.verset(n.sourate, n.verset); return `<div class="verset" data-i="${i}"><div class="meta"><span style="color:var(--or)">${esc(refLisible(x))}</span><span>${dateCourte(n.date)}</span><span class="espace"></span><button class="btn icone plat suppr" title="Supprimer la note">${ic("corbeille", 16)}</button></div><div class="coran" style="font-size:20px">${esc(debutVerset(x, 8))}</div><div style="white-space:pre-wrap">${esc(n.texte)}</div></div>`; }).join("")}</div>`
        : `<div class="vide">${ic("note", 32)}<p>Aucune note. Cliquez sur un verset puis « Ajouter une note ».</p></div>`;
      $$(".verset", c).forEach(v => {
        const n = d.notes[+v.dataset.i];
        v.onclick = () => dialogueNote(Coran.verset(n.sourate, n.verset));
        $(".suppr", v).onclick = (e) => { e.stopPropagation(); confirmer("Supprimer la note ?", "La note sera définitivement effacée.", "Supprimer", () => { Store.definirNote(n.sourate, n.verset, ""); rafraichir(); }); };
      });
    } else if (o === 2) {
      c.innerHTML = d.signets.length ? `<div class="panneau" style="padding:0"><div class="liste-lignes">${d.signets.map((sg, i) => `<div data-i="${i}">${ic("signet")}<div style="flex:1"><b>${esc(sg.nom)}</b><div class="petit doux">${esc(nomSourate(sg.sourate))} ${sg.sourate}:${sg.verset} · page ${sg.page} · ${dateCourte(sg.date)}</div></div><button class="btn lect">${ic("liste")} Lecture</button><button class="btn musf">${ic("mushaf")} Mushaf</button><button class="btn icone danger suppr" title="Supprimer">${ic("corbeille", 16)}</button></div>`).join("")}</div></div>`
        : `<div class="vide">${ic("signet", 32)}<p>Aucun signet. Placez-en un depuis un verset ou depuis une page du Mushaf.</p></div>`;
      $$("[data-i]", c).forEach(r => {
        const sg = d.signets[+r.dataset.i];
        r.onclick = () => aller("mushaf/" + sg.page);
        $(".lect", r).onclick = (e) => { e.stopPropagation(); aller(`lecture/${sg.sourate}/${sg.verset}`); };
        $(".musf", r).onclick = (e) => { e.stopPropagation(); aller("mushaf/" + sg.page); };
        $(".suppr", r).onclick = (e) => { e.stopPropagation(); confirmer("Supprimer le signet ?", sg.nom, "Supprimer", () => { Store.supprimerSignet(+r.dataset.i); rafraichir(); }); };
      });
    } else {
      c.innerHTML = (d.historique.length ? `<div class="ligne" style="margin-bottom:12px"><span class="espace"></span><button class="btn danger" id="effacer">${ic("corbeille")} Effacer l'historique</button></div><div class="panneau" style="padding:0"><div class="liste-lignes">${d.historique.map((h, i) => `<div data-i="${i}">${ic(h.mode === "mushaf" ? "mushaf" : "liste")}<div style="flex:1"><b>${h.mode === "mushaf" ? "Mushaf · page " + h.page : esc(nomSourate(h.sourate)) + " (lecture)"}</b><div class="petit doux">${esc(nomSourate(h.sourate))} ${h.sourate}:${h.verset} · ${dateCourte(h.date)}</div></div><span class="ar" style="font-size:20px;color:var(--primaire)">${esc(Coran.sourate(h.sourate).nomAr)}</span></div>`).join("")}</div></div>`
        : `<div class="vide">${ic("historique", 32)}<p>L'historique de lecture est vide.</p></div>`);
      $$("[data-i]", c).forEach(r => { const h = d.historique[+r.dataset.i]; r.onclick = () => aller(h.mode === "mushaf" ? "mushaf/" + h.page : `lecture/${h.sourate}/${h.verset}`); });
      if ($("#effacer", c)) $("#effacer", c).onclick = () => confirmer("Effacer l'historique ?", "Les favoris, notes et signets sont conservés.", "Effacer", () => { Store.d.historique = []; Store.sauver(); rafraichir(); });
    }
  },
};
