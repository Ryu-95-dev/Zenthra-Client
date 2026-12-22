# ZENTHRA CLIENT — MASTER DEVELOPMENT PROMPT
Complete Minecraft Client & Rust Launcher
Tu es un développeur senior spécialisé en Rust, Java, Kotlin, Minecraft, Fabric, Tauri, React, TypeScript, conception d’interfaces et optimisation des performances.
Ta mission est de développer ZENTHRA CLIENT, un client Minecraft Java complet, moderne, fluide, personnalisable et réellement fonctionnel.
Zenthra doit pouvoir rivaliser avec OneClient, Lunar Client et les autres clients Minecraft populaires.
Le projet doit comprendre

* Un launcher desktop développé principalement en Rust.
* Un client intégré directement dans Minecraft.
* Des menus Minecraft personnalisés.
* Des mods et modules intégrés.
* Un système HUD complet.
* Des optimisations poussées.
* Des fonctionnalités sociales.
* Une garde-robe et des cosmétiques gratuits.
* Un système musical avec paroles et partage facultatif entre amis.
* Un système de profils partageables.

PRIORITÉ ABSOLUE
Les FPS, la fluidité, la stabilité et la réactivité sont les priorités absolues de Zenthra.
Chaque nouvelle fonctionnalité doit être évaluée sur son impact réel sur les performances.
Le résultat doit être professionnel, léger et utilisable quotidiennement.
Ne développe aucune simple maquette présentée comme une fonctionnalité terminée.
1. TECHNOLOGIES
Launcher

* Rust comme langage principal.
* Tauri 2.
* React.
* TypeScript.
* CSS personnalisé.
* Tokio pour les opérations asynchrones.
* Cargo.
* Architecture modulaire.
* Communication frontend/backend avec les commandes Tauri.
* Installateur Windows.

Le launcher doit fonctionner sans Electron.
Client Minecraft

* Java.
* Kotlin lorsque pertinent.
* Fabric comme premier loader.
* Gradle.
* Fabric API.
* Mixins lorsque nécessaires.
* API adaptées aux versions Minecraft ciblées.

Prévoir une architecture permettant d’ajouter progressivement d’autres loaders compatibles.
Minecraft reste exécuté sur Java.
2. IDENTITÉ VISUELLE ZENTHRA
Créer une identité originale et reconnaissable.
S’inspirer de la qualité et de la simplicité des interfaces de OneClient.
Direction artistique

* Noir.
* Gris anthracite.
* Blanc.
* Gris clair.
* Couleur d’accent personnalisable.
* Violet comme couleur d’accent initiale proposée.
* Typographie moderne.
* Icônes cohérentes.
* Coins légèrement arrondis.
* Panneaux compacts.
* Transparence légère lorsque pertinente.
* Flou discret et facultatif.
* Animations courtes et fluides.
* Espacements maîtrisés.

À éviter

* Grosses cartes inutiles.
* Énormes titres.
* Dégradés excessifs.
* Ombres exagérées.
* Boutons surdimensionnés.
* Effets visuels coûteux.
* Animations permanentes inutiles.
* Interfaces génériques de type dashboard SaaS.

Zenthra doit posséder sa propre identité visuelle.
Tous les menus doivent partager cette identité.
3. THÈMES PERSONNALISABLES
Créer un système de thèmes disponible dans le launcher et dans les menus Minecraft.
Fonctionnalités

* Thème sombre par défaut.
* Couleur d’accent personnalisable.
* Transparence réglable.
* Flou activable et désactivable.
* Thèmes prédéfinis.
* Création de thèmes personnels.
* Sauvegarde des thèmes.
* Aperçu en direct.
* Application immédiate des changements.
* Importation et exportation facultatives des thèmes.

Les thèmes doivent pouvoir être appliqués aux menus et au HUD.
Prévoir un mode visuel léger pour les PC modestes.
4. LAUNCHER — HOME
Créer une page d’accueil desktop minimaliste.
Afficher

* Logo Zenthra.
* Pseudo Minecraft.
* Skin du joueur.
* Bouton PLAY.
* Sélecteur de versions.
* Sélecteur de profils.
* Statut du compte.
* Accès aux paramètres.
* Accès au gestionnaire de mods.
* Accès à la garde-robe.
* Accès aux profils.
* Actualités facultatives.

Le bouton PLAY doit réellement démarrer Minecraft.
Prévoir

* Installation automatique.
* Téléchargement des fichiers nécessaires.
* Barre de progression.
* Pourcentage.
* Annulation.
* Gestion des erreurs.
* Logs.
* Réparation des fichiers nécessaires au lancement.

5. CONFIGURATION AU PREMIER LANCEMENT
Créer un écran de configuration guidée lors de la première utilisation.
Permettre de choisir

* Langue.
* Thème.
* Couleur d’accent.
* Quantité de RAM.
* Profil de performance.
* Modules souhaités.
* Préférences visuelles.

Proposer des réglages raisonnables selon les ressources du PC.
L’utilisateur doit pouvoir modifier ces choix plus tard.
Prévoir un avertissement lorsque la quantité de RAM attribuée semble inadaptée.
6. AUTHENTIFICATION MICROSOFT
Implémenter l’authentification officielle Microsoft et Minecraft.
Fonctionnalités

* Connexion officielle Microsoft.
* Authentification Minecraft.
* Vérification de licence.
* Gestion des sessions.
* Renouvellement des sessions.
* Plusieurs comptes.
* Déconnexion.
* Stockage des informations de session dans le stockage sécurisé du système.

