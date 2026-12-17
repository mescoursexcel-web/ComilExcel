// Pont sécurisé entre l'interface et le processus principal (aucun accès direct au système depuis la page).
const { contextBridge, ipcRenderer } = require("electron");

contextBridge.exposeInMainWorld("api", {
  lireDonnees: () => ipcRenderer.invoke("donnees:lire"),
  ecrireDonnees: (obj) => ipcRenderer.invoke("donnees:ecrire", obj),
  exporter: (obj) => ipcRenderer.invoke("donnees:exporter", obj),
  importer: () => ipcRenderer.invoke("donnees:importer"),
  minutage: (rid, s, url) => ipcRenderer.invoke("audio:minutage", rid, s, url),
  oublierMinutage: (rid, s) => ipcRenderer.invoke("audio:oublierMinutage", rid, s),
  audioLocal: (rid, s) => ipcRenderer.invoke("audio:local", rid, s),
  telecharges: (rid) => ipcRenderer.invoke("audio:telecharges", rid),
  tailleAudio: (rid) => ipcRenderer.invoke("audio:taille", rid),
  supprimerAudio: (rid, s) => ipcRenderer.invoke("audio:supprimer", rid, s),
  telecharger: (rid, s, url) => ipcRenderer.invoke("audio:telecharger", rid, s, url),
  annulerTelechargement: () => ipcRenderer.invoke("audio:annuler"),
  surProgression: (f) => ipcRenderer.on("audio:progression", (_e, d) => f(d)),
  version: () => ipcRenderer.invoke("app:version"),
  ouvrirLien: (url) => ipcRenderer.invoke("app:ouvrirLien", url),
});
