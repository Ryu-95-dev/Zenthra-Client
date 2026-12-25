# Feuille de route de Zenthra

Cahier des charges complet : [docs/CAHIER_DES_CHARGES.md](docs/CAHIER_DES_CHARGES.md) (48 sections, 10 phases).

## Terminé

### Launcher repris de OneClient (22-23/12/2026)

Remplace le launcher Tauri des phases 1 et 2 (décision du propriétaire : partir du code de OneClient). Tout est en Rust.

- Toutes ses pages : accueil, versions, mods, shaders, textures, mondes, captures, journaux, navigateur de mods (Modrinth), armoire (skins, tenues, capes Mojang), statistiques, thèmes, langues, export et import, premier lancement.
- Nom, logo et couleurs de Zenthra ; aucun serveur ni rapport de Polyfrost ; français par défaut.
- Connexion Microsoft de Zenthra, comptes chiffrés par Windows ; compte et profil de l'ancien launcher repris (copiés, jamais effacés).
- Packs livrés avec le launcher : client Zenthra, performances, HUD, confort, utilitaires, en 1.21.1, 1.21.10, 1.21.11, 26.1.2, 26.2, 26.3 et 26.4.1.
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

### Retours du propriétaire (25/12/2026)

- Armoire : « Mon image » aussi sur la page Cape.
- Mods › Ajouter : mods, packs de ressources, shaders et packs de données, depuis Modrinth ou un fichier du PC.
- Mondes et Serveurs : fond noir qui arrive en fondu, cartes animées. Page Serveurs aussi depuis le menu Échap.
- En quittant un serveur : menu de Zenthra, plus la liste de Minecraft.
- Mode Performance : demande Vulkan au prochain lancement, là où le launcher sait le changer (sans shaders).
- Chat et tableau des scores du jeu : à déplacer et agrandir dans l'éditeur du HUD, sans les activer avant.
- Essais en jeu réussis : 1.21.11 (armoire, mods, mondes, serveurs, options, packs, HUD, chat, menus), 26.4.1 et 1.21.1 (HUD et serveurs). 1.21.10, 26.1.2, 26.2 et 26.3 : compilés seulement. Pas testé : la fenêtre de Windows pour choisir un fichier, le départ d'un vrai serveur.

### Menus du jeu repris de PolyPlus (23/12/2026)

- Jouer : monde ou serveur choisi, récents, pages Mondes et Serveurs, musique jouée sur le PC (titre, image, lecture), volume de la musique du jeu.
- Armoire : skins (pseudo, lien, fichier ou glisser-déposer), tenues et capes Minecraft, essayés sur le joueur du décor. Même armoire que dans le launcher. Tout passe par le service officiel de Minecraft.
- Statistiques : temps de jeu, 7 derniers jours, mondes et serveurs les plus joués, totaux. Uniquement sur le PC.
- Actualités : enlevées à la demande du propriétaire (25/12/2026).
- Accueil : attraper le joueur du décor avec la souris ; il se balance, tombe et revient à sa place en marchant. Vérifié dans les deux versions.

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
- Le propriétaire a lancé la 1.21.11 depuis ce launcher. Refait ensuite avec les images de l’accueil, les premiers réglages et les corrections (49 images demandées, 47 reçues). Page d’accueil pas encore vue à l’écran.

### Images de l'accueil (23/12/2026)

- Une image officielle par version de Minecraft (47), chargée chez Mojang puis gardée sur le PC. Seules les adresses sont livrées. Sans internet au premier lancement : fond violet de Zenthra.
- Corrigé : les deux grandes images (1.21.11 et 26.4.1) étaient sur minecraft.net, qui refuse le launcher. Elles viennent du serveur d'images du launcher officiel, et `packs.mjs` refuse une adresse ailleurs ou sans image.

### Vulkan (23/12/2026)