Ne jamais stocker de mots de passe en clair.
Utiliser les mécanismes officiels adaptés à Minecraft Java.
7. MOTEUR DE LANCEMENT MINECRAFT
Créer un moteur de lancement complet en Rust.
Fonctionnalités

* Installation Vanilla.
* Installation Fabric.
* Prévoir Forge et NeoForge.
* Détection Java.
* Gestion des versions.
* Gestion des bibliothèques.
* Gestion des natives.
* Gestion des assets.
* Gestion du classpath.
* Construction des arguments JVM.
* Lancement du processus Java.
* Gestion des logs.
* Détection des erreurs.
* Fermeture propre du jeu.

Utiliser les métadonnées officielles Minecraft.
Prévoir une architecture évolutive.
8. MODRINTH ET CURSEFORGE
Créer un gestionnaire de mods intégré.
Prendre en charge

* Modrinth.
* CurseForge lorsque les conditions d’accès et de distribution le permettent.

Permettre de rechercher

* Mods.
* Modpacks.
* Resource Packs.
* Shaders.

Fonctionnalités

* Recherche.
* Filtres.
* Catégories.
* Versions Minecraft.
* Fabric.
* Forge.
* NeoForge.
* Quilt lorsque compatible.
* Installation en un clic.
* Mise à jour.
* Désinstallation.
* Gestion des dépendances.
* Détection des incompatibilités.
* Progression des téléchargements.

Afficher

* Nom.
* Auteur.
* Description.
* Image.
* Téléchargements.
* Versions disponibles.
* Compatibilité.

Prévoir un catalogue de mods recommandés.
Informer l’utilisateur lorsqu’un redémarrage de Minecraft est nécessaire.
Les modules internes compatibles doivent pouvoir être activés ou désactivés pendant le jeu.
Respecter les conditions des API et les licences des mods.
9. PACKS DE MODS EN UN CLIC
Créer des packs prêts à utiliser.
Packs proposés

* PvP.
* Survival.
* Vanilla.
* Performance.
* Low End.
* Balanced.
* SkyBlock.
* Modded.

Chaque pack doit sélectionner des mods compatibles avec la version de Minecraft et le loader.
L’utilisateur doit pouvoir personnaliser le pack avant et après installation.
Afficher clairement les mods ajoutés.
10. PROFILS MINECRAFT
Créer un système de profils indépendants.
Chaque profil possède

* Version Minecraft.
* Loader.
* Liste des mods.
* Resource Packs.
* Shaders.
* RAM.
* Arguments JVM.
* Paramètres graphiques.
* Modules Zenthra activés.
* Configuration HUD.
* Thème choisi.

Actions disponibles

* Create Profile.
* Rename Profile.
* Duplicate Profile.
* Delete Profile.
* Import Profile.
* Export Profile.

Profils automatiques par serveur
Permettre d’associer un profil HUD et des réglages à un serveur.
Lorsqu’un joueur rejoint ce serveur, proposer ou appliquer automatiquement les réglages associés selon ses préférences.
Cette fonction doit être désactivable.
11. IMPORTATION ET EXPORTATION
Créer un système complet de partage.
Formats pris en charge

* `.zenthra`
* `.zip` compatible.
* `.mrpack` lorsque compatible.

Format natif `.zenthra`
Créer une archive contenant

* `manifest.json`
* `profile.json`
* `mods.json`
* `zenthra-config/`
* `hud/`
* `resourcepacks/` lorsque sélectionnés.
* `shaders/` lorsque sélectionnés.

Prévoir une version du format et des migrations futures.
Importation
Permettre

* Sélection d’un fichier.
* Glisser-déposer.
* Importation depuis un dossier.

Afficher un aperçu avec

* Nom.
* Auteur.
* Description.
* Version Minecraft.
* Loader.
* Nombre de mods.
* Resource Packs.
* Shaders.
* Modules Zenthra.
* Configuration HUD.
* Dépendances manquantes.
* Incompatibilités.

Demander confirmation avant d’importer ou de remplacer un profil.
Exportation
Permettre de sélectionner les éléments à partager.
Inclure les configurations et paramètres nécessaires.
Ne jamais inclure les sessions Microsoft ni les données personnelles.
Respecter les autorisations de redistribution des mods et ressources.
Traiter les archives avec les protections appropriées.
12. OPTIMISATION — PRIORITÉ ABSOLUE
Stratégie initiale
Au début du développement, utiliser les optimisations existantes compatibles de OneClient et de ses composants open source.
Réutiliser les composants pertinents lorsque leurs licences le permettent.
Proposer notamment, selon la version

* Sodium.
* Lithium.
* FerriteCore.
* ImmediatelyFast.
* Entity Culling.
* Autres optimisations pertinentes après vérification de leur compatibilité.

Ne pas installer plusieurs mods qui réalisent des optimisations contradictoires.
Optimisations propres à Zenthra
Une fois le client stable

* Identifier les limites de performances.
* Tester des optimisations développées pour Zenthra.
* Comparer chaque changement à la version précédente.
* Conserver les changements qui apportent un bénéfice mesurable.
* Vérifier les régressions et la stabilité.

Objectifs de mesure
Mesurer

* FPS moyens.
* FPS minimums pertinents.
* 1 % lows.
* Temps de rendu des images.
* Micro-saccades.
* RAM utilisée.
* Temps de lancement.
* Impact des modules.
* Stabilité sur les longues sessions.

