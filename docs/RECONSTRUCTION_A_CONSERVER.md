# Reconstruction de Zenthra : ce qui doit être conservé

État relevé le 22/12/2026, avant toute suppression. L'ancienne version complète
reste récupérable avec le tag git `ancienne-version`.

## 1. Inscription Microsoft (hors du code, ne pas toucher)

| Élément | Valeur |
| --- | --- |
| ID d'application (client) | `9669349f-519a-4b50-9ed3-5db166d47fe9` |
| Type | Client public, aucun secret |
| Comptes | Comptes Microsoft personnels (`/consumers`) |
| Redirection | `http://localhost` (port libre choisi à chaque connexion) |
| Permissions demandées | `XboxLive.signin offline_access` |
| Approbation API Minecraft | Notée comme accordée par Mojang en novembre 2026 |

Dans le portail Azure : ne pas supprimer l'application, ne pas en recréer une,
ne pas changer la redirection ni les types de comptes. Aucune nouvelle demande
d'approbation ne doit être envoyée sans décision explicite du propriétaire.

## 2. Code indispensable

**La connexion est maintenant dans `desktop/packages/oneclient_auth`** (code de OneClient, avec les valeurs du point 1, le retour sur `http://localhost` et le coffre chiffré `vault.rs`). Un compte déjà connecté dans `launcher/` est repris tout seul ; le renouvellement marche avec un vrai compte. Une première connexion complète dans le navigateur reste à essayer avec ce launcher.

Ces fichiers sont ceux de l'ancienne version (dossier `ancien/` et tag `ancienne-version`).

| Fichier | Rôle |
| --- | --- |
| `launcher/electron/services/auth.ts` | Toute la connexion : PKCE, retour local, Xbox Live, XSTS, Minecraft, renouvellement, déconnexion |
| `launcher/electron/services/secureStore.ts` | Chiffrement de la session (DPAPI) |
| `launcher/electron/services/http.ts` | Requêtes réseau utilisées par `auth.ts` |
| `launcher/electron/services/errors.ts` | Erreurs et masquage des jetons dans les journaux |
| `launcher/electron/services/events.ts` | Événements d'état et journal |
| `launcher/electron/services/settings.ts`, `jsonStore.ts`, `paths.ts` | Lecture de l'ID éventuellement personnalisé, emplacement des données |
| `shared/types.ts` | Types `Account` et `AuthState` seulement |

Points de branchement à refaire dans le nouveau launcher :

- `initAuth()` au démarrage (`electron/main.ts`) ;
- canaux `auth:state`, `auth:signIn`, `auth:cancel`, `auth:signOut` et événement
  `event:auth` (`electron/ipc.ts`, `electron/preload.ts`) ;
- `getLaunchIdentity()` au lancement du jeu (`electron/minecraft/launch.ts`).

`auth.ts` dépend d'Electron (`shell`, `safeStorage`). Avec une autre technologie,
la connexion devrait être réécrite et retestée avec un vrai compte.

La session est dans le dossier de données de l'application (`session.bin`), lié au
nom de l'application. Si ce nom change, il faudra migrer le fichier ou se
reconnecter une fois.

## 3. Justificatifs

- `docs/MICROSOFT_AUTH.md` et `docs/STATUS.md` ;
- e-mail de Mojang « AppID Review Complete » : il n'est **pas** dans le projet, et
  ne doit pas y être ajouté car il contient des informations personnelles.

## 4. Incertitudes

- L'approbation semble attachée à l'ID d'application, pas à une version du code.
  Rien dans le projet ne prouve toutefois qu'elle couvre une refonte complète.
- Si le nouveau Zenthra s'écarte de ce qui a été décrit dans la demande (usage,
  fonctionnalités, distribution), il faut relire l'e-mail et la demande d'origine.
- La connexion n'a pas été retestée avec un vrai compte lors de ce relevé.
