# Architecture

- `launcher/src-tauri/src` : tout ce qui touche au PC (fichiers, réseau, système). L'interface n'y accède que par les commandes de `commands.rs`.
  - `auth/` : comptes Microsoft (connexion, renouvellement, coffre chiffré par Windows).
  - `minecraft/` : fichiers officiels, Java, Fabric, arguments, lancement et suivi du jeu.
  - `downloads.rs` : téléchargements vérifiés ; `profiles.rs` : profils indépendants.
- `launcher/src` : interface. `lib/api.ts` reprend les types de Rust, `lib/store.tsx` garde les réglages, `i18n/` les textes.
- `launcher/src/dev` : données simulées pour l'aperçu dans un navigateur, absentes de l'application livrée.
- `client/` : client Fabric.
  - `src/main` : le Core, sans aucun code de Minecraft, donc testable seul.
  - `src/client` : modules, menus et accroches dans le jeu. `src/gametest` : essais dans le vrai jeu.
  - Un module désactivé n'est dans aucune liste d'appels ; un module qui plante est désactivé, le jeu continue.
  - Menus : Kotlin et Compose (paquet `ui`), avec PolyCompose et le design system de Polyfrost. `Look.kt` leur donne les thèmes, la couleur et les textes de Zenthra ; `Kit.kt` contient les pièces communes.
  - HUD (paquet `hud`) : chaque élément est un module. Ses valeurs sont relues 20 fois par seconde et l'image n'est refaite que si elles changent. `Place` accroche un élément au bord le plus proche, pour qu'il y reste quand la fenêtre change de taille. L'éditeur dessine les mêmes éléments, avec des exemples.
  - Les menus principal et Échap ne remplacent ceux de Minecraft que si la classe est exactement celle du jeu : les menus des autres mods restent.
  - Le launcher contient le fichier du client, télécharge les mods dont il a besoin et les charge par une option Java, sans rien écrire dans le dossier `mods` du joueur.
- `ancien/` : ancienne version gardée sur le PC, hors de git. Elle est aussi sous le tag `ancienne-version`.

Choix importants :

- Les réglages sont corrigés côté Rust avant d'être écrits. L'écriture passe par un fichier temporaire, avec une copie `.bak` ; un fichier abîmé est gardé en `.corrupt`.
- Les boîtes de dialogue de fichiers s'ouvrent côté Rust : l'interface ne peut pas choisir elle-même un chemin.
- La fenêtre reste cachée jusqu'à ce que l'interface soit prête, pour éviter un écran blanc.
- Fichiers communs (versions, bibliothèques, ressources, Java) dans `game/` ; chaque profil a son propre dossier de jeu dans `profiles/<id>/minecraft`.
- Un fichier n'est mis en place qu'une fois complet et vérifié. Au quotidien seule sa taille est contrôlée ; « Réparer » relit tout.
- Une fois installé, un profil se lance sans contacter les serveurs de fichiers.
- Un profil supprimé va dans la corbeille de Windows, car il contient des mondes.
- La configuration de journal de Mojang est toujours appliquée : elle bouche la faille Log4j des anciennes versions.
- Une fonction pas encore faite n'a pas de bouton actif.