Comparaisons
Lorsque possible, comparer

* Minecraft Vanilla.
* Zenthra.
* OneClient.
* Lunar Client.

Utiliser le même matériel, les mêmes versions comparables, les mêmes réglages et des scènes similaires.
Ne jamais annoncer de gains FPS sans mesure.
Modes de performance
Créer

* Low End.
* Balanced.
* Performance.

Prévoir un mode économie qui réduit les animations et effets facultatifs.
Les fonctionnalités coûteuses doivent pouvoir être désactivées individuellement.
Historique des performances
Permettre de consulter les résultats des sessions précédentes

* FPS moyens.
* Saccades.
* RAM.
* Durée de session.

L’enregistrement doit être facultatif.
Permettre d’effacer l’historique.
Prévoir un diagnostic permettant de comprendre les principales causes de baisse de performances lorsque les mesures disponibles le permettent.
13. ZENTHRA CORE
Créer un véritable système interne pour Minecraft.
Le Core doit gérer

* Modules.
* Événements.
* Rendu.
* Entrées clavier.
* Configuration.
* HUD.
* Profils.
* Sauvegardes.
* Thèmes.
* Raccourcis.

Chaque module doit être indépendant.
Prévoir une architecture permettant d’ajouter facilement des modules.
Éviter de faire tourner les modules désactivés inutilement.
Les fonctionnalités internes doivent être intégrées sans installation manuelle supplémentaire.
14. MINECRAFT MAIN MENU — PRIORITÉ ABSOLUE
Remplacer le menu principal Minecraft par un menu Zenthra intégré au jeu.
S’inspirer de l’expérience visuelle du menu OneClient.
Décor

* Décor Minecraft 3D en plein écran.
* Paysage animé.
* Mouvement lent de caméra.
* Skin réel du joueur en 3D.
* Logo Zenthra en haut à gauche.
* Navigation en haut.
* Panneaux flottants discrets.
* Transparence réglable.
* Animations légères.

Réutilisation du lobby 3D de OneClient
Pour le décor 3D du menu principal Zenthra, examine en priorité l’implémentation du lobby dans le dépôt officiel https://github.com/Polyfrost/PolyPlus.
Réutilise et adapte directement le système existant de rendu des scènes, de caméra et d’affichage du joueur lorsque sa licence le permet.
Respecte les obligations GPL et vérifie séparément les droits sur les ressources visuelles.
Crée une identité Zenthra pour les menus, les couleurs et les détails. Le lobby doit fonctionner réellement dans Minecraft et rester léger en FPS.
Prévois un décor par défaut autorisé et la possibilité de sauvegarder ses propres scènes.
Décors personnalisés
Permettre, lorsque les conditions techniques le permettent, de sauvegarder une scène depuis un monde ou un lobby joué.
Créer une bibliothèque de décors.
Exemples

* Forêt.
* Montagnes.
* Lobby PvP.
* Décor de nuit.
* Décor personnel sauvegardé.

Permettre

* Choisir un décor.
* Renommer un décor.
* Supprimer un décor.
* Mettre un décor en favori.
* Choisir l’heure affichée lorsque possible.

Toute cette personnalisation doit être facultative.
Prévoir un décor léger par défaut.
Skin 3D

* Afficher le véritable skin du joueur.
* Rotation interactive.
* Animation légère.
* Affichage des cosmétiques compatibles.
* Mise à jour après changement de skin.

Navigation
Prévoir les pages

* Jouer.
* Wardrobe.
* Social.
* Marketplace.
* Statistiques.
* Actualités.
* Paramètres.

Les fonctions qui nécessitent un service en ligne doivent gérer correctement les situations où ce service est indisponible.
15. SOLO / MULTIJOUEUR
Créer un panneau principal en bas à droite du Main Menu.
Solo

* Onglet Solo.
* Mondes récents.
* Nom et aperçu du monde.
* Bouton PLAY.
* Accès à la liste complète des mondes.

Multijoueur

* Onglet Multijoueur.
* Serveurs récents.
* Serveurs favoris.
* Icône du serveur.
* Nom.
* Ping lorsque disponible.
* Nombre de joueurs lorsque disponible.
* Bouton PLAY.
* Connexion rapide.
* Accès à la liste complète des serveurs.

Permettre de classer les serveurs et de les retrouver facilement.
Le panneau doit rester compact.
16. MENU ÉCHAP — PRIORITÉ TRÈS HAUTE
Créer un menu de pause personnalisé intégré dans Minecraft.
Design

* Jeu en arrière-plan.
* Flou léger facultatif.
* Skin 3D du joueur à gauche ou au centre.
* Actions à droite.
* Bouton principal moderne.
* Panneaux discrets.
* Même thème que le Main Menu.

Actions

* Retour au jeu.
* Paramètres.
* Liste des serveurs.
* Succès ou progrès lorsque disponibles.
* Statistiques.
* Mods.
* Garde-robe.
* Social.
* Déconnexion.

Informations
Afficher lorsque disponibles

* Skin.
* Pseudo.
* Serveur actuel.
* Ping.
* FPS.
* Nombre de joueurs.

Respecter le fonctionnement de pause de Minecraft en solo et en multijoueur.
Permettre de revenir au menu Échap classique.
17. SETTINGS — PRIORITÉ TRÈS HAUTE
Créer un menu de paramètres complet intégré à Minecraft.
S’inspirer de la disposition des paramètres OneClient.
Interface

