# Composants open source

## Code repris dans Zenthra

### OneLauncher / OneClient : le launcher complet

- Dépôt : https://github.com/Polyfrost/OneLauncher, version 2.16.0, commit `8ecfadb4ca5d135928dd60284fcbffa79a45fcf4`.
- Licence : GPL-3.0 seulement (`desktop/LICENSE`, `desktop/ATTRIBUTION.md`). Dépendance : plusrenderer 1.3.2 (GPL-3.0).
- Repris : tout le dossier `desktop/`. Modifications : `desktop/README.md`.
- Traductions de leur communauté (9 langues), complétées en français.
- Retirés car « tous droits réservés » ou sans licence : logos, icônes, images de fond, police pixelisée. À la place : logo de Zenthra, images officielles des versions chargées chez Mojang (jamais copiées dans le dépôt), Pixelify Sans (SIL OFL 1.1).

### PolyPlus : lobby 3D et caméra du menu Échap

- Dépôt : https://github.com/Polyfrost/PolyPlus, commit `b7b7b859646d847ae76030773aa5f56fa9c07a15`.
- Licence : GPL-3.0 seulement, avec son exception « Minecraft » (texte de l'exception livré dans le client). Aucune licence séparée ni réserve pour les décors.
- Repris et adapté : les classes du lobby et de `pausescreen/PauseStage`, `PauseAvatar`, avec leurs mixins. Dans Zenthra : tout le paquet `client.zenthra.lobby` et les mixins `Lobby*`, `ScreenMixin`, `MinecraftMixin`, `FabricConnectionMixin`, `ConnectionAccessor`, `GameRendererAccessor`, `OptionsAccessor`, `HudMixin`, `LivingEntityRendererMixin`.
- Décors repris sans changement : `cherry_grove`, `snowy_village`, `desert_village` (`assets/zenthra/lobby`).
- Modifications : réécrit de Kotlin en Java, chargement petit à petit, cadrage pour un seul joueur, décors enregistrés sans contenu de coffres ni textes des serveurs, aucun service en ligne, retour de caméra plus rapide.
- Menus : disposition et comportements adaptés de `LobbyKit`, `LobbyChrome`, `LobbyPlayUnit`, `LobbySceneBrowser`, `StepBackScreen`, `SettingsBody` et `SettingsOptionRows`, réécrits dans le paquet Kotlin `client.zenthra.ui` avec le nom et les couleurs de Zenthra. Pages Jouer, Mondes, Serveurs, Armoire, Statistiques et Actualités : adaptées de `MenuWardrobePage`, `WardrobeLibrary`, `OutfitLibrary`, `SkinLibrary`, `WardrobeGrid` et des pages du lobby. Les skins et les capes passent par le service officiel de Minecraft, le temps de jeu reste sur le PC, les actualités sont livrées avec le client. Aucun logo ni image de marque de Polyfrost, aucune page qui dépend de leurs serveurs.

- Premiers réglages : adaptés de `OnboardingFlow`, `LobbyOnboarding`, `StartupAccessibility`, `OnboardingFeatures` et `MixinInitialScreens` (`Welcome.kt`, `InitialScreensMixin`). Images des effets (cape, skin en relief, lumières) reprises de `assets/polyplus/onboarding`, sans marque.

### VulkanMod : Vulkan en 1.21.11

- Dépôt : https://github.com/xCollateral/VulkanMod, LGPL-3.0. Téléchargé chez Modrinth par le launcher quand le joueur choisit Vulkan, sans modification, jamais livré avec Zenthra.
- Polydium (Polyfrost) fait la même chose dans OneClient, sous licence PolyForm Shield 1.0.0 : elle interdit de fournir un produit concurrent d'un produit de Polyfrost qui l'utilise. **Interdit dans Zenthra**, même en téléchargement par le launcher.

### PolyCompose et design system de Polyfrost : moteur et composants de l'interface

- Dépôts : https://github.com/Polyfrost/PolyCompose (3.2.2, et 3.1.3 pour Minecraft 1.21.10, commit étudié `f1e5e88`) et https://github.com/Polyfrost/polyfrost-design-system (`design-ui` et `design-tokens` 0.1.1, commit étudié `2613bf9`).
- Licence : LGPL-3.0 et conditions supplémentaires. Leur paragraphe 5 exempte notamment l'usage non commercial, l'adaptation sous GPL et la version standard non modifiée. Zenthra est en GPL-3.0 et utilise les fichiers officiels **sans modification**. Textes complets livrés dans le client (`licenses/`).
- Zenthra n'utilise pas OneConfig : ses propres réglages, thèmes et traductions sont branchés sur ces composants (`Look.kt`).
- Polices fournies avec : Poppins et JetBrains Mono (SIL OFL 1.1), Unifont (sa licence est dans le fichier officiel). La police pixelisée du thème « Minecraft » n'a **pas de fichier de licence** dans leur dépôt : Zenthra ne la copie pas, elle vient seulement du fichier officiel et ne sert que si le joueur choisit ce thème.
- Adventure et Examination (MIT, KyoriPowered), demandées par le design system, sans modification.

### MediaSession de Polyfrost : musique jouée sur le PC

- https://github.com/Polyfrost, `org.polyfrost:MediaSession` 2.0.0, licence Apache-2.0, fichier officiel sans modification, livré dans le client.
- Lit le titre, l'artiste, l'image et l'avancement annoncés par Windows, et envoie lecture, pause, précédent, suivant. Rien n'est envoyé en ligne.

### LRCLIB : paroles des chansons

- https://lrclib.net, service libre et gratuit, sans compte ni clé. Seule son adresse est utilisée, aucun code repris.
- Interrogé seulement si le joueur allume l'élément Paroles. Les paroles sont affichées, jamais enregistrées ni livrées avec Zenthra.

### Lucide : icônes des menus du client

- https://lucide.dev, licence ISC (et MIT pour les icônes venues de Feather), en SVG. Texte livré dans le client.

### Cosmétiques

- Les modèles 3D ajoutés par un joueur sont les siens : ils ne sont pas dans Zenthra.
- Ailes, sac, chapeaux et capes : créés par `client/tools/cosmetics.mjs`, aucun élément repris d’ailleurs.

### Le reste

Écrit pour Zenthra. Toute reprise doit être ajoutée ici : dépôt, commit, fichiers, licence, modifications.

## Dépôts Polyfrost examinés (22/12/2026)

| Dépôt | Commit | Licence | Intérêt pour Zenthra |
| --- | --- | --- | --- |
| OneLauncher | `8ecfadb` | GPL-3.0 seulement | **Utilisé** : tout le launcher |
| OneClient | `35ef679` | GPL-3.0 | Mise à jour des packs de mods depuis le jeu |
| PolyPlus | `b7b7b85` | GPL-3.0 | Phases 3, 7 et 8 : lobby 3D, menu Échap, cosmétiques, pings, vocal ; pages des mondes, des packs, des touches, des options du monde et des réglages (Sodium compris), écrans de connexion et de démarrage, animation du bouton Jouer, arrivée du personnage, visite guidée |
| OneConfig | `c0d6fd4` | LGPL-3.0 et conditions supplémentaires | Étudié. Remplacé par PolyCompose et le design system seuls |
| PolyCompose | `f1e5e88` | LGPL-3.0 et conditions supplémentaires | **Utilisé** : moteur des menus ; phase 4 : HUD |
| polyfrost-design-system | `2613bf9` | LGPL-3.0 et conditions supplémentaires | **Utilisé** : boutons, curseurs, listes, thèmes |
| plusrenderer | `90ac4d5` | GPL-3.0 | Phase 7 : rendu des cosmétiques, à étudier |
| OneConfigLoader | `3eb69d4` | LGPL-3.0 | Inutile : le launcher charge déjà les fichiers |
| plus-backend | non repris | AGPL-3.0 | Serveur du social : à étudier en phase 8 |

- Reprendre du code GPL impose à Zenthra de rester en GPL-3.0, avec son code source public.
- Les logos, images et éléments de marque de Polyfrost sont « tous droits réservés » : interdits de réutilisation.
- Les services en ligne de Polyfrost (cosmétiques, social) ne sont pas à nous : Zenthra ne doit pas s'y connecter.

### Ce qui doit être développé pour Zenthra

| Partie de OneClient | État | Pour Zenthra |
| --- | --- | --- |
| Menu principal, décor 3D, caméra, menu Échap, paramètres | Code public (GPL-3.0) | Repris et adapté |
| Éditeur HUD | Moteur public (PolyCompose) | Phase 4, éditeur propre à Zenthra |
| Launcher : packs, navigateur de mods, captures, statistiques | Code public (GPL-3.0) | Repris, packs propres à Zenthra |
| Armoire : skins, tenues, capes Minecraft | Code public (GPL-3.0) | Repris, dans le launcher et dans le jeu |
| Cosmétiques, emotes | Code en partie public, contenus et serveurs privés | Phase 7, contenus originaux à créer |
| Amis, parties, notifications | Serveur public en AGPL-3.0, service privé | Phase 8, demande notre propre serveur |
| Marketplace, actualités | Services privés | Phase 5 (Modrinth) et phase 8 |
| Nom, logos, images de marque | Interdits | Identité Zenthra |

## Téléchargés par le launcher

- Fabric Loader, Fabric API et Fabric Language Kotlin (Apache-2.0), depuis le serveur officiel de Fabric.
- PolyCompose, depuis le serveur officiel de Polyfrost (fichier public, aucune donnée du joueur envoyée).
- Versions et empreintes, vérifiées à chaque téléchargement : `client/gradle.properties` et `client/versions/<minecraft>/gradle.properties`.

## Outils de compilation du client

- Stonecutter (LGPL-3.0) et loom-back-compat : un seul code source pour plusieurs versions de Minecraft. Rien d'eux n'est dans le client livré.

## Bibliothèques de l'interface

React, Tauri, Lucide (ISC) et la police Onest (SIL OFL 1.1), avec leurs propres licences.
