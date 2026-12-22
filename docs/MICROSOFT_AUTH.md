# Connexion Microsoft

Zenthra utilise la connexion officielle de Microsoft (OAuth 2.0, code d'autorisation + PKCE, client public). Le code est dans `launcher/src-tauri/src/auth/`.

1. La page de Microsoft s'ouvre dans le **navigateur du joueur**. Zenthra ne voit jamais le mot de passe.
2. Microsoft renvoie vers `http://localhost:<port>`, un serveur local ouvert seulement pendant la connexion. Une réponse qui ne correspond pas à cette tentative (`state`) est ignorée.
3. Le code reçu est échangé contre un jeton, puis Xbox Live, XSTS et enfin les services Minecraft.
4. Zenthra vérifie que le compte possède Minecraft Java, puis lit le pseudo et le skin.

## Session

- Les sessions sont chiffrées par Windows (DPAPI) dans `accounts.bin`, lisible seulement par le même utilisateur Windows.
- Aucun jeton n'est écrit dans les journaux ; celui que les vieilles versions du jeu affichent est masqué.
- La session est renouvelée au lancement si besoin. Sans internet, le compte reste connecté et le jeu solo reste possible.
- Se déconnecter efface la session du PC. Pour retirer l'accès côté Microsoft : https://account.live.com/consent/Manage

## Application de Zenthra

L'application Azure de Zenthra porte l'ID `9669349f-519a-4b50-9ed3-5db166d47fe9` (comptes personnels, client public, redirection `http://localhost`). Elle a été approuvée par Mojang en novembre 2026. Cet ID est public par nature ; il n'y a aucun secret.

**Ne pas la supprimer, la remplacer ni envoyer de nouvelle demande** : voir [RECONSTRUCTION_A_CONSERVER.md](RECONSTRUCTION_A_CONSERVER.md). Si Minecraft répond 403, Zenthra l'affiche clairement au lieu de simuler une connexion.

## Sans compte

« Essayer la démo » lance la démo officielle de Minecraft. Zenthra ne propose aucun moyen de jouer sans posséder le jeu.