* Barre de recherche à gauche.
* Navigation verticale.
* Panneau de réglages à droite.
* Onglets horizontaux lorsque nécessaire.
* Curseurs.
* Interrupteurs ON/OFF.
* Boutons Appliquer lorsque nécessaires.
* Réinitialisation par catégorie.
* Sauvegarde des préférences.

Catégories Minecraft

* Vidéo.
* Son.
* Commandes.
* Skin.
* Langue.
* Chat.
* Multijoueur.
* Resource Packs.

Catégories Zenthra

* Général.
* Performance.
* Cosmétiques.
* Lobby.
* Main Menu.
* Thèmes.
* HUD.
* Modules.
* Social.
* Musique.
* Confidentialité.

Paramètres vidéo

* FOV.
* Distance d’affichage.
* Luminosité.
* Échelle de l’interface.
* Plein écran.
* Résolution.
* Limite FPS.
* VSync.
* Graphismes.
* Nuages.
* Particules.
* Effets de caméra.

Appliquer immédiatement les changements lorsque possible.
Prévoir une validation pour les réglages qui nécessitent une confirmation.
18. MENU RIGHT SHIFT
Créer le menu de configuration principal des modules Zenthra.
Touche par défaut
RIGHT SHIFT
Interface
À gauche

* Overview.
* Combat.
* HUD.
* Visual.
* Movement.
* Utility.
* Settings.

Au centre

* Liste des modules.
* Nom.
* Description courte.
* Interrupteur ON/OFF.

À droite

* Paramètres du module sélectionné.

En haut

* Logo Zenthra.
* Recherche.
* Fermeture.

Fonctionnalités

* Recherche des modules.
* Favoris.
* Sauvegarde automatique.
* Modifications immédiates.
* Raccourcis personnalisables.
* Aperçu des réglages.
* Gestion correcte des entrées clavier et souris.

Right Shift ouvre et ferme le menu.
Échap ferme le menu.
19. MODULES INTÉGRÉS
Créer des modules indépendants et personnalisables.
Combat — affichage et confort compatibles avec les règles des serveurs

* Reach Display informatif.
* Hit Color.
* Combo Counter.
* Target HUD.

Reach Display doit afficher uniquement les informations disponibles légitimement.
Hit Color doit être purement visuel.
Aucun module ne doit automatiser les actions de combat ou contourner les règles des serveurs.
HUD

* FPS Counter.
* Ping Display.
* CPS Counter.
* Keystrokes.
* Armor HUD.
* Potion HUD.
* Coordinates.
* Direction HUD.
* Stopwatch.
* Clock.
* Memory Display.
* Server Information.
* Inventory HUD.

Visual

* Custom Crosshair.
* Fullbright lorsque autorisé.
* Motion Blur facultatif.
* Item Physics.
* Custom Animations.
* Hit Color.

Movement

* Toggle Sprint.
* Toggle Sneak lorsque autorisé.
* Freelook lorsque autorisé.
* Zoom.

Utility

* Waypoints lorsque autorisés.
* Timer.
* Session Information.
* Configuration Manager.
* Chat amélioré.

Les fonctionnalités doivent respecter les règles des serveurs.
20. HUD SYSTEM
Créer un HUD moderne et entièrement personnalisable.
Éléments

* FPS.
* Ping.
* CPS.
* Keystrokes.
* Armor HUD.
* Potion HUD.
* Coordinates.
* Direction.
* Combo Counter.
* Clock.
* Reach Display.
* Music HUD.
* Lyrics HUD.

Personnalisation

* Position.
* Taille.
* Couleur.
* Transparence.
* Police.
* Alignement.
* Espacement.
* Bordures.
* Arrondis.
* Échelle globale.

Presets

* Minimal.
* PvP.
* Competitive.
* Clean.
* Full.

Permettre de sauvegarder ses propres configurations.
21. HUD EDITOR — PRIORITÉ TRÈS HAUTE
Créer un éditeur visuel accessible depuis Right Shift.
Déplacement
Chaque élément HUD doit pouvoir être déplacé librement avec la souris.
Redimensionnement direct à la souris
Fonctionnalité essentielle

* Afficher une petite poignée dans le coin inférieur gauche de chaque élément.
* Permettre de saisir cette poignée avec la souris.
* Agrandir ou rétrécir l’élément en tirant le coin.
* Afficher le résultat immédiatement.
* Éviter de devoir ouvrir les paramètres de taille.
* Conserver les proportions lorsque nécessaire.
* Prévoir des limites de taille raisonnables.

Autres fonctionnalités

* Grille d’alignement.
* Guides intelligents.
* Alignement sur les autres éléments.
* Prévisualisation.
* Verrouillage.
* Réinitialisation.
* Sauvegarde.
* Annulation de la dernière modification lorsque possible.

Afficher des données de démonstration pendant l’édition lorsque les données réelles sont indisponibles.
22. PARAMÈTRES DES MODULES
Chaque module doit posséder ses propres réglages.
Hit Color

* Enable.
* Color.
* Intensity.
* Duration.
* Preview.

Keystrokes

* Enable.
* Size.
* Color.
* Opacity.
* Spacing.
* Show CPS.

Reach Display

* Enable.
* Position.
* Text Size.
* Color.
* Decimal Precision.

Les modifications doivent être visibles immédiatement lorsque possible.
23. CUSTOM CROSSHAIR EDITOR
Créer un éditeur de viseur.
Fonctionnalités

