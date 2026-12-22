# Architecture

- `launcher/src-tauri/src` : tout ce qui touche au PC (fichiers, réseau, système). L'interface n'y accède que par les commandes de `commands.rs`.
- `launcher/src` : interface. `lib/api.ts` reprend les types de Rust, `lib/store.tsx` garde les réglages, `i18n/` les textes.
- `launcher/src/dev` : données simulées pour l'aperçu dans un navigateur, absentes de l'application livrée.
- `client/` (phase 3) : client Fabric.
- `ancien/` : ancienne version gardée sur le PC, hors de git. Elle est aussi sous le tag `ancienne-version`.

Choix importants :

- Les réglages sont corrigés côté Rust avant d'être écrits. L'écriture passe par un fichier temporaire, avec une copie `.bak` ; un fichier abîmé est gardé en `.corrupt`.
- Les boîtes de dialogue de fichiers s'ouvrent côté Rust : l'interface ne peut pas choisir elle-même un chemin.
- La fenêtre reste cachée jusqu'à ce que l'interface soit prête, pour éviter un écran blanc.
- Une fonction pas encore faite n'a pas de bouton actif.
