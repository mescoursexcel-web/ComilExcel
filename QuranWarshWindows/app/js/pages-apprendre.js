"use strict";
// Pages : mémorisation (hifz), séance, école de tajwid, leçon, paramètres.

const libPassage = (p) => `${nomSourate(p.s)} ` + (p.de === p.a ? `${p.s}:${p.de}` : `${p.s}:${p.de}–${p.a}`);
const routeSeance = (p, type) => `seance/${p.s}/${p.de}/${p.a}/${type}`;

// =============================== MÉMORISATION ===============================
PAGES.hifz = {
  rubrique: "Apprentissage", titre: "Mémorisation (hifz)",
  rendre([onglet = "0"], el) {
    const o = +onglet, t = Hifz.tableau(), r = Store.r;
    el.innerHTML = `<div class="onglets">${["Aujourd'hui", "Progression", "Historique", "Programme"].map((x, i) => `<button data-o="${i}" class="${o === i ? "actif" : ""}">${x}</button>`).join("")}</div><div id="ch"></div>`;
    $$(".onglets button", el).forEach(b => b.onclick = () => aller("hifz/" + b.dataset.o, true));
    const c = $("#ch", el);
    if (o === 0) {
      const cibleRev = Math.max(1, Math.min(r.hifzRevisionsParJour, t.nbDus + t.revisesAuj));
      const max = Math.max(1, ...t.nouveaux.map((n, i) => n + t.revises[i]));
      c.innerHTML = `
      <div class="grille g2">
        <div class="panneau"><h2>${ic("coche")} Objectifs du jour</h2>
          ${jauge("Nouveaux versets", t.nouveauxAuj, r.hifzVersetsParJour)}${jauge("Versets révisés", t.revisesAuj, cibleRev)}
          <p class="petit doux">Cette semaine : ${t.nouveaux.reduce((a, b) => a + b, 0)} / ${r.hifzVersetsParJour * 7} nouveaux versets, ${t.revises.reduce((a, b) => a + b, 0)} révisés</p>
          <div class="graphe-barres">${t.nouveaux.map((n, i) => `<div><i style="height:${40 * t.revises[i] / max}px;background:var(--primaire);opacity:.5"></i><i style="height:${2 + 40 * n / max}px;background:var(--or-vif)"></i></div>`).join("")}</div>
          <p class="petit"><span style="color:var(--or)">■</span> nouveaux &nbsp; <span style="color:var(--primaire)">■</span> révisés</p>
        </div>
        <div class="panneau" style="background:var(--primaire-c)"><h2>${ic("hifz")} Apprendre la suite</h2>
          ${t.prochain ? `<p><b>${esc(libPassage(t.prochain))}</b> · ${t.prochain.a - t.prochain.de + 1} verset(s)</p><div class="coran" style="font-size:24px">${esc(debutVerset(Coran.verset(t.prochain.s, t.prochain.de), 8))}</div>
            <div class="ligne" style="margin-top:10px"><button class="btn principal" id="commencer">${ic("lecture")} Commencer</button><button class="btn" id="modifier">Modifier le passage</button></div>`
          : `<p>${t.termine ? "Programme terminé, alhamdulillah ! Choisissez un nouveau programme ou continuez vos révisions." : "Choisissez un programme dans l'onglet « Programme »."}</p>`}
        </div>
      </div>
      <div class="panneau" style="margin-top:16px;padding:0"><h2 style="padding:16px 18px 0">${t.nbDus ? `Révisions du jour : ${t.nbDus} versets` : "Révisions du jour : rien à réviser"}</h2>
        <div class="liste-lignes">${t.dus.map((p, i) => `<div data-i="${i}">${ic("repeter")}<div style="flex:1"><b>${esc(libPassage(p))}</b><div class="coran" style="font-size:19px;line-height:1.8">${esc(debutVerset(Coran.verset(p.s, p.de), 5))}</div></div><button class="btn">Réviser</button></div>`).join("")}</div></div>
      <div style="margin-top:12px"><button class="btn" id="choisir">${ic("plus")} Choisir un autre passage</button></div>`;
      if ($("#commencer", c)) { $("#commencer", c).onclick = () => aller(routeSeance(t.prochain, "nouveau")); $("#modifier", c).onclick = () => dialogueChoixPassage(t.prochain); }
      $$("[data-i]", c).forEach(d => d.onclick = () => aller(routeSeance(t.dus[+d.dataset.i], "revision")));
      $("#choisir", c).onclick = () => dialogueChoixPassage({ s: 1, de: 1, a: 1 });
    } else if (o === 1) {
      c.innerHTML = `<div class="panneau"><h2>Tableau de bord</h2>
        <p>${t.appris} versets appris sur 6214 · ${t.solides} bien ancrés</p><div class="jauge"><i style="width:${t.appris * 100 / 6214}%"></i></div>
        <p>${t.completes.length} sourates entièrement apprises${t.completes.length ? " : <span class='doux'>" + t.completes.map(nomSourate).map(esc).join(", ") + "</span>" : ""}</p>
        <p class="petit doux">« Bien ancré » : verset récité correctement lors de ${Revision.SOLIDE} révisions espacées successives.</p></div>
        <div class="panneau" style="margin-top:16px;padding:0"><div class="liste-lignes">${Coran.sourates.map(s => { const n = t.parSourate[s.numero] || 0; return `<div data-s="${s.numero}">${numeroEtoile(s.numero)}<div style="flex:1"><div class="ligne"><span style="flex:1">${esc(s.nomLat)}</span><span class="petit" style="color:${n >= s.nb ? "var(--or)" : "var(--texte-3)"}">${n} / ${s.nb}</span></div><div class="jauge ${n >= s.nb ? "" : "verte"}" style="height:5px"><i style="width:${n * 100 / s.nb}%"></i></div></div></div>`; }).join("")}</div></div>`;
      $$("[data-s]", c).forEach(d => d.onclick = () => dialogueChoixPassage({ s: +d.dataset.s, de: 1, a: Coran.sourate(+d.dataset.s).nb }));
    } else if (o === 2) {
      const sc = Store.d.hifz_sessions;
      c.innerHTML = sc.length ? `<div class="panneau" style="padding:0"><div class="liste-lignes">${sc.slice(0, 500).map(x => `<div>${ic(x.type === "nouveau" ? "hifz" : "repeter")}<div style="flex:1"><b>${x.type === "nouveau" ? "Apprentissage" : "Révision"} · ${esc(libPassage({ s: x.sourate, de: x.de, a: x.a }))}</b><div class="petit doux">${dateCourte(x.date)}</div></div><span class="puce ${x.note === 2 ? "vert" : x.note === 1 ? "or" : "rouge"}">${x.note === 2 ? "Bien" : x.note === 1 ? "Hésitant" : "À revoir"}</span></div>`).join("")}</div></div>`
        : `<div class="vide">${ic("historique", 32)}<p>Aucune séance pour l'instant.</p></div>`;
    } else {
      const progs = [["amma", "Al-Fâtiha, puis Juz ‘Amma à rebours (An-Nâs → An-Naba') et la suite"], ["fin", "De la dernière sourate à la première (114 → 1)"], ["debut", "Dans l'ordre du Mushaf (1 → 114)"], ["choix", "Mes sourates (liste personnalisée)"]];
      c.innerHTML = `<div class="grille g2">
        <div class="panneau"><h2>Ordre d'apprentissage</h2>${progs.map(([k, l]) => `<label class="ligne" style="padding:5px 0;cursor:pointer"><input type="radio" name="prog" value="${k}" ${r.hifzProgramme === k ? "checked" : ""}> ${esc(l)}</label>`).join("")}
          <div id="choixListe" style="${r.hifzProgramme === "choix" ? "" : "display:none"}"><label class="champ">Numéros des sourates, dans l'ordre (ex. 1, 67, 36, 18)</label><input type="text" id="choix" style="width:100%" value="${esc(r.hifzChoix)}"><p class="petit doux" id="noms"></p></div></div>
        <div class="panneau"><h2>Objectifs</h2>
          <label class="champ">Nouveaux versets par jour : <span id="lNv">${r.hifzVersetsParJour}</span> (<span id="lNs">${r.hifzVersetsParJour * 7}</span> par semaine)</label><input type="range" id="nv" min="1" max="20" value="${r.hifzVersetsParJour}">
          <label class="champ">Révisions par jour (au plus) : <span id="lRv">${r.hifzRevisionsParJour}</span> versets</label><input type="range" id="rv" min="5" max="100" step="5" value="${r.hifzRevisionsParJour}">
          <label class="champ">Répétitions audio de chaque verset : <span id="lRp">${r.hifzRepetitions}</span></label><input type="range" id="rp" min="1" max="10" value="${r.hifzRepetitions}">
          <h2 style="margin-top:18px">${ic("cloche")} Rappel quotidien</h2>
          <label class="ligne" style="cursor:pointer"><input type="checkbox" id="rappel" ${r.rappelActif ? "checked" : ""}> Me rappeler de lire et réviser à</label>
          <input type="time" id="heure" value="${String(Math.floor(r.rappelMinutes / 60)).padStart(2, "0")}:${String(r.rappelMinutes % 60).padStart(2, "0")}" style="margin-top:6px">
          <p class="petit doux">Le rappel s'affiche quand l'application est ouverte (même réduite).</p></div></div>
        <p class="petit doux">Méthode : révision espacée. Un passage bien récité revient après 1, 3, 7, 14, 30 puis 60 jours ; un passage hésitant ou à revoir revient dès le lendemain.</p>`;
      const noms = () => { $("#noms", c).textContent = Hifz.ordre("choix", $("#choix", c).value).map(nomSourate).join(" → "); };
      $$("input[name=prog]", c).forEach(i => i.onchange = () => { Store.reglages({ hifzProgramme: i.value }); $("#choixListe", c).style.display = i.value === "choix" ? "" : "none"; });
      $("#choix", c).oninput = () => { Store.reglages({ hifzChoix: $("#choix", c).value }); noms(); }; noms();
      $("#nv", c).oninput = (e) => { Store.reglages({ hifzVersetsParJour: +e.target.value }); $("#lNv", c).textContent = e.target.value; $("#lNs", c).textContent = e.target.value * 7; };
      $("#rv", c).oninput = (e) => { Store.reglages({ hifzRevisionsParJour: +e.target.value }); $("#lRv", c).textContent = e.target.value; };
      $("#rp", c).oninput = (e) => { Store.reglages({ hifzRepetitions: +e.target.value }); $("#lRp", c).textContent = e.target.value; };
      $("#rappel", c).onchange = (e) => { Store.reglages({ rappelActif: e.target.checked }); if (e.target.checked && "Notification" in window && Notification.permission === "default") Notification.requestPermission(); };
      $("#heure", c).onchange = (e) => { const [h, m] = e.target.value.split(":").map(Number); Store.reglages({ rappelMinutes: h * 60 + m }); };
    }
  },
};
function jauge(titre, n, cible) {
  return `<div class="ligne" style="margin-top:8px"><span style="flex:1">${titre}</span><b style="color:var(--primaire)">${n} / ${cible}</b>${n >= cible ? `<span style="color:var(--or)">${ic("coche", 16)}</span>` : ""}</div><div class="jauge" style="margin:6px 0"><i style="width:${Math.min(100, n * 100 / cible)}%"></i></div>`;
}

