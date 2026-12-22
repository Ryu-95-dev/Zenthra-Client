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

### Phase 2 : Minecraft

- Connexion Microsoft officielle réécrite en Rust, avec le même identifiant : plusieurs comptes, renouvellement, déconnexion, session chiffrée par Windows.
- Installation de Vanilla et de Fabric, avec le Java officiel de Mojang adapté à chaque version.
- Bouton Jouer : progression en pourcentage, annulation, erreurs expliquées, journal du jeu, fermeture propre.
- Plantage : cause probable, accès au journal, réparation des fichiers.
- Profils indépendants : créer, renommer, dupliquer, supprimer (vers la corbeille), version, chargeur, mémoire, performances, arguments Java.
- Démo officielle de Minecraft pour essayer sans compte.

## En cours

- Phase 3, pour Minecraft 26.4.1 : projet Fabric, Core (modules, réglages, sauvegarde avec copie de secours, raccourcis), menu Right Shift, Toggle Sprint, Toggle Sneak, Zoom. Compile, 8 tests réussis, **pas encore vu en jeu**.
- Phase 2 : il reste à essayer la connexion avec un vrai compte Microsoft (à faire par le propriétaire du compte).

## À faire

- **Phase 3, suite** : menu principal 3D, skin 3D, solo et multijoueur, menu Échap, paramètres en jeu, installation automatique du client par le launcher, autres versions de Minecraft.
- **Phase 4** HUD et éditeur. **Phase 5** mods et profils partageables. **Phase 6** performances.
- **Phase 7** personnalisation et musique. **Phase 8** social. **Phase 9** replays, hébergement, SkyBlock. **Phase 10** finalisation.
- Repoussé depuis la phase 2 : import et export de profils (phase 5), Forge et NeoForge, démarrage accéléré de Java (à mesurer en phase 6), skin complet en 3D (phase 3).
- Repoussé depuis la phase 1 : choix des modules au premier lancement (les modules n'existent pas encore), actualités facultatives.

## Tests effectués

Voir la section « Vérifier » du [README](README.md) pour les relancer.

### Phase 1 (22/12/2026)

- 4 tests de l'interface et 9 tests Rust réussis (réglages corrompus, hors-ligne, thèmes invalides, conseils selon le PC).
- Interface vérifiée à l'écran avec des données simulées : accueil, paramètres, premier lancement, anglais, petite fenêtre, hors-ligne.
- Vraie application : démarrage sans fenêtre réussi (1,4 s, exécutable de 5,6 Mo).
- Pas encore testé à la main : boîtes d'import et d'export de thèmes, déplacement et agrandissement de la fenêtre.

### Phase 2 (22/12/2026)

- 31 tests Rust et 4 tests de l'interface réussis ; la connexion Microsoft n'est testée que contre de faux serveurs.
- Installation réelle depuis les serveurs officiels : 26.4.1 et 1.16.5 avec Fabric, 1.8.9 Vanilla. Deuxième passage sans aucun téléchargement.
- Ces trois versions ouvertes en démo jusqu'au menu principal, puis fermées proprement en moins d'une seconde.
- Interface vérifiée à l'écran avec des données simulées : profils, progression, plantage, suppression.
- Pas encore testé : vrai compte Microsoft, partie solo ou multijoueur, installation avec l'installateur, bouton Jouer cliqué dans la vraie application.

## Limitations connues

- Les profils et réglages de l'ancienne version ne sont pas repris automatiquement.
- Changer la version d'un profil qui contient des mondes peut les abîmer : Zenthra prévient avant.
- Les réglages Java par version viennent de Mojang ou de choix raisonnables ; aucun gain de FPS n'a encore été mesuré.
- L'exécutable n'est pas signé : Windows peut afficher un avertissement.
- async-profiler n'existe pas pour Windows : les mesures Java utiliseront JFR.
- Le social, le vocal, les cosmétiques visibles entre joueurs et l'hébergement de mondes demandent un serveur en ligne, qui a un coût. À décider avant la phase 8.
