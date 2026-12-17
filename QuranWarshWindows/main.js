// AL-QURAN WARSH — version Windows (processus principal Electron)
// Le texte du Coran est embarqué et lu hors connexion. Internet ne sert qu'à l'audio (écoute et téléchargements).
const { app, BrowserWindow, ipcMain, dialog, shell, Notification, net, Menu } = require("electron");
const path = require("path");
const fs = require("fs");

let fenetre = null;
const dossierDonnees = () => app.getPath("userData");
const fichierDonnees = () => path.join(dossierDonnees(), "donnees.json");
const dossierAudio = () => path.join(dossierDonnees(), "audio");

// Une seule fenêtre de l'application à la fois.
if (!app.requestSingleInstanceLock()) app.quit();
app.on("second-instance", () => { if (fenetre) { if (fenetre.isMinimized()) fenetre.restore(); fenetre.focus(); } });

function creerFenetre() {
  fenetre = new BrowserWindow({
    width: 1360, height: 860, minWidth: 900, minHeight: 600,
    title: "AL-QURAN WARSH", backgroundColor: "#f6f2e7",
    icon: path.join(__dirname, "build", "icon.png"),
    webPreferences: { preload: path.join(__dirname, "preload.js"), contextIsolation: true, nodeIntegration: false, sandbox: false },
  });
  Menu.setApplicationMenu(null);
  fenetre.loadFile(path.join(__dirname, "app", "index.html"));
  // Les liens externes s'ouvrent dans le navigateur, jamais dans l'application.
  fenetre.webContents.setWindowOpenHandler(({ url }) => { shell.openExternal(url); return { action: "deny" }; });
  fenetre.webContents.on("will-navigate", (e, url) => { if (!url.startsWith("file://")) { e.preventDefault(); shell.openExternal(url); } });
}

app.whenReady().then(() => { app.setAppUserModelId("ne.quranwarsh.windows"); creerFenetre(); planifierRappel(); });
app.on("window-all-closed", () => app.quit());

// ---------- Données personnelles (un fichier JSON, écriture atomique) ----------
ipcMain.handle("donnees:lire", () => {
  try { return JSON.parse(fs.readFileSync(fichierDonnees(), "utf-8")); } catch { return null; }
});
ipcMain.handle("donnees:ecrire", (_e, obj) => {
  const tmp = fichierDonnees() + ".tmp";
  fs.mkdirSync(dossierDonnees(), { recursive: true });
  fs.writeFileSync(tmp, JSON.stringify(obj));
  fs.renameSync(tmp, fichierDonnees());
  reglagesRappel = obj && obj.reglages ? obj.reglages : reglagesRappel;
  return true;
});
ipcMain.handle("donnees:exporter", async (_e, obj) => {
  const d = new Date().toISOString().slice(0, 10);
  const r = await dialog.showSaveDialog(fenetre, { title: "Sauvegarder mes données", defaultPath: `quran-warsh-sauvegarde-${d}.json`, filters: [{ name: "Sauvegarde", extensions: ["json"] }] });
  if (r.canceled || !r.filePath) return null;
  fs.writeFileSync(r.filePath, JSON.stringify(obj, null, 2));
  return r.filePath;
});
ipcMain.handle("donnees:importer", async () => {
  const r = await dialog.showOpenDialog(fenetre, { title: "Restaurer une sauvegarde", properties: ["openFile"], filters: [{ name: "Sauvegarde", extensions: ["json"] }] });
  if (r.canceled || !r.filePaths[0]) return null;
  return JSON.parse(fs.readFileSync(r.filePaths[0], "utf-8"));
});

// ---------- Audio : minutage (mis en cache) et téléchargements ----------
const fichierAudio = (rid, s) => path.join(dossierAudio(), String(rid), String(s).padStart(3, "0") + ".mp3");
const fichierMinutage = (rid, s) => path.join(dossierAudio(), String(rid), String(s).padStart(3, "0") + ".json");