function dialogueChoixPassage(init) {
  let s = init.s, de = init.de, a = init.a;
  const appris = Hifz.appris();
  fenetre("Choisir un passage", `
    <label class="champ">Sourate</label><select id="sel" style="width:100%">${Coran.sourates.map(x => `<option value="${x.numero}" ${x.numero === s ? "selected" : ""}>${x.numero}. ${esc(x.nomLat)} — ${esc(x.nomAr)}</option>`).join("")}</select>
    <h3 id="plg"></h3><div id="curs"></div><p class="petit" id="deja"></p>`,
    [{ texte: "Annuler" }, { texte: "Commencer", classe: "principal", icone: "lecture", action: () => { const deja = estAppris(); aller(routeSeance({ s, de, a }, deja ? "revision" : "nouveau")); } }],
    d => {
      const curs = () => {
        const nb = Coran.sourate(s).nb;
        $("#curs", d).innerHTML = nb > 1 ? `<label class="champ">Premier verset</label><input type="range" id="de" min="1" max="${nb}" value="${de}"><label class="champ">Dernier verset</label><input type="range" id="a" min="1" max="${nb}" value="${a}">` : "";
        if (nb > 1) {
          $("#de", d).oninput = e => { de = +e.target.value; if (a < de) { a = de; $("#a", d).value = a; } maj(); };
          $("#a", d).oninput = e => { a = +e.target.value; if (de > a) { de = a; $("#de", d).value = de; } maj(); };
        }
        maj();
      };
      const maj = () => { $("#plg", d).textContent = `Versets ${de} à ${a} (sur ${Coran.sourate(s).nb})`; $("#deja", d).textContent = estAppris() ? "Passage déjà appris : la séance comptera comme une révision." : ""; };
      $("#sel", d).onchange = e => { s = +e.target.value; de = 1; a = Math.min(Coran.sourate(s).nb, 5); curs(); };
      curs();
    });
  function estAppris() { for (let v = de; v <= a; v++) if (!appris.has(Hifz.cle(s, v))) return false; return true; }
}

