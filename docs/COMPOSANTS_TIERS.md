# Composants open source

## Code repris dans Zenthra

Aucun pour l'instant. Les phases 1 à 3 sont écrites pour Zenthra : le moteur de lancement est un portage en Rust de l'ancien moteur de Zenthra. Celui de OneLauncher a été étudié mais pas repris, car il dépend de ses propres bibliothèques internes et de ses propres métadonnées. Toute reprise doit être ajoutée ici : dépôt, commit, fichiers, licence, modifications.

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
- Conditions supplémentaires de OneConfig et licence des ressources de PolyPlus : à lire en détail avant toute reprise.

## Téléchargés par le launcher

- Fabric Loader et Fabric API (Apache-2.0), depuis le serveur officiel de Fabric. L'empreinte de Fabric API est vérifiée ; sa version est fixée dans `client/versions/<minecraft>/gradle.properties`.

## Outils de compilation du client

- Stonecutter (LGPL-3.0) et loom-back-compat : un seul code source pour plusieurs versions de Minecraft. Rien d'eux n'est dans le client livré.

## Bibliothèques de l'interface

React, Tauri, Lucide (ISC) et la police Onest (SIL OFL 1.1), avec leurs propres licences.