ipcMain.handle("audio:minutage", async (_e, rid, s, url) => {
  const f = fichierMinutage(rid, s);
  if (fs.existsSync(f)) return fs.readFileSync(f, "utf-8");
  try {
    const rep = await net.fetch(url);
    if (!rep.ok) return null;
    const texte = await rep.text();
    fs.mkdirSync(path.dirname(f), { recursive: true });
    fs.writeFileSync(f, texte);
    return texte;
  } catch { return null; }
});
ipcMain.handle("audio:oublierMinutage", (_e, rid, s) => { try { fs.unlinkSync(fichierMinutage(rid, s)); } catch {} return true; });
ipcMain.handle("audio:local", (_e, rid, s) => {
  const f = fichierAudio(rid, s);
  return fs.existsSync(f) && fs.statSync(f).size > 0 ? "file:///" + f.replace(/\\/g, "/") : null;
});
ipcMain.handle("audio:telecharges", (_e, rid) => {
  const d = path.join(dossierAudio(), String(rid));
  if (!fs.existsSync(d)) return [];
  return fs.readdirSync(d).filter(n => /^\d{3}\.mp3$/.test(n)).map(n => parseInt(n, 10));
});
ipcMain.handle("audio:taille", (_e, rid) => {
  const d = rid == null ? dossierAudio() : path.join(dossierAudio(), String(rid));
  let t = 0;
  const parcourir = (x) => { if (!fs.existsSync(x)) return; for (const n of fs.readdirSync(x)) { const p = path.join(x, n); const st = fs.statSync(p); if (st.isDirectory()) parcourir(p); else t += st.size; } };
  parcourir(d);
  return t;
});
ipcMain.handle("audio:supprimer", (_e, rid, s) => {
  const d = path.join(dossierAudio(), String(rid));
  if (!fs.existsSync(d)) return true;
  if (s == null) fs.readdirSync(d).filter(n => n.endsWith(".mp3")).forEach(n => fs.unlinkSync(path.join(d, n)));
  else { try { fs.unlinkSync(fichierAudio(rid, s)); } catch {} }
  return true;
});

let annulation = null;
ipcMain.handle("audio:telecharger", async (_e, rid, s, url) => {
  const dest = fichierAudio(rid, s);
  const tmp = dest + ".part";
  fs.mkdirSync(path.dirname(dest), { recursive: true });
  const controleur = new AbortController();
  annulation = controleur;
  try {
    const rep = await net.fetch(url, { signal: controleur.signal });
    if (!rep.ok) throw new Error("HTTP " + rep.status);
    const total = Number(rep.headers.get("content-length") || 0);
    const sortie = fs.createWriteStream(tmp);
    let lu = 0, dernier = 0;
    const lecteur = rep.body.getReader();
    for (;;) {
      const { done, value } = await lecteur.read();
      if (done) break;
      lu += value.length;
      if (!sortie.write(Buffer.from(value))) await new Promise(r => sortie.once("drain", r));
      if (Date.now() - dernier > 250) { dernier = Date.now(); fenetre?.webContents.send("audio:progression", { rid, s, lu, total }); }
    }
    await new Promise((r, j) => sortie.end(err => err ? j(err) : r()));
    if (total > 0 && lu !== total) throw new Error("téléchargement incomplet");
    fs.renameSync(tmp, dest);
    return { ok: true };
  } catch (e) {
    try { fs.unlinkSync(tmp); } catch {}
    return { ok: false, erreur: controleur.signal.aborted ? "annulé" : String(e.message || e) };
  } finally { annulation = null; }
});
ipcMain.handle("audio:annuler", () => { annulation?.abort(); return true; });

// ---------- Rappel quotidien (tant que l'application est ouverte) ----------
let reglagesRappel = null;
let dernierRappel = "";
function planifierRappel() {
  try { reglagesRappel = JSON.parse(fs.readFileSync(fichierDonnees(), "utf-8")).reglages; } catch {}
  setInterval(() => {
    const r = reglagesRappel;
    if (!r || !r.rappelActif) return;
    const n = new Date();
    const jour = n.toISOString().slice(0, 10);
    if (n.getHours() * 60 + n.getMinutes() === r.rappelMinutes && dernierRappel !== jour && Notification.isSupported()) {
      dernierRappel = jour;
      const notif = new Notification({ title: "AL-QURAN WARSH", body: "C'est l'heure de votre lecture et de vos révisions du jour." });
      notif.on("click", () => { if (fenetre) { fenetre.show(); fenetre.focus(); } });
      notif.show();
    }
  }, 30000);
}

ipcMain.handle("app:version", () => app.getVersion());
ipcMain.handle("app:ouvrirLien", (_e, url) => shell.openExternal(url));
