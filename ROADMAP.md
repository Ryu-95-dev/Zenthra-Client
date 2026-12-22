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

### Phase 3 : client, première partie (Minecraft 1.21.11 et 26.4.1 avec Fabric)

- Core : modules, réglages, sauvegarde avec copie de secours, raccourcis.
- Menu Right Shift, Toggle Sprint, Toggle Sneak, Zoom.
- Menu principal : décor 3D animé (le panorama du jeu, léger), skin du joueur en 3D qu'on fait tourner, panneau Solo et Multijoueur avec images, ping, joueurs et connexion rapide.
- Menu Échap : jeu flouté derrière, skin, pseudo, serveur, ping, FPS, nombre de joueurs.
- Paramètres en jeu : les vrais réglages de Minecraft, avec recherche, catégories et réinitialisation par page.
- Retour aux menus classiques à tout moment, ou pour toujours dans les réglages de l'interface.
- Le launcher installe le client tout seul et indique les versions compatibles.
- Un seul code source pour toutes les versions de Minecraft (Stonecutter).

## En cours

- Phase 3, deuxième partie : voir « À faire ».

## À faire

- **Phase 3, suite** : menus au plus près de OneClient en reprenant le lobby 3D de PolyPlus (GPL-3.0, sections 14 et 45 du cahier des charges ; les menus actuels sont écrits pour Zenthra), autres versions de Minecraft (la 1.21.1 ensuite), décors enregistrés depuis un monde et bibliothèque de décors, serveurs favoris et classement.
- **Phase 4** HUD et éditeur. **Phase 5** mods et profils partageables. **Phase 6** performances.
- **Phase 7** personnalisation et musique. **Phase 8** social. **Phase 9** replays, hébergement, SkyBlock. **Phase 10** finalisation.
- Repoussé depuis la phase 2 : import et export de profils (phase 5), Forge et NeoForge, démarrage accéléré de Java (à mesurer en phase 6).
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
- Dans la vraie application, avec un vrai compte : connexion Microsoft, installation et lancement de la 1.21.1 avec Fabric depuis le bouton Jouer. Aucun jeton dans les journaux.
- Pas encore testé : partie multijoueur, installation avec l'installateur.

### Phase 3, première partie (22/12/2026)

- 8 tests du Core, 33 tests Rust et 4 tests de l'interface réussis.
- Dans le vrai jeu, en développement : menus Right Shift, principal, Échap et Paramètres utilisés à la souris et au clavier, en français et en anglais ; ouverture d'un monde depuis le menu, pause, zoom, course maintenue, serveur injoignable.
- Même essai complet réussi en 1.21.11 et en 26.4.1.
- Pas encore testé : client chargé par le launcher en vrai (1.21.11 et 26.4.1), retour au menu après « Sauvegarder et quitter » hors de l'outil de test, vrai serveur (ping, joueurs, image), vrai skin d'un compte, menus avec d'autres mods. Aucune mesure de FPS.

## Limitations connues

- Le client Zenthra n'existe que pour Minecraft 1.21.11 et 26.4.1 avec Fabric ; les autres versions se lancent sans lui.
- Les profils et réglages de l'ancienne version ne sont pas repris automatiquement.
- Changer la version d'un profil qui contient des mondes peut les abîmer : Zenthra prévient avant.
- Les réglages Java par version viennent de Mojang ou de choix raisonnables ; aucun gain de FPS n'a encore été mesuré.
- L'exécutable n'est pas signé : Windows peut afficher un avertissement.
- async-profiler n'existe pas pour Windows : les mesures Java utiliseront JFR.
- Le social, le vocal, les cosmétiques visibles entre joueurs et l'hébergement de mondes demandent un serveur en ligne, qui a un coût. À décider avant la phase 8.