* Dessiner son propre viseur.
* Modifier la couleur.
* Modifier la taille.
* Modifier l’épaisseur.
* Modifier l’espacement.
* Aperçu en direct.
* Sauvegarder plusieurs modèles.
* Importer et exporter des configurations.

Zoom avancé
Zoom réglable avec la molette.

* Niveau de zoom personnalisable.
* Transition facultative.
* Raccourci personnalisable.

24. PERSONNALISATION DES INTERFACES DE JEU
Prévoir progressivement

* Scoreboard Editor.
* Tab Editor.
* Inventory HUD.
* Animation Editor.
* Personnalisation du chat.
* Minimap lorsque autorisée.
* Mode photo en solo.

Les options doivent respecter les règles des serveurs.
Éviter les informations ou fonctionnalités interdites par certains serveurs.
25. WARDROBE ET COSMÉTIQUES
Créer une garde-robe complète.
Fonctionnalités

* Gestion des skins.
* Importation de skins PNG.
* Aperçu 3D.
* Favoris.
* Tenues.
* Capes.
* Wings.
* Accessoires.
* Emotes.
* Animations cosmétiques.

Marketplace gratuite
Créer une boutique de cosmétiques Zenthra gratuits.
Permettre de

* Parcourir les collections.
* Prévisualiser les objets sur son skin.
* Ajouter aux favoris.
* Équiper un cosmétique.
* Changer de tenue.

Utiliser des ressources originales ou autorisées.
Visibilité entre joueurs
Les cosmétiques Zenthra doivent être visibles par les autres joueurs Zenthra lorsque le système réseau compatible est disponible.
Permettre à chaque joueur de choisir les cosmétiques qu’il souhaite voir

* Tout le monde.
* Amis uniquement.
* Ses propres cosmétiques uniquement.
* Aucun cosmétique.

Ne jamais promettre une visibilité universelle auprès des joueurs qui n’utilisent pas Zenthra.
Roue d’emotes
Créer une roue interactive.

* Sélection rapide.
* Emotes gratuites.
* Favoris.
* Raccourci personnalisable.
* Animations visibles entre joueurs compatibles.
* Option de désactivation.

26. ZENTHRA SOCIAL
Créer un système d’amis et de communication.
Fonctionnalités

* Liste d’amis.
* Demandes d’amitié.
* Statut en ligne.
* Messages privés.
* Discussions de groupe.
* Invitations.
* Blocage de joueurs.
* Paramètres de confidentialité.

Afficher les informations de présence uniquement selon les choix de l’utilisateur.
Créer un badge Zenthra permettant d’identifier les joueurs compatibles qui souhaitent l’afficher.
27. PARTIES DE GROUPE
Créer un système de Party.
Permettre de

* Créer un groupe.
* Inviter des amis.
* Accepter ou refuser une invitation.
* Quitter un groupe.
* Désigner un chef.
* Discuter ensemble.
* Rejoindre un serveur ensemble.

Quand le chef choisit un serveur, proposer aux membres de le rejoindre.
Chaque membre doit pouvoir refuser.
Permettre de désactiver les invitations et les propositions de déplacement collectif.
28. CHAT VOCAL FACULTATIF
Créer un vocal de Party.
Fonctionnalités

* Vocal activable et désactivable.
* Push-to-talk.
* Réglage du micro.
* Réglage du volume.
* Couper son micro.
* Couper un participant.
* Choisir le périphérique audio.
* Indicateur de personne qui parle.

Deux modes
Mode appel
Entendre les membres de la Party indépendamment de leur position.
Mode proximité
Entendre les membres compatibles selon leur distance dans le jeu, lorsque les données nécessaires sont disponibles.
Permettre de changer de mode.
Le vocal doit être désactivable complètement.
Aucun accès au microphone ne doit être nécessaire lorsque le vocal est désactivé.
29. PINGS ENTRE JOUEURS ZENTHRA — PRIORITÉ TRÈS HAUTE
Créer un système de pings inspiré du fonctionnement de Fortnite.
Un joueur doit pouvoir marquer manuellement

* Un endroit.
* Une direction.
* Un joueur aperçu.
* Un objet.
* Un point d’intérêt.
* Un danger.

Les amis ou membres de Party compatibles doivent pouvoir voir le marqueur.
Fonctionnement

* Marqueur visuel.
* Distance lorsque disponible.
* Nom de l’auteur.
* Durée limitée.
* Couleur personnalisable.
* Raccourci clavier ou souris.
* Roue de sélection facultative.
* Sons réglables.

Les pings doivent résulter d’une action volontaire du joueur.
Ne pas créer de détection automatique d’ennemis cachés.
Respecter les règles des serveurs.
Permettre de désactiver les pings reçus ou certains sons.
30. CHAT AMÉLIORÉ
Créer des améliorations facultatives du chat.
Fonctionnalités

* Recherche dans les messages disponibles.
* Personnalisation de l’affichage.
* Emojis.
* Sélecteur d’emojis.
* Suggestions d’emojis.
* Messages privés Zenthra.
* Discussions de groupe.

Respecter les fonctionnalités et restrictions du chat Minecraft.
31. ZENTHRA MUSIC — FONCTIONNALITÉ MUSICALE
Créer un système musical intégré.
Prendre comme référence fonctionnelle le mod
https://modrinth.com/mod/lyrics/
Musique des applications externes
Lorsque le système et l’application le permettent, afficher la musique en cours depuis

* Spotify.
* Apple Music.
* YouTube Music.
* Navigateurs compatibles.
* Autres applications multimédias compatibles.