- Réglages d'une version, « Moteur graphique » : OpenGL ou Vulkan. En 26.4.1, c'est l'option du jeu (aussi dans ses paramètres vidéo).
- En 1.21.11, le jeu n'a pas de Vulkan : le launcher met VulkanMod à la place de Sodium, Sodium Extra, Reese's et Iris, et les remet au retour. Pas de shaders avec Vulkan.
- Polydium, le mod de OneClient pour ça, a une licence qui interdit de s'en servir dans un client concurrent : pas repris.
- Limite : revenir à OpenGL rallume les mods de Sodium et Iris, même celui que le joueur avait éteint avant.
- VulkanMod 0.6.8 plante quand la fenêtre vient de changer de taille (ses rapports 848 et 898) : corrigé depuis Zenthra (`VulkanModResizeMixin`).

### Musique (23/12/2026)

- Élément Musique du HUD : pochette, titre, artiste, progression du morceau joué sur le PC. Lecteur dans le menu principal et le menu Échap.
- Élément Paroles, éteint au départ : la ligne chantée, celles d'avant et d'après, décalage réglable. Elles viennent de LRCLIB, qui ne reçoit que le titre, l'artiste, l'album et la durée.
- Module Paroles en 3D, éteint au départ : les mots apparaissent un par un devant le joueur, en relief dans le monde, aux couleurs de la pochette, avec des notes. Taille, distance, épaisseur, couleurs, majuscules et inclinaison réglables. LRCLIB ne donne que l'heure de chaque ligne : celle de chaque mot est estimée.
- Les titres en japonais, coréen, russe, arabe… s'affichent.
- Velora, le lecteur de musique qui n'annonce rien à Windows : Velora écrit `%APPDATA%\Velora\zenthra.json` (titre, moment, paroles) et sa pochette à côté, Zenthra les lit. Ses paroles passent avant celles de LRCLIB. Pause, suivant et précédent commandent Velora. Tout reste sur le PC.

### Écran de bienvenue et corrections (23/12/2026)

- Premiers réglages à la première ouverture du menu, d'après OneClient : carte à gauche, joueur à droite. Narrateur et langue, apparence, écrans de Zenthra ou de Minecraft, HUD, course automatique, effets des mods livrés, touche du menu. Se relance depuis le menu « Plus ».
- Logo de Zenthra (le Z ailé) sans fond dans le chargement, les menus et l'accueil du jeu.
- En français, une voix enregistrée par le créateur remplace celle de Windows sur la carte de bienvenue. La lecture des boutons, si on active le narrateur, garde la voix de Windows.
- Un clic sur le joueur ouvre l'armoire avec un zoom.
- Multijoueur : « Jouer » rejoint le serveur directement, sans l'avertissement du jeu ni sa liste de serveurs.
- Curseurs des options et de Sodium : ils suivent la souris (ils lâchaient au premier changement).
- Armoire, cosmétiques gratuits : 4 pour le dos (ailes qui battent, sac), 8 pour la tête et 8 capes. Dessinés pour Zenthra (`client/tools/cosmetics.mjs`).
- Modèles 3D personnels (24/12/2026) : fichier `.glb` ou `.obj` choisi ou glissé dans l'armoire, pour le dos ou la tête, taille et place réglables. Gardés sur le PC (`config/zenthra/models`).
- Cape personnelle : n'importe quelle image PNG ou JPG, ou une vraie texture de cape, posée aussi sur les élytres.
- Cosmétiques, capes et modèles 3D vus par les autres joueurs de Zenthra, par le même service que le badge. Se coupe dans les réglages.

### Gestion des mods depuis le jeu (23/12/2026)

