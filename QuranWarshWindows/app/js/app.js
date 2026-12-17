"use strict";
// Démarrage, menu latéral, navigation entre les pages, thème.

const MENU = [
  ["Lecture", [["accueil", "accueil", "Accueil"], ["index/0", "liste", "Sourates et juz"], ["mushaf", "mushaf", "Mushaf"], ["recherche", "recherche", "Recherche"]]],
  ["Écoute", [["audio", "casque", "Lecteur audio"]]],
  ["Apprentissage", [["hifz/0", "hifz", "Mémorisation"], ["tajwid", "tajwid", "Tajwid Warsh"]]],
  ["Mon carnet", [["carnet/0", "etoile", "Favoris"], ["carnet/1", "note", "Notes"], ["carnet/2", "signet", "Signets"], ["carnet/3", "historique", "Historique"]]],
  ["Système", [["parametres", "reglages", "Paramètres"]]],
];

let _nettoyage = null;

function aller(route, remplacer = false) {
  const h = "#/" + route;
  if (remplacer) { history.replaceState(null, "", h); afficherRoute(); }
  else if (location.hash === h) afficherRoute();
  else location.hash = h;
}

function routeCourante() {
  const parties = (location.hash.replace(/^#\/?/, "") || "accueil").split("/");
  return { nom: parties[0], params: parties.slice(1) };
}

function afficherRoute() {
  const { nom, params } = routeCourante();
  let page = PAGES[nom];
  if (nom === "mushaf" && !params[0]) params[0] = String(Store.r.dernierMode ? Store.r.dernierePage : 1);
  if (!page) { aller("accueil", true); return; }
  if (typeof _nettoyage === "function") { try { _nettoyage(); } catch {} }
  _nettoyage = null;
  const contenu = $("#contenu");
  contenu.scrollTop = 0;
  contenu.innerHTML = `<div class="page"></div>`;
  $("#rubrique").textContent = page.rubrique;
  $("#titrePage").textContent = typeof page.titre === "function" ? page.titre(params) : page.titre;
  document.title = "AL-QURAN WARSH · " + $("#titrePage").textContent;
  // Entrée active du menu
  const cle = nom === "seance" ? "hifz" : nom === "lecon" ? "tajwid" : nom === "lecture" ? "index" : nom;
  $$(".entree[data-route]").forEach(b => {
    const [n, p] = b.dataset.route.split("/");
    b.classList.toggle("active", n === cle && (n !== "carnet" || p === (params[0] || "0")));
  });
  try { _nettoyage = page.rendre(params, $(".page", contenu)); }
  catch (e) { console.error(e); contenu.innerHTML = `<div class="vide">Une erreur est survenue : ${esc(e.message)}</div>`; }
}

function appliquerTheme() {
  const t = Store.r.theme;
  const sombre = t === "sombre" || (t === "systeme" && matchMedia("(prefers-color-scheme: dark)").matches);
  document.documentElement.dataset.theme = sombre ? "sombre" : "clair";
}

function dessinerMenu() {
  const t = Hifz.tableau();
  $("#nav").innerHTML = MENU.map(([rub, entrees]) => `<div class="rubrique">${rub}</div>` + entrees.map(([route, icone, lib]) =>
    `<button class="entree" data-route="${route}" title="${lib}">${ic(icone)}<span>${lib}</span>${route === "hifz/0" && t.nbDus ? `<em class="pastille">${t.nbDus}</em>` : ""}</button>`).join("")).join("");
  $$(".entree[data-route]").forEach(b => b.onclick = () => aller(b.dataset.route));
  const { nom, params } = routeCourante();
  const cle = nom === "seance" ? "hifz" : nom === "lecon" ? "tajwid" : nom === "lecture" ? "index" : nom;
  $$(".entree[data-route]").forEach(b => { const [n, p] = b.dataset.route.split("/"); b.classList.toggle("active", n === cle && (n !== "carnet" || p === (params[0] || "0"))); });
}

async function demarrer() {
  await Store.charger();
  appliquerTheme();
  matchMedia("(prefers-color-scheme: dark)").addEventListener("change", appliquerTheme);
  const integre = await Coran.charger();
  if (!integre) {
    document.body.innerHTML = `<div style="display:grid;place-items:center;height:100vh;padding:30px;text-align:center"><div><h2>Contrôle d'intégrité échoué</h2><p>Le texte du Coran ne correspond pas à l'empreinte de référence. Il ne sera pas affiché. Réinstallez l'application.</p></div></div>`;
    return;
  }
  $("#etatTexte").innerHTML = ic("bouclier", 14) + "<span>Texte vérifié · 6214 versets</span>";
  $("#reduireMenu .ic-wrap").outerHTML = ic("menu");
  $("#icRecherche").innerHTML = ic("recherche", 16);
  const appli = $("#appli");
  appli.classList.toggle("reduit", !!Store.r.menuReduit);
  $("#reduireMenu").onclick = () => { Store.reglages({ menuReduit: !Store.r.menuReduit }); appli.classList.toggle("reduit", Store.r.menuReduit); };
  const rr = $("#rechercheRapide");
  rr.onkeydown = (e) => { if (e.key === "Enter") aller("recherche/" + encodeURIComponent(rr.value)); };
  rr.oninput = () => { if (routeCourante().nom === "recherche") { const q = $("#q"); if (q) { q.value = rr.value; q.dispatchEvent(new Event("input")); } } };
  document.addEventListener("keydown", (e) => { if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "f") { e.preventDefault(); rr.focus(); rr.select(); } });

  dessinerMenu();
  Store.ecouter(() => { clearTimeout(window._menuMaj); window._menuMaj = setTimeout(dessinerMenu, 300); });
  Lecteur.init();
  Telechargements.init();
  let glisse = false;
  document.addEventListener("pointerdown", (e) => { if (e.target.id === "baPos") glisse = true; });
  document.addEventListener("pointerup", () => { glisse = false; });
  Lecteur.ecouter(() => { if (!glisse) dessinerBarreAudio(); });
  window.addEventListener("hashchange", afficherRoute);
  afficherRoute();
}

demarrer();