Afficher

* Titre.
* Artiste.
* Pochette.
* Progression.
* Lecture.
* Pause.
* Morceau suivant.
* Morceau précédent lorsque disponible.

Paroles synchronisées

* Afficher les paroles au rythme du morceau.
* HUD personnalisable.
* Position libre.
* Taille réglable.
* Couleurs réglables.
* Transparence réglable.
* Synchronisation ajustable.
* Styles compacts ou sans bordure.

Prévoir éventuellement un mode de paroles flottantes dans le monde.
Utiliser des sources de paroles autorisées.
Si les paroles ne sont pas disponibles, continuer à afficher les informations musicales.
Musique des amis
Permettre aux amis Zenthra de voir ce que les autres écoutent uniquement si les personnes concernées l’autorisent.
Afficher éventuellement

* Titre.
* Artiste.
* Pochette.
* Statut d’écoute.

Choix de partage

* Personne.
* Amis uniquement.
* Autres options explicitement choisies par l’utilisateur.

Le partage doit être désactivé par défaut.
Le lecteur, les paroles et le partage doivent être désactivables séparément.
Lecteur dans les menus
Afficher un mini-lecteur dans le Main Menu et le menu Échap.
Il doit pouvoir afficher une musique provenant d’une autre application compatible.
Prévoir également une musique de menu Zenthra facultative.
Permettre de couper la musique du menu.
32. REPLAYS — MODULE FACULTATIF
Créer un système de replays.
Permettre de

* Enregistrer une session compatible.
* Revoir une partie.
* Déplacer librement la caméra pendant la lecture du replay.
* Mettre en pause.
* Modifier la vitesse de lecture.
* Organiser les replays.

Performance
Le système doit être désactivable complètement.
L’enregistrement doit être désactivé par défaut.
Mesurer son impact sur les FPS et le stockage.
Ne pas annoncer une absence d’impact sans tests.
33. GALERIE DE CAPTURES
Créer une galerie intégrée.
Permettre de

* Retrouver les screenshots Minecraft.
* Afficher les captures.
* Ajouter des favoris.
* Organiser les captures.
* Ouvrir leur dossier.
* Supprimer une capture après confirmation.

Prévoir un mode photo facultatif en solo.
34. NOTIFICATIONS
Créer un centre de notifications.
Afficher

* Invitations d’amis.
* Invitations de Party.
* Messages.
* Mises à jour.
* Téléchargements terminés.
* Alertes utiles.

Permettre de choisir les notifications affichées.
Prévoir un mode silencieux.
35. GESTIONNAIRE DE RACCOURCIS
Créer une page réunissant les raccourcis Zenthra.
Fonctionnalités

* Rechercher une touche.
* Modifier un raccourci.
* Détecter les conflits.
* Afficher les modules qui utilisent une même touche.
* Réinitialiser les raccourcis.

Les changements doivent être sauvegardés.
36. MÉLANGEUR AUDIO
Permettre de régler séparément

* Sons Minecraft.
* Vocal.
* Sons de l’interface Zenthra.
* Notifications.
* Sons de pings.
* Musique du menu.

Prévoir une option pour couper les sons facultatifs.
37. LANGUES
Créer un système de traduction.
Prévoir au minimum

* Français.
* Anglais.

Prévoir une architecture permettant d’ajouter d’autres langues facilement.
Le changement de langue doit être accessible depuis les paramètres.
38. MODE MINIMALISTE
Créer un mode activable et désactivable.
Ce mode permet de

* Masquer les panneaux secondaires.
* Réduire les animations.
* Couper le flou.
* Masquer certains éléments HUD.
* Réduire les effets visuels facultatifs.

Préserver les fonctions essentielles.
39. SKYBLOCK
Prévoir un ensemble facultatif de modules dédiés à Hypixel SkyBlock.
Permettre d’activer ou désactiver cet ensemble.
Créer des HUD adaptés aux informations accessibles légitimement.
Prévoir la compatibilité avec les règles du serveur.
Ce pack ne doit pas être chargé lorsque l’utilisateur ne l’utilise pas.
40. HÉBERGEMENT DE MONDES ENTRE AMIS
Fonctionnalité à développer après stabilisation du client principal.
Permettre

* Création d’une session multijoueur.
* Invitation d’amis.
* Gestion des participants.
* Fermeture de la session.
* Consentement de l’hôte.
* Choix des permissions disponibles.

Prévoir l’infrastructure nécessaire.
Expliquer clairement les coûts et dépendances des services distants.
41. SAUVEGARDES
Sauvegarder

* Profils.
* Modules.
* Paramètres.
* HUD.
* Raccourcis.
* Préférences.
* Thèmes.
* Décors personnels.

Créer des sauvegardes fiables.
Permettre de restaurer les réglages précédents.
Ne pas perdre les configurations lors des mises à jour.
42. CRASH ASSISTANT
Créer un assistant de diagnostic des plantages.
Permettre de

* Lire les erreurs disponibles.
* Expliquer les causes probables.
* Identifier les incompatibilités connues.
* Proposer des actions adaptées.
* Ouvrir les logs.
* Réparer les fichiers lorsque cela est approprié.

Ne pas présenter une cause supposée comme certaine.
43. INSTALLATEUR ET MISES À JOUR
Créer

* Installateur Windows.
* Mise à jour automatique.
* Vérification des versions.
* Réparation.
* Désinstallation.
* Conservation des profils.

