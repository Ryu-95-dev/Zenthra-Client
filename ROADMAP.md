# Feuille de route de Zenthra

Cahier des charges complet : [docs/CAHIER_DES_CHARGES.md](docs/CAHIER_DES_CHARGES.md) (48 sections, 10 phases).

## Terminé

### Launcher repris de OneClient (22-23/12/2026)

Remplace le launcher Tauri des phases 1 et 2 (décision du propriétaire : partir du code de OneClient). Tout est en Rust.

- Toutes ses pages : accueil, versions, mods, shaders, textures, mondes, captures, journaux, navigateur de mods (Modrinth), armoire (skins, tenues, capes Mojang), statistiques, thèmes, langues, export et import, premier lancement.
- Nom, logo et couleurs de Zenthra ; aucun serveur ni rapport de Polyfrost ; français par défaut.
- Connexion Microsoft de Zenthra, comptes chiffrés par Windows ; compte et profil de l'ancien launcher repris (copiés, jamais effacés).
- Packs livrés avec le launcher : client Zenthra, performances, HUD, confort, utilitaires, en 1.21.11 et 26.4.1.
- Caché tant que nous n'avons pas de serveur : amis, discussion, boutique, partage par code, synchronisation.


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
- Menus repris de OneClient (code de PolyPlus, GPL-3.0), aux couleurs de Zenthra :
  - menu principal : vrai décor 3D avec le skin du joueur dedans, barre en haut, panneau Jouer (monde ou serveur choisi, image, ping, récents) ;
  - bibliothèque de décors : 3 fournis, les siens en plus (choisir, renommer, supprimer, favori, heure du jour) ;
  - menu Échap : la caméra recule et montre le joueur de face, nom du monde ou du serveur, FPS, ping, joueurs, enregistrer le décor.
- Interface moderne en Compose (moteur et composants de Polyfrost, LGPL-3.0) : police lisible, panneaux fins, animations, fenêtre des modules avec catégories, recherche et détails.
- Thèmes du client : sombre, clair, Minecraft (style pixelisé, en option), avec couleur d'accent, taille, opacité et flou.
- Tout le 3D se coupe : le menu léger utilise alors le panorama du jeu.
- Paramètres en jeu : les vrais réglages de Minecraft, avec recherche, catégories et réinitialisation par page.
- Retour aux menus classiques à tout moment, ou pour toujours dans les réglages de l'interface.
- Le launcher installe le client et ce dont il a besoin tout seul, et indique les versions compatibles.
- Un seul code source pour toutes les versions de Minecraft (Stonecutter).

### Phase 4 : HUD et éditeur

- 15 éléments : FPS, ping, CPS, keystrokes, armure, potions, coordonnées, direction, combo, portée, horloge, chronomètre, mémoire, serveur, inventaire.
- Éditeur sur le jeu (Right Shift, puis « Éditer le HUD », ou une touche à choisir) : déplacement à la souris ou aux flèches, poignée en bas à gauche pour la taille, repères, aimantation, grille, verrou, annuler et rétablir, exemples quand il n'y a rien à montrer.
- Pour chaque élément : taille, police, couleurs, fond, bordure, arrondi, marge, alignement, ombre. « Même style partout » et taille globale.
- Dispositions Minimal, PvP, Compétitif, Épuré, Complet, et les siennes.
- Viseur personnel : 5 formes, taille, couleur, contour, autre couleur sur une créature.
- CPS, combo et portée ne font que compter et afficher les coups du joueur.

### Menus du jeu repris de PolyPlus (23/12/2026)

- Jouer : monde ou serveur choisi, récents, pages Mondes et Serveurs, musique jouée sur le PC (titre, image, lecture), volume de la musique du jeu.
- Armoire : skins (pseudo, lien, fichier ou glisser-déposer), tenues et capes Minecraft, essayés sur le joueur du décor. Même armoire que dans le launcher. Tout passe par le service officiel de Minecraft.
- Statistiques : temps de jeu, 7 derniers jours, mondes et serveurs les plus joués, totaux. Uniquement sur le PC.
- Actualités : livrées avec le client, sans serveur.

### Écrans de PolyPlus, suite (23/12/2026)