// ---------- Séance d'apprentissage ou de révision ----------
const NIVEAUX = ["Tout", "¼ caché", "½ caché", "1er mot", "Caché"];
function texteMasque(x, niveau) {
  const i = x.texte.lastIndexOf("\u00A0");
  const corps = i > 0 ? x.texte.slice(0, i) : x.texte, numero = i > 0 ? x.texte.slice(i) : "";
  const mots = corps.split(" "), n = mots.filter(m => m.trim()).length;
  const visibles = Math.max(0, Math.min(n, [n, n - Math.ceil(n * .25), n - Math.ceil(n * .5), 1, 0][niveau]));
  let k = 0;
  return mots.map(m => { if (!m.trim()) return m; k++; return k <= visibles ? esc(m) : `<span class="masque">${esc(m)}</span>`; }).join(" ") + esc(numero);
}

PAGES.seance = {
  rubrique: "Apprentissage",
  titre: ([s, de, a, type]) => `${type === "revision" ? "Révision" : "Apprentissage"} · ${libPassage({ s: +s, de: +de, a: +a })}`,
  rendre([sP, deP, aP, type], el) {
    const s = +sP, nb = Coran.sourate(s).nb, de = Math.min(Math.max(+deP, 1), nb), a = Math.min(Math.max(+aP, de), nb);
    const p = { s, de, a };
    let niveau = type === "revision" ? 4 : 0;
    const reveles = new Set();
    const fois = Store.r.hifzRepetitions;
    el.innerHTML = `
      <div class="panneau">
        <p class="doux">${type === "nouveau" ? "1. Écoutez chaque verset plusieurs fois.  2. Répétez-le en suivant le texte.  3. Augmentez le masquage.  4. Récitez tout le passage texte caché, puis évaluez-vous." : "Récitez le passage de mémoire, texte caché. Cliquez sur un verset pour le vérifier, puis évaluez-vous."}</p>
        <div class="ligne"><b>Masquage du texte</b><div class="choix" id="niv">${NIVEAUX.map((l, i) => `<button data-n="${i}">${l}</button>`).join("")}</div>
          <span class="espace"></span><b>Écoute (${fois} fois)</b>
          <button class="btn" id="chaque">${ic("repeter")} Chaque verset</button><button class="btn" id="tout">${ic("casque")} Tout le passage</button><button class="btn" id="montrer">${ic("oeil")} Tout montrer</button></div>
        <p class="petit" id="avert" style="color:var(--danger)"></p>
      </div>
      <div class="panneau" style="margin-top:14px;font-size:${Store.r.tailleLecture}px" id="vs"></div>
      <div class="panneau" style="margin-top:14px"><div class="ligne"><b style="flex:1">Récitation terminée ? Évaluez-vous honnêtement : la date de la prochaine révision en dépend.</b>
        <button class="btn danger" data-note="0">À revoir</button><button class="btn" data-note="1" style="color:var(--or);border-color:var(--or)">Hésitant</button><button class="btn principal" data-note="2">${ic("coche")} Bien</button></div></div>`;
    const dessiner = () => {
      $$("#niv button", el).forEach(b => b.classList.toggle("actif", +b.dataset.n === niveau));
      const recite = Lecteur.e.actif && Lecteur.e.s === s ? Lecteur.e.v : 0;
      $("#vs", el).innerHTML = (de === 1 ? cartouche(s, Store.r.tailleLecture) : "") + Coran.versetsDe(s).slice(de - 1, a).map(x =>
        `<div class="verset ${x.v === recite ? "recite" : ""}" data-v="${x.v}"><div class="coran">${texteMasque(x, reveles.has(x.v) ? 0 : niveau)}</div><div class="meta">${s}:${x.v}${niveau > 0 && !reveles.has(x.v) ? " · cliquer pour vérifier" : ""}</div></div>`).join("");
      $$("#vs .verset", el).forEach(d => d.onclick = () => { const v = +d.dataset.v; reveles.has(v) ? reveles.delete(v) : reveles.add(v); dessiner(); });
      $("#avert", el).textContent = Lecteur.e.actif && Lecteur.e.s === s && Lecteur.e.minutage.etat !== "valide" && !Lecteur.e.chargement
        ? "Avec ce récitateur, le minutage de cette sourate n'est pas disponible : la répétition verset par verset ne peut pas fonctionner. Choisissez un autre récitateur dans le lecteur audio." : "";
    };
    $$("#niv button", el).forEach(b => b.onclick = () => { niveau = +b.dataset.n; reveles.clear(); dessiner(); });
    $("#chaque", el).onclick = () => Lecteur.jouer(Store.r.recitateur, s, de, repetition(s, de, a, fois, { parVerset: true }));
    $("#tout", el).onclick = () => Lecteur.jouer(Store.r.recitateur, s, de, repetition(s, de, a, fois));
    $("#montrer", el).onclick = () => { for (let v = de; v <= a; v++) reveles.add(v); dessiner(); };
    $$("[data-note]", el).forEach(b => b.onclick = () => {
      const note = +b.dataset.note;
      Lecteur.pause();
      Hifz.enregistrer(p, type, note);
      toast(note === 2 ? "Bravo, barakAllahu fik ! Séance enregistrée." : note === 1 ? "Séance enregistrée : révision prévue demain." : "Séance enregistrée : ce passage reviendra dès demain.");
      aller("hifz/0");
    });
    let vAvant = -1;
    const d1 = Lecteur.ecouter(e => { const v = e.actif && e.s === s ? e.v : 0; if (v !== vAvant) { vAvant = v; dessiner(); } });
    dessiner();
    return d1;
  },
};