Prévoir des mises à jour fiables et des messages compréhensibles.
44. ARCHITECTURE
Créer une structure modulaire.
Structure proposée

```text
zenthra/
├── launcher/
│   ├── src-tauri/
│   │   └── src/
│   │       ├── launcher/
│   │       ├── minecraft/
│   │       ├── authentication/
│   │       ├── modrinth/
│   │       ├── curseforge/
│   │       ├── profiles/
│   │       ├── downloads/
│   │       └── settings/
│   └── src/
│       ├── pages/
│       ├── components/
│       ├── layouts/
│       ├── hooks/
│       └── styles/
├── client/
│   ├── core/
│   ├── modules/
│   ├── gui/
│   ├── hud/
│   ├── rendering/
│   ├── config/
│   ├── themes/
│   ├── cosmetics/
│   ├── social/
│   ├── music/
│   └── integration/
├── services/
├── build/
├── docs/
├── tests/
├── ROADMAP.md
└── README.md
```

Améliorer cette structure si nécessaire.
Séparer les composants pour faciliter les tests et la maintenance.
45. RÉUTILISATION DU CODE OPEN SOURCE — INSTRUCTION IMPORTANTE
Priorité à la réutilisation des composants existants
Pour chaque fonctionnalité de Zenthra inspirée de OneClient, commencer par rechercher son implémentation dans les dépôts officiels de Polyfrost.
Dépôts de référence

* https://github.com/Polyfrost/OneLauncher
* https://github.com/Polyfrost/OneClient
* https://github.com/Polyfrost/PolyPlus
* https://github.com/Polyfrost/OneConfig

Rechercher également les bibliothèques officielles nécessaires à ces composants.
Méthode de travail
Pour chaque fonctionnalité

1. Identifier le dépôt officiel concerné.
2. Trouver les fichiers qui implémentent la fonctionnalité.
3. Vérifier la licence du dépôt et des fichiers concernés.
4. Vérifier la compatibilité avec l’architecture Zenthra.
5. Réutiliser directement le code adapté lorsque la licence le permet.
6. Modifier les éléments nécessaires à l’identité Zenthra.
7. Conserver les mentions et obligations de licence.
8. Tester le résultat intégré.

Éviter de tout réécrire depuis zéro lorsqu’une implémentation open source adaptée existe déjà.
Si le composant n’est pas disponible, incompatible ou non réutilisable, développer une implémentation propre.
Ne pas supposer que tous les composants de OneClient utilisent la même licence.
Documenter les composants réutilisés et leurs licences.
Fonctionnalités OneClient à examiner en priorité

* Main Menu.
* Décor 3D.
* Aperçu du skin.
* Menu Échap.
* Settings.
* Menu des modules.
* HUD Editor.
* Thèmes.
* Wardrobe.
* Cosmétiques.
* Emotes.
* Social.
* Parties.
* Vocal.
* Hébergement de mondes.
* Optimisations.
* Gestion des mods.

Autres projets open source
Appliquer la même démarche aux projets compatibles.
Référence musicale
https://modrinth.com/mod/lyrics/
Le projet Lyrics annonce une licence MIT.
Retrouver et confirmer son dépôt source officiel avant toute réutilisation de code.
Étudier son fonctionnement pour

* Détection de la musique en cours.
* HUD musical.
* Paroles synchronisées.
* Styles d’affichage.
* Réglages.

Développer le partage musical entre amis si cette fonctionnalité n’existe pas dans le composant réutilisé.
Respecter les licences du code, des ressources et des services externes.
46. QUALITÉ ET FIABILITÉ
Règles obligatoires

* Aucun bouton factice présenté comme fonctionnel.
* Aucune fausse fonctionnalité.
* Aucun faux téléchargement.
* Gestion des erreurs.
* Code modulaire.
* Tests.
* Documentation.
* Logs utiles.
* Gestion des incompatibilités.
* Sauvegardes fiables.
* Confidentialité des informations personnelles.
* Respect des licences.
* Respect des conditions des services utilisés.

Les fonctionnalités sociales doivent être facultatives.
Les composants inutilisés doivent consommer le moins de ressources possible.
47. PLAN DE DÉVELOPPEMENT
Développer progressivement.
PHASE 1 — LAUNCHER

* Initialisation Rust.
* Tauri.
* React.
* TypeScript.
* Home.
* Navigation.
* Paramètres.
* Thèmes.
* Configuration au premier lancement.

PHASE 2 — MINECRAFT

* Moteur de lancement.
* Java.
* Installation Vanilla.
* Authentification Microsoft.
* Profils.
* Fabric.

PHASE 3 — CLIENT CORE

* Core Zenthra.
* Modules.
* Right Shift.
* Configuration.
* Main Menu.
* Décor 3D.
* Skin 3D.
* Solo / Multijoueur.
* Menu Échap.
* Settings.

PHASE 4 — HUD

* Modules HUD.
* HUD Editor.
* Redimensionnement par poignée.
* Personnalisation.
* Presets.
* Custom Crosshair.
* Raccourcis.

PHASE 5 — MODS ET PROFILS

* Modrinth.
* CurseForge lorsque compatible.
* Packs de mods.
* Profils automatiques.
* Importation et exportation.
* Format `.zenthra`.
* Compatibilité `.mrpack`.

PHASE 6 — PERFORMANCE

* Optimisations existantes compatibles.
* Benchmarks.
* Modes de performance.
* Historique.
* Tests de stabilité.
* Expérimentation d’optimisations Zenthra.

PHASE 7 — PERSONNALISATION