- Page « Mods » du menu : mods installés avec leur version, leur description et leurs dépendances, recherche, mods éteints, bibliothèques, mises à jour, ajout depuis Modrinth avec les dépendances, changements en attente.
- Éteindre et rallumer sans quitter le jeu pour les mods où c'est possible : AppleSkin, Zoomify, EntityCulling, WaveyCapes, 3D Skin Layers, LambDynamicLights, Continuity, LambdaBetterGrass. Les autres portent « Au redémarrage ».
- Fabric charge les mods une seule fois : ajouter, mettre à jour ou retirer un fichier se fait au redémarrage, par le launcher. Rien n'est effacé, les anciens fichiers vont dans `.zenthra/old`. Si le jeu ne démarre plus, le launcher remet tout comme avant.
- Packs de ressources : bouton pour en ajouter un depuis un fichier ou depuis Modrinth.
- Vulkan se choisit aussi dans les paramètres du jeu ; le changement se fait au redémarrage.

### Boutons et effets visuels (23/12/2026)

- Boutons en léger dégradé, calculé d'après la couleur choisie, dans le jeu et dans le launcher. Deux formes au choix : « Style Zenthra » ou « Style arrondi ».
- Cinq modules éteints au départ, aussi proposés dans les premiers réglages : luminosité maximale (l'obscurité du Warden reste), feu et bouclier plus bas, contour des blocs, monture transparente, flou de mouvement. L'herbe sur les côtés vient du mod LambdaBetterGrass livré.

### Ajouts du cahier des charges (23/12/2026)

- **Scoreboard et Tab** : ceux du serveur, avec place, taille, police, couleurs et espaces au choix.
- **Réglages par serveur**, dans un fichier à part qui n'est jamais partagé.
- **Performances** : historique des FPS sur le PC et trois modes (Petit PC, Performance, Équilibré).
- **Mode minimaliste** : ni décor 3D, ni flou, ni animations, ni panneaux secondaires.
- **Minimap**, éteinte au départ : terrain autour du joueur, sans montrer les autres joueurs ni les créatures.
- **Mode photo**, seulement en solo : le monde est en pause, la caméra se déplace librement, avec champ de vision, heure et météo.
- **Galerie des captures** : par mois, favorites, grande image, suppression vers la corbeille après confirmation.
- **Volumes de Zenthra** : clics des menus et voix d'accueil, dans les options de son.
- **Chat amélioré**, éteint au départ : heure, messages répétés regroupés, historique de 100 à 2000 messages, recherche, emojis (`:nom:`, Tab ou liste). Les emojis sont de simples caractères, visibles par tous.
- **SkyBlock**, éteint au départ : vie, mana, défense, argent, bits et lieu. Zenthra lit seulement ce que Hypixel affiche déjà.
- **Fichier `.zenthra`** pour partager une version du launcher (le `.mrpack` reste possible). Ni compte, ni temps de jeu, ni adresses de serveurs dedans.

- **Musique du menu** au choix : Minecraft, Zenthra ou aucune. Celle de Zenthra est calculée par `client/tools/menu-music.mjs` : aucun droit d'auteur à demander.
- **Emotes** : 12 gestes faits pour Zenthra, dans une roue (touche B, tenue ou pressée). Le joueur est seul à les voir : rien n’est envoyé au serveur. Bouger, frapper ou être touché les arrête.
- **Serveurs favoris** : étoile sur chaque serveur, filtre « Favoris », les favoris d’abord dans le panneau Jouer. Classement par nom, joueurs, ping ou dans son propre ordre (monter, descendre).
- **HUD aux couleurs du thème**, éteint au départ (Zenthra, HUD) : fond, texte et bordure suivent le thème et la couleur choisie. Une couleur choisie pour un élément reste.
- **Minecraft 1.21.1** : le client Zenthra complet, proposé par le launcher avec ses packs.
- **Autres versions de Minecraft** (24/12/2026) : le client Zenthra complet aussi en 1.21.10, 26.1.2, 26.2 et 26.3, proposées par le launcher avec leurs packs.
- **Mise à jour automatique du launcher** (24/12/2026) : `release.mjs` signe l'installateur avec la clé de Zenthra, gardée hors du dépôt ; le launcher refuse un fichier signé par quelqu'un d'autre. Elle servira dès la première version publiée sur GitHub (décision du propriétaire).
- **Packs vérifiés** (24/12/2026) : `packs.mjs` contrôle que les mods d'une version s'acceptent entre eux, prend un modèle plus ancien s'il le faut et ne propose pas un mod qui bloquerait le jeu. Il a trouvé et corrigé la 26.1.2 et la 26.2, où Sodium 0.9.4 refusait Iris.
- **Badge « joue avec Zenthra »** (24/12/2026) : logo devant le pseudo dans le Tab et au-dessus de la tête. Le joueur prouve son identité avec la clé de chat que Mojang lui donne : ni mot de passe ni jeton n'est envoyé. Le service (`service/`) ne garde que l'identifiant public des joueurs présents, effacé moins d’une heure après leur départ. Un seul réglage montre ou cache le sien et ceux des autres.
- **Replays** : le mod Flashback, proposé par le launcher en 1.21.11, éteint au départ, essayé avec le HUD de Zenthra (pas un enregistrement complet). Il pèse 210 Mo ; pas de version 26.4.1 pour l'instant.

## En cours

- Rien. Bureau mis à jour le 24/12/2026 avec tout ce qui précède.

## Mis de côté

- Décision du propriétaire (23/12/2026) : **rien de payant**. Amis, groupes, vocal, partage de musique, cosmétiques visibles par les autres et hébergement de mondes demandent un serveur payant : pas développés, aucun bouton affiché.

## À faire

- **Launcher** : publier une version sur GitHub pour que la mise à jour automatique serve, retirer `launcher/` (Tauri) quand le nouveau aura fait ses preuves.
- **Service Zenthra** (badge, cosmétiques, modèles 3D) : en ligne sur le compte Cloudflare du propriétaire, relié au client (`Badge.ADDRESS`). Reste à l'essayer entre deux vrais joueurs. Le même service rendrait possibles, en petit, les amis et la musique partagée.
- **Expérience OneClient, suite** (consigne prioritaire, tableau dans `docs/COMPOSANTS_TIERS.md`) : cosmétiques, social, notifications. Chacun arrive avec sa phase.
- **Phase 3, suite** : Minecraft 1.21.8 et plus anciennes (autre façon de dessiner et de lire le clavier). Les pages Social et Marketplace de OneClient viendront avec leurs phases : elles demandent nos propres serveurs.
- **Phase 5** mods et profils partageables. **Phase 6** performances.
- **Phase 7** personnalisation et musique. **Phase 10** finalisation.
- Repoussé depuis la phase 2 : démarrage accéléré de Java (à mesurer en phase 6).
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

### Retours du propriétaire (25/12/2026)

- Armoire : « Mon image » aussi sur la page Cape.
- Mods › Ajouter : mods, packs de ressources, shaders et packs de données, depuis Modrinth ou un fichier du PC.
- Mondes et Serveurs : fond noir qui arrive en fondu, cartes animées. Page Serveurs aussi depuis le menu Échap.
- En quittant un serveur : menu de Zenthra, plus la liste de Minecraft.
- Mode Performance : demande Vulkan au prochain lancement, là où le launcher sait le changer (sans shaders).
- Chat et tableau des scores du jeu : à déplacer et agrandir dans l'éditeur du HUD, sans les activer avant.
- Essais en jeu réussis : 1.21.11 (armoire, mods, mondes, serveurs, options, packs, HUD, chat, menus), 26.4.1 et 1.21.1 (HUD et serveurs). 1.21.10, 26.1.2, 26.2 et 26.3 : compilés seulement. Pas testé : la fenêtre de Windows pour choisir un fichier, le départ d'un vrai serveur.

### Menus du jeu repris de PolyPlus (23/12/2026)

- Tests du client réussis (armoire partagée avec le launcher, faux service de Minecraft, temps de jeu) et 1793 tests Rust.
- Essai complet dans le vrai jeu en 1.21.11 et en 26.4.1, à la souris et au clavier : toutes les pages, une cape mise, une tenue enregistrée, le skin d'un autre joueur ajouté, français, petite fenêtre. Principales images contrôlées.
- Menus à 180 FPS en 26.4.1, limite de l'écran, comme avant ces pages.
- Pas encore testé : vrai changement de skin et de cape sur un compte Microsoft (les essais utilisent un faux service), vraie musique dans le lecteur, choix d'un fichier dans la fenêtre de Windows, vrai serveur. Aucune mesure de FPS.

### Musique (23/12/2026)

- Tests réussis : lecture des paroles, choix du bon enregistrement, rien demandé sans titre ni artiste.
- Dans le vrai jeu, en 1.21.11 et en 26.4.1, avec une fausse musique et de fausses paroles : HUD, menu Échap, menu principal, éditeur, pause, autres alphabets.
- Velora : la liaison essayée avec de vrais morceaux, sans le son (titre, paroles, pochette, pause, suivant, fermeture) ; l'affichage dans le jeu essayé en 1.21.11 avec un faux morceau.
- Velora et le jeu ensemble, dans une vraie partie en 1.21.11 : les paroles s'affichent (confirmé par l'utilisateur).
- Pas encore testé : Spotify ou un navigateur avec leurs vraies paroles.

