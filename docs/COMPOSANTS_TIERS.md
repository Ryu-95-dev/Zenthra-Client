# Composants open source

## Code repris dans Zenthra

### PolyPlus : lobby 3D et caméra du menu Échap

- Dépôt : https://github.com/Polyfrost/PolyPlus, commit `b7b7b859646d847ae76030773aa5f56fa9c07a15`.
- Licence : GPL-3.0 seulement, avec son exception « Minecraft » (texte de l'exception livré dans le client). Aucune licence séparée ni réserve pour les décors.
- Repris et adapté : les classes du lobby et de `pausescreen/PauseStage`, `PauseAvatar`, avec leurs mixins. Dans Zenthra : tout le paquet `client.zenthra.lobby` et les mixins `Lobby*`, `ScreenMixin`, `MinecraftMixin`, `FabricConnectionMixin`, `ConnectionAccessor`, `GameRendererAccessor`, `OptionsAccessor`, `HudMixin`, `LivingEntityRendererMixin`.
- Décors repris sans changement : `cherry_grove`, `snowy_village`, `desert_village` (`assets/zenthra/lobby`).
- Modifications : réécrit de Kotlin en Java, chargement petit à petit, cadrage pour un seul joueur, décors enregistrés sans contenu de coffres ni textes des serveurs, aucun service en ligne, retour de caméra plus rapide.
- La disposition des menus principal et Échap suit celle de PolyPlus, redessinée avec les couleurs, le nom et le logo de Zenthra. Aucun logo ni image de marque de Polyfrost.

### Lucide : icônes des menus du client

- https://lucide.dev, licence ISC (et MIT pour les icônes venues de Feather), converties en images. Texte livré dans le client.

### Le reste

Écrit pour Zenthra. Le moteur de lancement est un portage en Rust de l'ancien moteur de Zenthra. Celui de OneLauncher a été étudié mais pas repris, car il dépend de ses propres bibliothèques internes et de ses propres métadonnées. Toute reprise doit être ajoutée ici : dépôt, commit, fichiers, licence, modifications.

## Dépôts Polyfrost examinés (22/12/2026)

| Dépôt | Commit | Licence | Intérêt pour Zenthra |
| --- | --- | --- | --- |
| OneLauncher | `8ecfadb` | GPL-3.0 seulement | Étudié en phase 2. Phase 5 : `oneclient_content` (Modrinth, CurseForge, packs) |
| OneClient | `35ef679` | GPL-3.0 | Mise à jour des packs de mods depuis le jeu |
| PolyPlus | `b7b7b85` | GPL-3.0 | Phases 3, 7 et 8 : lobby 3D, menu Échap, cosmétiques, pings, vocal |
| OneConfig | `c0d6fd4` | LGPL-3.0 et conditions supplémentaires | Phases 3 et 4 : configuration et éditeur HUD |

- L'interface de OneLauncher n'utilise pas Tauri : seul son moteur Rust est réutilisable directement.
- Reprendre du code GPL impose à Zenthra de rester en GPL-3.0, avec son code source public.
- Les logos, images et éléments de marque de Polyfrost sont « tous droits réservés » : interdits de réutilisation.
- Les services en ligne de Polyfrost (cosmétiques, social) ne sont pas à nous : Zenthra ne doit pas s'y connecter.
- Conditions supplémentaires de OneConfig : à lire en détail avant toute reprise.

## Téléchargés par le launcher

- Fabric Loader et Fabric API (Apache-2.0), depuis le serveur officiel de Fabric. L'empreinte de Fabric API est vérifiée ; sa version est fixée dans `client/versions/<minecraft>/gradle.properties`.

## Outils de compilation du client

- Stonecutter (LGPL-3.0) et loom-back-compat : un seul code source pour plusieurs versions de Minecraft. Rien d'eux n'est dans le client livré.

## Bibliothèques de l'interface

React, Tauri, Lucide (ISC) et la police Onest (SIL OFL 1.1), avec leurs propres licences.