- Mondes : créer (3 étapes), monde plat, modifier ; ajout de serveur, connexion directe, animation du bouton Jouer, écrans de connexion, de chargement et de déconnexion.
- Packs de ressources et de données : glisser, dossiers, profils, corbeille.
- Options du monde dans le menu Échap : difficulté, règles, ouverture au réseau local. Rien ne change avant « Appliquer ».
- Touches : clavier dessiné, recherche, conflits.
- Écran de démarrage et de rechargement avec la marque, qui rejoint ensuite la barre du menu.
- Le personnage arrive en courant (ou du ciel) dans le décor et salue ; trois clics sur lui et il recommence.
- Options : langue, accessibilité, parties du skin, résolution en plein écran, et les réglages de Sodium avec ceux que les autres mods y ajoutent.
- Visite guidée au premier lancement.
- Viseur dessiné par le joueur, case par case.
- Pas repris : Realms (payant, l'écran du jeu reste accessible), sélecteur d'emojis et pings (demandent un serveur ou d'autres joueurs avec Zenthra).

### Mise à jour du bureau (23/12/2026)

- Installateur 0.3.0 refait avec tout ce qui précède, installé et ouvert : compte et réglages gardés, nouveau client repéré par le launcher.
- Pas encore lancé : Minecraft depuis ce launcher installé.

### Musique (23/12/2026)

- Élément Musique du HUD : pochette, titre, artiste, progression du morceau joué sur le PC. Lecteur dans le menu principal et le menu Échap.
- Élément Paroles, éteint au départ : la ligne chantée, celles d'avant et d'après, décalage réglable. Elles viennent de LRCLIB, qui ne reçoit que le titre, l'artiste, l'album et la durée.
- Module Paroles en 3D, éteint au départ : les mots apparaissent un par un devant le joueur, en relief dans le monde, aux couleurs de la pochette, avec des notes. Taille, distance, épaisseur, couleurs, majuscules et inclinaison réglables. LRCLIB ne donne que l'heure de chaque ligne : celle de chaque mot est estimée.
- Les titres en japonais, coréen, russe, arabe… s'affichent.

## En cours

- **Ajouts du cahier des charges** : éditeur du scoreboard et du Tab.

## Mis de côté

- Décision du propriétaire (23/12/2026) : **rien de payant**. Amis, groupes, vocal, partage de musique, cosmétiques visibles par les autres et hébergement de mondes demandent un serveur payant : pas développés, aucun bouton affiché.

## À faire

- **Launcher** : clé de signature pour la mise à jour automatique, clé CurseForge, retirer `launcher/` (Tauri) quand le nouveau aura fait ses preuves, images des versions à refaire.
- **Badge Zenthra** (demandé le 23/12/2026, comme Lunar) : logo à côté du pseudo, dans le Tab et au-dessus de la tête, des joueurs qui utilisent Zenthra. Demande un petit service en ligne : l'offre gratuite de Cloudflare Workers suffit (100 000 demandes par jour, refus au-delà et non facturation). Compte à créer par le propriétaire. Identité prouvée par le service de session de Mojang, sans jamais envoyer de jeton ; réglage pour se cacher. Le même service rendrait possibles, en petit, les amis, les cosmétiques visibles et la musique partagée.
- **Ajouts du cahier des charges, suite** : minimap, mode photo, HUD par serveur, SkyBlock, replays, historique des FPS, fichier `.zenthra`, mode minimaliste, mixeur audio.
- **Expérience OneClient, suite** (consigne prioritaire, tableau dans `docs/COMPOSANTS_TIERS.md`) : assistant de premier lancement dans le jeu, packs et navigateur de mods, cosmétiques et emotes, social, notifications. Chacun arrive avec sa phase.
- **Phase 3, suite** : autres versions de Minecraft (la 1.21.1 ensuite), serveurs favoris et classement. Les pages Social et Marketplace de OneClient viendront avec leurs phases : elles demandent nos propres serveurs.
- **Musique, reste** : musique de menu propre à Zenthra.
- **Phase 4, reste** : couleurs du HUD liées au thème (phase 7).
- **Phase 5** mods et profils partageables. **Phase 6** performances.
- **Phase 7** personnalisation et musique. **Phase 9** replays, SkyBlock. **Phase 10** finalisation.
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
- Pas encore testé : retour au menu après « Sauvegarder et quitter » hors de l'outil de test, vrai serveur (ping, joueurs, image), vrai skin d'un compte, menus avec d'autres mods. Aucune mesure de FPS.

### Phase 3, menus repris de OneClient (22/12/2026)

- Essai complet dans le vrai jeu, en 1.21.11 et en 26.4.1 : les 3 décors, la nuit, le menu léger, un décor enregistré depuis un monde puis affiché, le menu Échap avec et sans caméra.
- Mesure (1280×720, RTX 5060, 26.4.1) : 60 FPS avec le décor 3D comme avec le menu léger (limite du jeu dans ses menus) ; carte graphique occupée à 8–13 % avec le décor, 13–27 % avec le panorama. Pas mesuré sur un petit PC.
- Vrai launcher, en démo : client installé et chargé en 1.21.11 et en 26.4.1, décor 3D affiché, fermeture propre.
- Pas encore testé : décors avec Sodium ou d'autres mods, décor enregistré sur un vrai serveur, dans le Nether ou l'End.

### Phase 3, nouvelle interface (22/12/2026)

- Essai complet dans le vrai jeu réussi en 1.21.11 et en 26.4.1, à la souris et au clavier, avec 33 images contrôlées par version : menus, modules, thèmes, paramètres, mondes, serveurs, français, petite fenêtre (854×480).
- Mesure des menus (1280×720, RTX 5060) : 180 FPS avec le décor 3D comme avec le menu léger, dans les deux versions (limite de l'écran). Ce n'est pas un gain de FPS en partie.
- Vrai launcher : tout installé depuis les serveurs officiels et les deux versions ouvertes en démo, puis fermées proprement. 33 tests Rust et 4 tests de l'interface réussis.
- Pas encore testé : petit PC, vrai serveur, vrai skin, autres mods (Sodium), écran très grand.

### Phase 4 (22/12/2026)

- 11 tests du Core réussis (position, aimantation, dispositions en plus des anciens).
- Dans le vrai jeu, en 1.21.11 et en 26.4.1, à la souris et au clavier : chaque élément affiché, déplacement, taille avec le coin opposé fixe, limites, annuler, rétablir, verrou, dispositions, vrais coups sur une créature (CPS, combo, portée), 3 formes de viseur, F1, F3, français, petite fenêtre, éditeur sans monde ouvert. Principales images contrôlées. Combo comparé à la vie perdue côté serveur : 4 coups, combo de 4.
- Mesure (monde plat vide, 1280×720, Ryzen 5 5500, RTX 5060, FPS non limités), HUD complet contre aucun HUD : 26.4.1, environ 1850 contre 2160 ; 1.21.11, environ 855 contre 893. Soit moins de 0,1 ms par image.
- Pas encore testé : vrai serveur (ping, nom, joueurs), vrai combat contre un joueur, petit PC, autres mods (Sodium), très grand écran.

### Launcher repris de OneClient (23/12/2026)

- 1793 tests Rust réussis. Reprise de l'ancien profil essayée avec un vrai profil : 143 fichiers copiés à l'identique, l'ancien intact.
- Installateur essayé par-dessus l'ancienne version : même dossier, mêmes raccourcis.
- Vrai launcher en développement : compte repris avec son vrai skin et ses capes, Java installé, 1.21.11 et 26.4.1 installés et ouverts avec tous leurs mods, « 21 modules » prêts, fermeture propre.
- Menus du client rejoués avec les mods du launcher (Sodium, Iris, EntityCulling, LambDynamicLights…) dans les deux versions : réussi. Le décor 3D du menu était cassé par LambDynamicLights : corrigé avec le code de PolyPlus.
- Pas encore testé : première connexion Microsoft complète dans le navigateur avec ce launcher, partie sur un vrai serveur, installation sur un autre PC. Aucune mesure de FPS.

### Menus du jeu repris de PolyPlus (23/12/2026)

- Tests du client réussis (armoire partagée avec le launcher, faux service de Minecraft, temps de jeu) et 1793 tests Rust.
- Essai complet dans le vrai jeu en 1.21.11 et en 26.4.1, à la souris et au clavier : toutes les pages, une cape mise, une tenue enregistrée, le skin d'un autre joueur ajouté, français, petite fenêtre. Principales images contrôlées.
- Menus à 180 FPS en 26.4.1, limite de l'écran, comme avant ces pages.
- Pas encore testé : vrai changement de skin et de cape sur un compte Microsoft (les essais utilisent un faux service), vraie musique dans le lecteur, choix d'un fichier dans la fenêtre de Windows, vrai serveur. Aucune mesure de FPS.

### Musique (23/12/2026)

- Tests réussis : lecture des paroles, choix du bon enregistrement, rien demandé sans titre ni artiste.
- Dans le vrai jeu, en 1.21.11 et en 26.4.1, avec une fausse musique et de fausses paroles : HUD, menu Échap, menu principal, éditeur, pause, autres alphabets.
- Pas encore testé : vraie musique (Spotify, navigateur) avec ses vraies paroles et sa pochette.

## Limitations connues

- En arabe, les lettres d'un titre ne sont pas liées entre elles.


- La portée affichée est celle calculée par le jeu du joueur ; le serveur peut en juger autrement. Le combo se déduit de l'animation de dégâts de la cible.

- La nouvelle interface ajoute environ 24 Mo à télécharger au premier lancement.

- Le client Zenthra n'existe que pour Minecraft 1.21.11 et 26.4.1 avec Fabric ; les autres versions se lancent sans lui.
- Du launcher précédent, le compte et les mondes, réglages du jeu et packs sont repris ; pas les réglages du launcher lui-même.
- Pas de mise à jour automatique : réinstaller par-dessus.
- CurseForge demande une clé personnelle (Paramètres, API).
- Changer la version d'un profil qui contient des mondes peut les abîmer : Zenthra prévient avant.
- Les réglages Java par version viennent de Mojang ou de choix raisonnables ; aucun gain de FPS n'a encore été mesuré.
- L'exécutable n'est pas signé : Windows peut afficher un avertissement.
- async-profiler n'existe pas pour Windows : les mesures Java utiliseront JFR.
- Le social, le vocal, les cosmétiques visibles entre joueurs et l'hébergement de mondes demandent un serveur en ligne, qui a un coût : mis de côté.