### Écran de bienvenue et corrections (23/12/2026)

- Dans le vrai jeu en 1.21.11 et en 26.4.1 : toutes les pages de l'écran de bienvenue, avec les mods du launcher ; clic sur le joueur ; curseur tiré à la souris ; bouton Jouer du multijoueur sans avertissement ; cosmétiques du dos debout, accroupi, avec plastron, élytres et de face.
- Pas encore testé : vrai serveur, narrateur à l'oreille, cosmétiques en nageant, avec une cape ou avec les mods de skin en relief.

### Ajouts du cahier des charges (23/12/2026)

- Dans le vrai jeu, en 1.21.11 et en 26.4.1, avec images contrôlées : scoreboard et Tab, minimap, historique et modes de performance, mode photo, galerie, chat, SkyBlock, musique du menu, mode minimaliste, options, page Mods. Export et import d’un `.zenthra` essayés par les tests du launcher.
- **1.21.1** : Fabric n’a pas d’essais en jeu pour cette version, Zenthra a donc son propre pilote (`client/versions/1.21.1/src/gametest`), qui joue les mêmes essais que les autres versions, images contrôlées.
- Avec Vulkan en 1.21.11 : HUD, minimap et effets visuels. Le flou de mouvement y faisait planter le jeu : corrigé.
- Vrai launcher et vrai jeu en 1.21.11, avec les données d’essai : mod retiré puis confirmé par le jeu ; mod cassé ajouté exprès, le jeu ne démarre pas, le launcher le retire au lancement suivant et le jeu repart ; passage à Vulkan puis retour à OpenGL.
- Vrai launcher en 1.21.1 : version ajoutée toute seule à une installation existante, téléchargée et ouverte avec ses 38 mods (Sodium et Iris compris), décor et vrai skin affichés.
- Connexion à Hypixel depuis la 1.21.11 (salon, chat, retour au menu), sans erreur.
- Fenêtre du jeu réduite puis rouverte : menu, éditeur et HUD restent bons (corrigé). En 1.21.1, deux actions peuvent maintenant partager une touche.
- Cosmétiques en 1.21.1, 1.21.11 et 26.4.1, images contrôlées : tous les objets, avec casque, plastron, cape et élytres.
- Pas encore testé : SkyBlock sur le vrai serveur d'Hypixel (essayé avec les mêmes lignes en solo), vraie suppression d'une capture vers la corbeille.