* Wardrobe.
* Marketplace gratuite.
* Cosmétiques.
* Emotes.
* Galerie.
* Musique.
* Paroles.
* Décors personnalisés.

PHASE 8 — SOCIAL

* Amis.
* Parties.
* Messages.
* Pings.
* Notifications.
* Partage musical.
* Vocal facultatif.
* Vocal de proximité facultatif.

PHASE 9 — FONCTIONNALITÉS AVANCÉES

* Replays facultatifs.
* Hébergement de mondes.
* HUD SkyBlock.
* Fonctionnalités avancées compatibles.

PHASE 10 — FINALISATION

* Optimisation finale.
* Tests.
* Installateur.
* Mises à jour.
* Documentation.
* Vérification des licences.

Les tests de performance doivent commencer dès les premières phases.
Ne pas attendre la phase 6 pour corriger les problèmes de fluidité.
48. INSTRUCTIONS FINALES AU DÉVELOPPEUR
Avant de commencer

1. Examiner l’environnement.
2. Vérifier les dépendances.
3. Consulter les documentations officielles.
4. Examiner les dépôts open source pertinents.
5. Préparer l’architecture.
6. Établir le plan technique.
7. Commencer par la première phase.

Développer des composants séparés.
Compiler et tester régulièrement.
Corriger les erreurs avant de poursuivre les parties qui en dépendent.
Maintenir un fichier `ROADMAP.md` avec

* Fonctionnalités terminées.
* Fonctionnalités en cours.
* Fonctionnalités restantes.
* Tests effectués.
* Limitations connues.

À chaque étape, expliquer ce qui fonctionne réellement.
Sources officielles à privilégier

* Minecraft.
* Microsoft.
* Fabric.
* Modrinth.
* CurseForge.
* Polyfrost.
* Dépôts officiels des composants réutilisés.

Réutilisation du code
Pour chaque fonctionnalité inspirée de OneClient, rechercher d’abord son code officiel sur GitHub.
Réutiliser et adapter les implémentations pertinentes lorsque leurs licences le permettent.
Faire de même avec les autres projets open source sélectionnés, notamment pour la musique et les paroles.
Ne pas reconstruire inutilement des composants déjà disponibles et adaptés.
OBJECTIF FINAL
Créer ZENTHRA CLIENT avec

* Launcher Rust + Tauri.
* Minecraft Java + Fabric.
* Authentification Microsoft.
* Installation réelle de Minecraft.
* Modrinth et CurseForge.
* Profils indépendants.
* Partage `.zenthra`.
* Main Menu 3D.
* Menu Échap personnalisé.
* Settings complets.
* Right Shift.
* HUD Editor avec redimensionnement à la souris.
* Mods intégrés.
* Thèmes personnalisables.
* Wardrobe.
* Cosmétiques gratuits.
* Emotes.
* Amis et Party.
* Pings entre joueurs.
* Musique et paroles.
* Partage musical facultatif.
* Vocal facultatif.
* Optimisations avancées.
* Installateur Windows.

PRIORITÉ FINALE
Zenthra doit offrir une excellente fluidité, des FPS stables, une interface moderne et une personnalisation poussée.
Tous les modules facultatifs doivent pouvoir être désactivés.
Les performances doivent être mesurées.
La réutilisation du code open source doit respecter les licences.
Le résultat doit être un véritable client Minecraft utilisable, maintenable et évolutif.

INSTRUCTION PRIORITAIRE SUR L'APPARENCE (ajoutée le 22/12/2026)
Réoriente l’apparence de Zenthra en suivant cette instruction prioritaire. Je veux que Zenthra reprenne l’expérience complète de OneClient, avec toutes les fonctionnalités supplémentaires prévues dans le Master Prompt.

1. Examine les dépôts officiels de Polyfrost et identifie les composants réellement disponibles.
2. Réutilise directement le code source pertinent lorsque sa licence le permet. Vérifie les licences de chaque composant et des ressources.
3. Reprends autant que possible l’expérience visuelle de OneClient avec des ressources autorisées, sous le nom Zenthra.
4. Si un composant est indisponible ou non réutilisable, recrée son comportement et une interface visuellement proche avec du code et des ressources propres à Zenthra.

Cela concerne notamment :
* Le menu principal moderne et son décor 3D.
* La caméra, le personnage 3D et les animations.
* Les menus Échap et les paramètres modernes.
* L’assistant de première configuration.
* Les versions, instances et packs de mods.
* Le navigateur de mods, textures et shaders.
* La garde-robe, les cosmétiques et les emotes.
* Les fonctions sociales, les parties et les notifications.
* L’éditeur HUD avec déplacement et redimensionnement à la souris.
* Les thèmes, les transitions et les réglages personnalisables.

Conserve intégralement toutes les fonctionnalités du Master Prompt. Les fonctionnalités supplémentaires de Zenthra doivent rester prévues et être intégrées progressivement.
Le rendu actuel avec la police pixelisée et les grands panneaux façon menu Minecraft ne correspond pas à mon objectif. Privilégie une interface moderne, fluide et soignée, avec une typographie lisible, des espacements cohérents et des commandes fonctionnelles. Le style Minecraft classique peut rester disponible en option.
Ne suppose pas que tout le code de OneClient est public ou librement réutilisable. Documente ce qui est repris, sa licence et ce qui doit être développé spécialement.
Conserve le nom Zenthra. Vérifie visuellement le résultat dans Minecraft avant de considérer les écrans comme terminés.
