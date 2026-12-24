# Service de Zenthra

Dit quels joueurs utilisent Zenthra en ce moment et ce qu'ils portent, pour afficher le logo devant leur pseudo, leurs cosmétiques et leurs modèles 3D. Un Worker Cloudflare avec une petite base (Durable Object), dans l'offre gratuite : au-delà de ses limites, Cloudflare refuse les demandes, il ne facture pas.

| Demande | Envoyé | Rôle |
| --- | --- | --- |
| `POST /here` | preuve, ce qui est porté | Le joueur est là (toutes les 10 minutes en multijoueur). Réponse : les modèles 3D à envoyer |
| `POST /model` | preuve, fichier de 512 Ko au plus | Un modèle 3D que le joueur porte |
| `GET /model/<empreinte>` | | Ce modèle, pour les autres |
| `POST /bye` | preuve | Le joueur ne veut plus être vu |
| `POST /who` | 200 identifiants au plus | Lesquels sont là, et ce qu'ils portent |

- **Preuve** : Mojang donne à chaque joueur une clé de chat signée avec son identifiant. Le jeu signe la demande avec cette clé, le service vérifie les deux signatures. Ni mot de passe, ni jeton, ni clé privée ne quitte le PC.
- **Gardé** : l'identifiant public Minecraft et l'heure du dernier signe, effacés 25 à 50 minutes après le départ. Les modèles 3D et les capes portés, trois au plus par joueur, effacés dès qu'ils ne le sont plus, quand le joueur ne veut plus être vu, ou après 30 jours sans servir. Pas de pseudo, pas d'adresse IP, pas de serveur, pas de journal.

- **Clés de Mojang** : publiques, gardées dans `src/keys.js` parce que Mojang ne répond pas aux serveurs de Cloudflare. Si les joueurs ne sont plus reconnus : `node tools/keys.mjs`, puis `npm run deploy`.
- **Retirer un modèle choquant** : tableau de bord Cloudflare, Durable Objects, `Online`, Data Studio : `DELETE FROM models WHERE hash = '…'`. Dans le jeu, chacun peut couper les cosmétiques des autres.

```
npm test          # essais
npm run dev       # sur ce PC, port 8787
npm run deploy    # en ligne (demande la connexion à Cloudflare)
```

Essayer le jeu avec le service de ce PC : argument Java `-Dzenthra.badge=http://127.0.0.1:8787`.
