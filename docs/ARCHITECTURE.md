# Architecture

- `desktop/` : le launcher, adapté de OneClient (Polyfrost). Tout est en Rust, l'interface utilise Freya. Paquets principaux :
  - `oneclient_app` : fenêtre, pages, textes (`lang/`), icônes, installateur.
  - `oneclient_core` : versions installées, lancement, réglages, reprise de l'ancien Zenthra (`migration/zenthra.rs`).
  - `oneclient_auth` : comptes Microsoft ; `vault.rs` chiffre les sessions avec Windows.
  - `oneclient_content` : mods, packs, Modrinth et CurseForge ; `oneclient_db` : base SQLite.
  - `oneclient_net` : réseau. Les adresses de Polyfrost sont refusées, et `https://embedded.zenthra` est une fausse adresse : la réponse vient des fichiers de `embedded/`, contenus dans le programme.
  - `oneclient_polyplus` : garde-robe. Sans serveur, skins et tenues sont gardés sur le PC (`local.rs`) ; tout ce qui demande un serveur est caché.
  - `scripts/` : `packs.mjs` (packs de mods), `release.mjs` (version à diffuser).
- `launcher/` : le launcher précédent (Tauri), à retirer quand le nouveau aura fait ses preuves.
- `client/` : client Fabric.
  - `src/main` : le Core, sans aucun code de Minecraft, donc testable seul.
  - `src/client` : modules, menus et accroches dans le jeu. `src/gametest` : essais dans le vrai jeu.
  - Un module désactivé n'est dans aucune liste d'appels ; un module qui plante est désactivé, le jeu continue.
  - Menus : Kotlin et Compose (paquet `ui`), avec PolyCompose et le design system de Polyfrost. `Look.kt` leur donne les thèmes, la couleur et les textes de Zenthra ; `Kit.kt` contient les pièces communes.
  - HUD (paquet `hud`) : chaque élément est un module. Ses valeurs sont relues 20 fois par seconde et l'image n'est refaite que si elles changent. `Place` accroche un élément au bord le plus proche, pour qu'il y reste quand la fenêtre change de taille. L'éditeur dessine les mêmes éléments, avec des exemples.
  - Les menus principal et Échap ne remplacent ceux de Minecraft que si la classe est exactement celle du jeu : les menus des autres mods restent.
  - Le launcher contient le fichier du client et l'installe avec les packs, comme un mod.
  - Les mixins `Lobby…Mixin` vers d'autres mods (Sodium, EntityCulling, LambDynamicLights) gardent le décor 3D du menu compatible avec eux ; ils ne font rien si le mod est absent.
- `ancien/` : ancienne version gardée sur le PC, hors de git. Elle est aussi sous le tag `ancienne-version`.

Choix importants :

- Les noms `oneclient_*` des paquets restent ceux d'origine : reprendre une mise à jour de OneClient est plus simple.
- La mise à jour automatique est coupée tant qu'il n'y a pas de clé de signature à nous.
- La configuration de journal de Mojang est toujours appliquée : elle bouche la faille Log4j des anciennes versions.
- Une fonction pas encore faite, ou qui demande un serveur que nous n'avons pas, n'a pas de bouton.