// =============================== TAJWID ===============================
PAGES.tajwid = {
  rubrique: "Apprentissage", titre: "École de tajwid Warsh",
  rendre(_p, el) {
    const E = Tajwid.ecole;
    el.innerHTML = `<div class="panneau" style="background:var(--or-c);border-color:transparent"><div class="ligne" style="align-items:flex-start">${ic("info")}<div style="flex:1"><p style="margin:0">${esc(E.avertissement)}</p><p class="petit" style="margin:6px 0 0;font-weight:600">${esc(E.statut)}</p></div></div></div>` +
      E.niveaux.map(n => {
        const ls = E.lecons.filter(l => l.niveau === n.id), ok = ls.filter(l => (Tajwid.score(l.id) ?? 0) >= Tajwid.SEUIL).length;
        return `<div style="margin-top:20px"><div class="ligne"><h2 style="margin:0;color:var(--primaire);font-size:19px;flex:1">${esc(n.titre)}</h2><span style="color:var(--or)">${ok} / ${ls.length}</span></div><div class="jauge" style="margin:8px 0 12px;height:6px"><i style="width:${ok * 100 / ls.length}%"></i></div>
          <div class="grille g3">${ls.map(l => { const sc = Tajwid.score(l.id); return `<div class="panneau indic" data-l="${l.id}" style="align-items:flex-start"><div style="flex:1"><b style="font-size:15px">${esc(l.titre)}</b><div class="ar doux" style="font-size:18px;line-height:1.8">${esc(l.titreAr)}</div><span>${esc(l.resume)}</span></div>${sc == null ? `<span class="puce">à faire</span>` : sc >= Tajwid.SEUIL ? `<span class="puce vert">${sc} %</span>` : `<span class="puce rouge">${sc} %</span>`}</div>`; }).join("")}</div></div>`;
      }).join("");
    $$("[data-l]", el).forEach(d => d.onclick = () => aller("lecon/" + d.dataset.l + "/0"));
  },
};