### Autres versions, chargeurs et badge (24/12/2026)

- Vrai launcher et vrai jeu, avec tous les mods des packs : 1.21.10, 26.1.2, 26.2 et 26.3 installées et ouvertes, décor et vrai skin affichés.
- Forge 1.20.1 et NeoForge 1.21.1 installés et ouverts jusqu'au menu de Minecraft, sans le client Zenthra.
- Modèles 3D : 8 essais de lecture de fichiers ; dans le vrai jeu en 1.21.1, 1.21.11 et 26.4.1, images contrôlées : ajout, réglage, modèle sur soi, modèle et chapeau d'un autre joueur (simulé), suppression. Service complet essayé sur le PC avec de fausses clés. Pas encore testé : entre deux vrais joueurs, fenêtre de Windows pour choisir le fichier.
- Cape personnelle : 5 essais de lecture d'images ; dans le vrai jeu en 1.21.1, 1.21.11 et 26.4.1, images contrôlées, avec ailes et élytres.
- Service en ligne, vrai compte, vrai serveur (Hypixel, 1.21.11) : joueur reconnu, cosmétiques annoncés, modèle 3D envoyé puis repris à l'identique.
- Badge : 16 essais du service et 7 du client ; vrai compte reconnu par le service, lancé sur le PC, avec la vraie signature de Mojang.
- Shaders en 1.21.1 : Iris avec Complementary Reimagined dans une vraie partie, avec le HUD, la minimap et le menu Échap.
- Voix d'accueil : le son qui sort vraiment du jeu a été mesuré, 7 secondes à l'ouverture de la carte.
- HUD : un élément jamais déplacé se pose sur une place libre quand il arrive sur un autre (minimap sur la musique et les effets, inventaire sur les touches). Vérifié avec tout allumé.
- Installateur 0.4.0 fabriqué, signature vérifiée. Pas encore installé sur le bureau : Zenthra y est ouvert.
- Fenêtre réduite dans le vrai jeu (26.4.1) : le jeu continue sans planter. L'image après réouverture reste à vérifier.

