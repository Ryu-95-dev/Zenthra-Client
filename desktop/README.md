# Zenthra — launcher

Launcher Minecraft Java en Rust (interface Freya). C'est une adaptation de
[OneLauncher / OneClient](https://github.com/Polyfrost/OneLauncher) de Polyfrost et ses contributeurs,
version 2.16.0, commit `8ecfadb4ca5d135928dd60284fcbffa79a45fcf4`, modifiée depuis le 22/12/2026.

Licence : GPL-3.0 seulement ([LICENSE](LICENSE), [ATTRIBUTION.md](ATTRIBUTION.md)).
Zenthra n'est ni fait ni soutenu par Polyfrost, Mojang ou Microsoft.

## Différences avec OneClient

- Nom, logo, images et couleurs de Zenthra ; aucun élément de marque de Polyfrost.
- Aucun service de Polyfrost : leurs adresses sont bloquées (`oneclient_common/src/consent.rs`), les rapports d'erreurs sont retirés.
- Connexion Microsoft avec l'inscription de Zenthra, dans le navigateur seulement ; comptes chiffrés par Windows.
- Liste des versions, packs et langues livrés dans le programme (`embedded/`), au lieu d'un serveur.
- Packs Zenthra : le client Zenthra et des mods de Modrinth.

## Compiler

Voir le [README du dépôt](../README.md).