PAGES.lecon = {
  rubrique: "Tajwid Warsh",
  titre: ([id]) => (Tajwid.lecon(id) || {}).titre || "Leçon",
  rendre([id, onglet = "0"], el) {
    const l = Tajwid.lecon(id); if (!l) { aller("tajwid"); return; }
    const E = Tajwid.ecole, idx = E.lecons.indexOf(l), o = +onglet;
    el.innerHTML = `<div class="ligne" style="margin-bottom:6px"><span class="doux">Leçon ${idx + 1} / ${E.lecons.length}</span><span class="espace"></span><span class="ar" style="font-size:24px;color:var(--primaire)">${esc(l.titreAr)}</span></div>
      <div class="onglets">${["Leçon", "Exemples", "Exercices"].map((t, i) => `<button data-o="${i}" class="${o === i ? "actif" : ""}">${t}</button>`).join("")}</div><div id="cl"></div>`;
    $$(".onglets button", el).forEach(b => b.onclick = () => aller(`lecon/${id}/${b.dataset.o}`, true));
    const c = $("#cl", el);
    if (o === 0) {
      c.innerHTML = `<p class="doux">${esc(l.resume)}</p><div class="grille g2">${l.sections.map((s, i) => `<div class="panneau"><h2 style="color:var(--primaire)">${i + 1}. ${esc(s.titre)}</h2><p style="font-size:15px;line-height:1.6;margin:0">${esc(s.texte)}</p></div>`).join("")}</div>
        <div style="margin-top:14px"><button class="btn principal" id="suite">Voir les exemples ${ic("droite")}</button></div>`;
      $("#suite", c).onclick = () => aller(`lecon/${id}/1`, true);
    } else if (o === 1) {
      c.innerHTML = `<p class="doux">Les mots concernés sont surlignés. Écoutez chaque exemple avec un récitateur Warsh, puis répétez-le.</p>` +
        l.exemples.map((e, i) => {
          const [s, v] = e.ref.split(":").map(Number), x = Coran.verset(s, v);
          const pos = Tajwid.reperer(x.texte, e.mot);
          const html = x.texte.split(" ").map((m, k) => pos && k >= pos[0] && k < pos[0] + pos[1] ? `<span class="surligne">${esc(m)}</span>` : esc(m)).join(" ");
          return `<div class="panneau" style="margin-bottom:12px"><div class="ligne"><b style="color:var(--or)">${esc(refLisible(x))}</b><span class="espace"></span><button class="btn" data-e="${i}" data-n="1">${ic("casque")} Écouter</button><button class="btn" data-e="${i}" data-n="3">${ic("repeter")} 3 fois</button></div>
            <div class="coran" style="font-size:${Math.min(Store.r.tailleLecture, 32)}px">${html}</div><p style="margin:4px 0 0">${esc(e.note)}</p></div>`;
        }).join("") + `<button class="btn principal" id="suite">Passer aux exercices ${ic("droite")}</button>`;
      $$("[data-e]", c).forEach(b => b.onclick = () => { const [s, v] = l.exemples[+b.dataset.e].ref.split(":").map(Number); Lecteur.jouer(Store.r.recitateur, s, v, repetition(s, v, v, +b.dataset.n)); });
      $("#suite", c).onclick = () => aller(`lecon/${id}/2`, true);
    } else {
      let i = 0, bonnes = 0, choisi = null;
      const dessiner = () => {
        if (i >= l.questions.length) {
          const score = Math.round(bonnes * 100 / l.questions.length), ok = score >= Tajwid.SEUIL;
          const suivante = E.lecons[idx + 1];
          c.innerHTML = `<div class="panneau" style="text-align:center;padding:30px"><h2 style="justify-content:center">Évaluation</h2><div style="font-size:48px;font-weight:700;color:${ok ? "var(--or)" : "var(--danger)"}">${score} %</div>
            <p>${bonnes} bonne(s) réponse(s) sur ${l.questions.length}</p><p>${ok ? "Leçon réussie, barakAllahu fik ! Faites vérifier votre récitation par votre enseignant." : `Il faut ${Tajwid.SEUIL} % pour réussir. Relisez la leçon, écoutez les exemples, puis recommencez.`}</p>
            <p class="petit doux">Meilleur score : ${Tajwid.score(id)} %</p><div class="ligne" style="justify-content:center"><button class="btn" id="refaire">${ic("repeter")} Recommencer</button>${ok && suivante ? `<button class="btn principal" id="suiv">Leçon suivante ${ic("droite")}</button>` : ""}</div></div>`;
          $("#refaire", c).onclick = () => { i = 0; bonnes = 0; choisi = null; dessiner(); };
          if ($("#suiv", c)) $("#suiv", c).onclick = () => aller(`lecon/${suivante.id}/0`);
          return;
        }
        const q = l.questions[i];
        let refHtml = "";
        if (q.ref) { const [s, v] = q.ref.split(":").map(Number), x = Coran.verset(s, v); refHtml = `<div class="panneau" style="margin-bottom:10px"><b class="petit" style="color:var(--or)">${esc(refLisible(x))}</b><div class="coran" style="font-size:24px">${esc(x.texte)}</div></div>`; }
        c.innerHTML = `<div class="panneau" style="max-width:820px"><div class="petit doux">Question ${i + 1} / ${l.questions.length}</div><div class="jauge" style="margin:6px 0 14px;height:6px"><i style="width:${i * 100 / l.questions.length}%"></i></div>
          ${refHtml}<h3>${esc(q.q)}</h3>${q.choix.map((ch, k) => `<div class="reponse ${choisi == null ? "" : k === q.bonne ? "bonne" : k === choisi ? "fausse" : ""}" data-k="${k}" dir="auto">${esc(ch)}</div>`).join("")}
          ${choisi != null ? `<p style="color:${choisi === q.bonne ? "var(--primaire)" : "var(--danger)"}">${choisi === q.bonne ? "Bonne réponse. " : "Ce n'est pas la bonne réponse. "}${esc(q.explication)}</p><button class="btn principal" id="suivQ">${i + 1 < l.questions.length ? "Question suivante" : "Voir mon résultat"}</button>` : ""}
          <p class="petit doux" style="margin-top:14px">Ces questions vérifient vos connaissances ; la récitation elle-même se valide avec un enseignant.</p></div>`;
        if (choisi == null) $$(".reponse", c).forEach(d => d.onclick = () => { choisi = +d.dataset.k; if (choisi === q.bonne) bonnes++; dessiner(); });
        else $("#suivQ", c).onclick = () => { i++; choisi = null; if (i >= l.questions.length) Tajwid.enregistrer(id, Math.round(bonnes * 100 / l.questions.length)); dessiner(); };
      };
      dessiner();
    }
  },
};