## Limitations connues

- Un nouveau mod ne s'ajoute pas sans redémarrer le jeu : Fabric ne le permet pas.
- Monture transparente : sa selle et son armure ne se voient plus. Zoomify n'existe pas encore en 26.4.1.

- En arabe, les lettres d'un titre ne sont pas liées entre elles.


- La portée affichée est celle calculée par le jeu du joueur ; le serveur peut en juger autrement. Le combo se déduit de l'animation de dégâts de la cible.

- La nouvelle interface ajoute environ 24 Mo à télécharger au premier lancement.

- Le client Zenthra existe pour Minecraft 1.21.1, 1.21.10, 1.21.11, 26.1.2, 26.2, 26.3 et 26.4.1 avec Fabric ; les autres versions se lancent sans lui, comme Forge et NeoForge.
- En 1.21.1, les options que cette version n’a pas sont cachées (limite de FPS en cas d’inactivité, vignette, apparition des chunks, distance des nuages, filtrage des textures, souris inversée horizontalement…).
- Du launcher précédent, le compte et les mondes, réglages du jeu et packs sont repris ; pas les réglages du launcher lui-même.
- Mise à jour automatique prête, mais rien n'est encore publié : d'ici là, réinstaller par-dessus.
- CurseForge demande une clé personnelle (Paramètres, API). Décision du propriétaire (24/12/2026) : Modrinth suffit.
- Changer la version d'un profil qui contient des mondes peut les abîmer : Zenthra prévient avant.
- Les réglages Java par version viennent de Mojang ou de choix raisonnables ; aucun gain de FPS n'a encore été mesuré.
- L'exécutable n'est pas signé : Windows peut afficher un avertissement.
- async-profiler n'existe pas pour Windows : les mesures Java utiliseront JFR.
- Le social, le vocal, les cosmétiques visibles entre joueurs et l'hébergement de mondes demandent un serveur en ligne, qui a un coût : mis de côté.
