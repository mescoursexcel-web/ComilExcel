"use strict";
// Page : lecteur audio (récitateurs, réglages d'écoute, téléchargements).

const formatTaille = (o) => o < 1024 * 1024 ? Math.round(o / 1024) + " Ko" : o < 1024 ** 3 ? (o / 1024 / 1024).toFixed(1).replace(".", ",") + " Mo" : (o / 1024 ** 3).toFixed(2).replace(".", ",") + " Go";

PAGES.audio = {
  rubrique: "Écoute", titre: "Lecteur audio Warsh",
  rendre(_p, el) {
    const r = Store.r;
    el.innerHTML = `
    <div class="grille g3">
      <div class="panneau"><h2>${ic("casque")} Récitateur</h2><div id="recs"></div></div>
      <div class="panneau"><h2>${ic("reglages")} Écoute</h2>
        <label class="champ">Vitesse</label><div class="choix" id="vit">${VITESSES.map(v => `<button data-v="${v}" class="${r.vitesse === v ? "actif" : ""}">×${String(v).replace(".", ",")}</button>`).join("")}</div>
        <label class="ligne" style="margin-top:14px;cursor:pointer"><input type="checkbox" id="continu" ${r.lectureContinue ? "checked" : ""}> Lecture continue (enchaîner sur la sourate suivante)</label>
        <label class="ligne" style="margin-top:8px;cursor:pointer"><input type="checkbox" id="suivre" ${r.suivreAudio ? "checked" : ""}> Suivre la récitation (le texte défile, les pages tournent)</label>
        <p class="petit doux" style="margin-top:14px">Les touches multimédias du clavier (lecture, pause, piste suivante) commandent aussi la récitation.</p>
      </div>
      <div class="panneau"><h2>${ic("telecharger")} Écoute hors connexion</h2><div id="dl"></div></div>
    </div>
    <div class="panneau" style="margin-top:16px;padding:0"><h2 style="padding:16px 18px 0">Sourates</h2><div class="liste-lignes" id="lstAudio"></div></div>
    <p class="petit doux">Source audio : mp3quran.net (riwaya Warsh ‘an Nâfi‘). Le suivi verset par verset n'est activé que si le minutage publié compte exactement les versets Warsh de la sourate ; sinon la sourate est lue en entier, sans surlignage.</p>`;

    let telecharges = new Set();
    const dessinerRecs = () => {
      $("#recs", el).innerHTML = RECITATEURS.map(x => `<label class="ligne" style="padding:6px 0;cursor:pointer"><input type="radio" name="rec" value="${x.id}" ${x.id === Store.r.recitateur ? "checked" : ""}><span style="flex:1">${esc(x.nom)}</span><span class="ar doux" style="font-size:16px">${esc(x.nomAr)}</span></label>`).join("");
      $$("input[name=rec]", el).forEach(i => i.onchange = () => {
        Store.reglages({ recitateur: +i.value });
        const e = Lecteur.e;
        if (e.actif) Lecteur.jouer(+i.value, e.s, Math.max(1, e.v), e.repetition);
        maj();
      });
    };
    const dessinerDl = async () => {
      const T = Telechargements, rec = recitateur(Store.r.recitateur);
      const tailleRec = window.api ? await window.api.tailleAudio(rec.id) : 0, tailleTot = window.api ? await window.api.tailleAudio(null) : 0;
      let html = `<p>${telecharges.size} / 114 sourates téléchargées pour <b>${esc(rec.nom)}</b> (${formatTaille(tailleRec)}). Tous récitateurs : ${formatTaille(tailleTot)}.</p>`;
      if (T.enCours) html += `<p class="petit">Téléchargement : ${esc(nomSourate(T.enCours.s))} (${esc(recitateur(T.enCours.rid).nom)})${T.file.length ? " · " + T.file.length + " en attente" : ""}</p><div class="jauge verte"><i style="width:${T.total ? T.lu * 100 / T.total : 5}%"></i></div>`;
      if (T.erreur) html += `<p class="petit" style="color:var(--danger)">${esc(T.erreur)}</p>`;
      html += `<div class="ligne" style="margin-top:12px">${T.enCours ? `<button class="btn" id="annuler">${ic("fermer")} Annuler</button>` : telecharges.size < 114 ? `<button class="btn principal" id="tout">${ic("telecharger")} Tout télécharger</button>` : ""}${telecharges.size ? `<button class="btn danger" id="suppr">${ic("corbeille")} Supprimer les fichiers</button>` : ""}</div>`;
      if (!window.api) html = `<p class="doux">Disponible dans l'application installée.</p>`;
      $("#dl", el).innerHTML = html;
      if ($("#annuler", el)) $("#annuler", el).onclick = () => T.annuler();
      if ($("#tout", el)) $("#tout", el).onclick = () => confirmer("Télécharger tout le Coran ?", `${114 - telecharges.size} sourates de ${rec.nom}. Comptez plusieurs centaines de Mo. L'application doit rester ouverte pendant le téléchargement.`, "Télécharger", () => T.ajouter(rec.id, Array.from({ length: 114 }, (_, i) => i + 1)));
      if ($("#suppr", el)) $("#suppr", el).onclick = () => confirmer("Supprimer les fichiers audio ?", `Les ${telecharges.size} sourates téléchargées de ${rec.nom} seront effacées. Elles resteront écoutables en ligne.`, "Supprimer", async () => { await window.api.supprimerAudio(rec.id, null); maj(); });
    };
    const dessinerListe = () => {
      const T = Telechargements, rec = Store.r.recitateur, e = Lecteur.e;
      $("#lstAudio", el).innerHTML = Coran.sourates.map(s => {
        const enCours = T.enCours && T.enCours.rid === rec && T.enCours.s === s.numero;
        const attente = T.file.some(x => x.rid === rec && x.s === s.numero);
        const ok = telecharges.has(s.numero);
        const joue = e.actif && e.s === s.numero && e.recitateur === rec;
        return `<div data-s="${s.numero}">${numeroEtoile(s.numero)}<div style="flex:1"><b style="${joue ? "color:var(--primaire)" : ""}">${esc(s.nomLat)}</b><div class="petit doux">${s.nb} versets${ok ? " · hors connexion" : ""}</div></div>
          <span class="ar" style="font-size:20px;color:var(--primaire)">${esc(s.nomAr)}</span>
          <button class="btn icone plat jouer" title="Écouter">${ic("lecture")}</button>
          ${!window.api ? "" : enCours ? `<span class="puce or">${T.total ? Math.round(T.lu * 100 / T.total) : 0} %</span>` : attente ? `<span class="puce">en attente</span>` : ok ? `<button class="btn icone plat suppr" title="Téléchargée — supprimer" style="color:var(--primaire)">${ic("coche")}</button>` : `<button class="btn icone plat dl" title="Télécharger">${ic("nuage")}</button>`}</div>`;
      }).join("");
      $$("#lstAudio > div", el).forEach(d => {
        const s = +d.dataset.s;
        d.onclick = () => Lecteur.jouer(Store.r.recitateur, s, 1);
        const dl = $(".dl", d), su = $(".suppr", d);
        if (dl) dl.onclick = (ev) => { ev.stopPropagation(); Telechargements.ajouter(Store.r.recitateur, [s]); };
        if (su) su.onclick = async (ev) => { ev.stopPropagation(); await window.api.supprimerAudio(Store.r.recitateur, s); maj(); };
      });
    };
    const maj = async () => {
      telecharges = new Set(window.api ? await window.api.telecharges(Store.r.recitateur) : []);
      dessinerRecs(); dessinerListe(); dessinerDl();
    };
    $$("#vit button", el).forEach(b => b.onclick = () => { Lecteur.vitesse(+b.dataset.v); $$("#vit button", el).forEach(x => x.classList.toggle("actif", x === b)); });
    $("#continu", el).onchange = (e) => Lecteur.continu(e.target.checked);
    $("#suivre", el).onchange = (e) => Store.reglages({ suivreAudio: e.target.checked });
    let derniereVersion = Telechargements.version, derniereProg = 0;
    const d1 = Telechargements.ecouter((T) => {
      if (T.version !== derniereVersion) { derniereVersion = T.version; maj(); return; }
      if (Date.now() - derniereProg > 400) { derniereProg = Date.now(); dessinerListe(); dessinerDl(); }
    });
    let sAvant = Lecteur.e.s, actifAvant = Lecteur.e.actif;
    const d2 = Lecteur.ecouter((e) => { if (e.s !== sAvant || e.actif !== actifAvant) { sAvant = e.s; actifAvant = e.actif; dessinerListe(); } });
    maj();
    return () => { d1(); d2(); };
  },
};