// =============================== PARAMÈTRES ===============================
PAGES.parametres = {
  rubrique: "Système", titre: "Paramètres",
  rendre(_p, el) {
    const r = Store.r, x = Coran.verset(1, 1);
    const choix = (id, opts, val) => `<div class="choix" id="${id}">${opts.map(([k, l]) => `<button data-k="${k}" class="${val === k ? "actif" : ""}">${l}</button>`).join("")}</div>`;
    el.innerHTML = `<div class="grille g2">
      <div class="panneau"><h2>Apparence</h2>
        <label class="champ">Thème</label>${choix("theme", [["systeme", "Système"], ["clair", "Clair"], ["sombre", "Sombre"]], r.theme)}
        <label class="champ">Mode d'ouverture des sourates</label>${choix("mode", [["lecture", "Lecture continue"], ["mushaf", "Pages du Mushaf"]], r.modeDefaut)}
        <label class="champ">Taille du texte en mode lecture : <span id="lTl">${r.tailleLecture}</span></label><input type="range" id="tl" min="18" max="56" step="2" value="${r.tailleLecture}">
        <label class="champ">Taille du texte en mode Mushaf : <span id="lTm">${r.tailleMushaf}</span></label><input type="range" id="tm" min="14" max="44" value="${r.tailleMushaf}">
        <label class="champ">Aperçu</label><div class="coran" id="apercu" style="font-size:${r.tailleLecture}px">${esc(x.texte)}</div>
        <label class="champ">Objectif de lecture : <span id="lOb">${r.objectifPages}</span> page(s) par jour</label><input type="range" id="ob" min="1" max="20" value="${r.objectifPages}">
      </div>
      <div>
        <div class="panneau"><h2>Sauvegarde de mes données</h2>
          <p class="petit">Favoris, collections, notes, signets, historique, pages lues, mémorisation, scores de tajwid et réglages. Le fichier est compatible avec l'application Android : vous pouvez passer du téléphone à l'ordinateur et inversement.</p>
          <div class="ligne"><button class="btn" id="exporter">${ic("envoyer")} Sauvegarder</button><button class="btn" id="importer">${ic("telecharger")} Restaurer</button></div></div>
        <div class="panneau" style="margin-top:16px"><h2>${ic("bouclier")} Authenticité du texte</h2>
          <p style="color:${Coran.integre ? "var(--primaire)" : "var(--danger)"}"><b>${Coran.integre ? `Texte intact : ${Coran.sourates.length} sourates, ${Coran.versets.length} versets, 604 pages.` : "Le texte ne correspond pas à l'empreinte de référence."}</b></p>
          <p class="petit doux" style="word-break:break-all">Empreinte SHA-256 : ${Coran.empreinte}</p>
          <p class="petit">Le texte est vérifié à chaque ouverture : si un seul caractère était modifié, l'application refuserait de l'afficher.</p></div>
        <div class="panneau" style="margin-top:16px"><h2>Sources</h2>
          <p class="petit">Texte : ${esc(Coran.source)}. Riwaya Warsh ‘an Nâfi‘, Rasm uthmani, compte médinois (6214 versets), pagination du Mushaf de Médine (604 pages).</p>
          <p class="petit">Police : KFGQPC WARSH Uthmanic Script v10 © King Fahd Glorious Quran Printing Complex — distribution gratuite autorisée, sans modification ni vente.</p>
          <p class="petit">Audio : récitations en riwaya Warsh diffusées par mp3quran.net (sourates complètes et minutage par verset), utilisées seulement si le minutage compte exactement les versets Warsh.</p>
          <p class="petit">Aucun verset n'a été saisi, généré ou corrigé à la main.</p>
          <p class="petit doux" id="version"></p></div>
      </div></div>`;
    const lierChoix = (id, cle, apres) => $$(`#${id} button`, el).forEach(b => b.onclick = () => { Store.reglages({ [cle]: b.dataset.k }); $$(`#${id} button`, el).forEach(x => x.classList.toggle("actif", x === b)); apres && apres(); });
    lierChoix("theme", "theme", appliquerTheme);
    lierChoix("mode", "modeDefaut");
    $("#tl", el).oninput = e => { Store.reglages({ tailleLecture: +e.target.value }); $("#lTl", el).textContent = e.target.value; $("#apercu", el).style.fontSize = e.target.value + "px"; };
    $("#tm", el).oninput = e => { Store.reglages({ tailleMushaf: +e.target.value }); $("#lTm", el).textContent = e.target.value; };
    $("#ob", el).oninput = e => { Store.reglages({ objectifPages: +e.target.value }); $("#lOb", el).textContent = e.target.value; };
    $("#exporter", el).onclick = async () => {
      if (!window.api) return;
      const f = await window.api.exporter({ ...Store.d, date: Date.now() });
      if (f) toast("Sauvegarde enregistrée");
    };
    $("#importer", el).onclick = async () => {
      if (!window.api) return;
      let o;
      try { o = await window.api.importer(); } catch { fenetre("Restauration impossible", "<p>Le fichier n'a pas pu être lu.</p>"); return; }
      if (!o) return;
      confirmer("Restaurer cette sauvegarde ?", "Vos favoris, notes, signets, historique et votre suivi de mémorisation actuels seront remplacés par ceux du fichier.", "Restaurer", () => {
        try { const n = Store.importer(o); appliquerTheme(); toast(`Restauration terminée : ${n} éléments`); afficherRoute(); }
        catch (e) { setTimeout(() => fenetre("Restauration impossible", `<p>${esc(e.message)}</p>`), 0); }
      });
    };
    if (window.api) window.api.version().then(v => { $("#version", el).textContent = "AL-QURAN WARSH pour Windows · version " + v; });
  },
};
