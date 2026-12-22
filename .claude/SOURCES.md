# Origine des outils

Copiés à la main après lecture, à une version fixe. Aucun hook, serveur MCP ou script automatique n'a été installé.

| Source | Commit | Installé | Laissé de côté |
| --- | --- | --- | --- |
| vvs1off/fabric-skills | `8bdc1ba` | Tous les skills et l'agent `mixin-reviewer`. `check`, `new`, `port` renommés `fabric-check`, `fabric-new`, `fabric-port` | Exemple de mod |
| DietrichGebert/ponytail 5.4.0 | `c018488` | `ponytail`, `-review`, `-audit`, `-debt` | Hooks, bandeau, tableau de coûts, `-gain`, `-help`, `-task-to-pr` |
| umit/skills | `c5c74c9` | `async-profiler`, avec une note pour Windows | Autres skills |
| worldflowai/everything-claude-code | `432485b` | Agents `planner`, `architect`, `build-error-resolver`, `refactor-cleaner` et skill `verification-loop`, adaptés à Zenthra | Hooks, règles, MCP, commandes et skills web ou en double |

Agents écrits pour Zenthra : `zenthra-light`, `zenthra-feature`, `minecraft-expert`.

Licences : `licenses/`. Everything Claude Code se déclare MIT dans son README, mais son dépôt ne contient pas de fichier LICENSE.
