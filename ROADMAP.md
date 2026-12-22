# Feuille de route de Zenthra

Cahier des charges complet : [docs/CAHIER_DES_CHARGES.md](docs/CAHIER_DES_CHARGES.md) (48 sections, 10 phases).

## Terminé

### Phase 1 : launcher

- Socle Rust + Tauri 2 + React + TypeScript, sans Electron.
- Accueil : choix de la version avec la liste officielle de Mojang (gardée en cache pour le hors-ligne).
- Paramètres avec recherche, réinitialisation par catégorie, sauvegarde automatique avec copie de secours.
- Thèmes : 5 prédéfinis, couleur d'accent, fond, opacité, flou, animations, thèmes personnels, import et export.
- Mode léger (coupe le flou et les animations).
- Configuration au premier lancement, avec réglages proposés selon le PC et avertissement sur la mémoire.
- Français et anglais.
- Journaux (7 jours gardés).

## En cours

- Rien. Prochaine étape : phase 2.

## À faire

- **Phase 2, Minecraft** : moteur de lancement, Java, Vanilla, connexion Microsoft, profils, Fabric. Le bouton Jouer, le compte et le skin de l'accueil en dépendent.
- **Phase 3, client** : Core, modules, Right Shift, menu principal 3D, menu Échap, paramètres en jeu.
- **Phase 4** HUD et éditeur. **Phase 5** mods et profils partageables. **Phase 6** performances.
- **Phase 7** personnalisation et musique. **Phase 8** social. **Phase 9** replays, hébergement, SkyBlock. **Phase 10** finalisation.
- Repoussé depuis la phase 1 : choix des modules au premier lancement (les modules n'existent pas encore), actualités facultatives.

## Tests effectués

Voir la section « Vérifier » du [README](README.md) pour les relancer.

### Phase 1 (22/12/2026)

- 4 tests de l'interface et 9 tests Rust réussis (réglages corrompus, hors-ligne, thèmes invalides, conseils selon le PC).
- Interface vérifiée à l'écran avec des données simulées : accueil, paramètres, premier lancement, anglais, petite fenêtre, hors-ligne.
- Vraie application : démarrage sans fenêtre réussi (1,4 s, exécutable de 5,6 Mo).
- Pas encore testé à la main : boîtes d'import et d'export de thèmes, déplacement et agrandissement de la fenêtre.

## Limitations connues

- Le launcher ne lance pas encore Minecraft.
- Le profil de performance et la mémoire sont enregistrés, mais n'agiront qu'avec la phase 2.
- L'exécutable n'est pas signé : Windows peut afficher un avertissement.
- async-profiler n'existe pas pour Windows : les mesures Java utiliseront JFR.
- Le social, le vocal, les cosmétiques visibles entre joueurs et l'hébergement de mondes demandent un serveur en ligne, qui a un coût. À décider avant la phase 8.
