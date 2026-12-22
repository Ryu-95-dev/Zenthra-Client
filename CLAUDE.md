# Zenthra

Launcher Minecraft Java pour Windows et client Fabric. Le nom reste **Zenthra**.
Le projet est en reconstruction : l'ancienne version est sous le tag git `ancienne-version`.

## Règles

- Réponses à l'utilisateur : en français, courtes, mots simples.
- Garder la connexion Microsoft : lire `docs/RECONSTRUCTION_A_CONSERVER.md` avant de toucher ou supprimer quoi que ce soit qui la concerne. Ne jamais envoyer de nouvelle demande d'approbation.
- Ne jamais demander ni stocker de mot de passe Microsoft, ni journaliser de jeton.
- Le dépôt est public : aucune information personnelle (prénom, e-mail, chemin du profil Windows).
- Pas d'automatisation de combat, de contournement d'anti-cheat ni de mécanisme caché.
- Prévenir avant d'ouvrir Minecraft pour un test.
- Dire clairement ce qui n'est pas testé.

## Suivi

Lire `ROADMAP.md` au début du travail. Le mettre à jour à la fin de chaque étape (terminé, en cours, à faire, tests, limitations), en restant court. Le cahier des charges officiel est `docs/CAHIER_DES_CHARGES.md`, l'architecture `docs/ARCHITECTURE.md`.

Code repris d'un autre projet : vérifier la licence et l'ajouter à `docs/COMPOSANTS_TIERS.md`. Si l'utilisateur joue pendant une compilation, compiler en priorité basse avec peu de cœurs.

## Outils

- `ponytail` : appliquer par défaut quand on écrit du code. Il ne permet jamais de retirer une fonctionnalité demandée dans le cahier des charges.
- `fabric-*` : charger celui qui correspond avant d'écrire du code Minecraft.
- `async-profiler` : méthode d'analyse des performances. Sous Windows, utiliser JFR.
- `verification-loop` : à la fin d'une fonctionnalité, pas après chaque modification.

## Choix du modèle

L'utilisateur autorise à déléguer aux agents ci-dessous quand la tâche est bien délimitée. Un agent repart de zéro et coûte des tokens : pour une modification rapide, la faire directement. Pas plusieurs agents pour une même petite tâche.

| Niveau | Tâches | Agents |
| --- | --- | --- |
| 🟢 Haiku | Documentation, textes, petites modifications répétitives | `zenthra-light` |
| 🟠 Sonnet | Fonctionnalités courantes, erreurs de compilation, nettoyage, relecture des mixins | `zenthra-feature`, `build-error-resolver`, `refactor-cleaner`, `mixin-reviewer` |
| 🔴 Opus 5.6 | Architecture, plan d'une grosse fonctionnalité, rendu, performances | `architect`, `planner`, `minecraft-expert` |
