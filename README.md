# Zenthra

Launcher Minecraft Java pour Windows (Rust, Tauri 2, React) et client Fabric. En reconstruction : voir la [feuille de route](ROADMAP.md) pour ce qui fonctionne vraiment.

## Développer

Il faut Node.js, Rust avec la chaîne `x86_64-pc-windows-msvc`, les Build Tools de Visual Studio et WebView2.

```powershell
cd launcher
rustup override set stable-x86_64-pc-windows-msvc
npm install
npm run tauri dev
```

`npm run dev` ouvre seulement l'interface dans un navigateur, avec des données simulées (`?onboarding`, `?offline`, `?lang=en`).

## Vérifier

```powershell
cd launcher
npm test
npm run build
cargo test --manifest-path src-tauri/Cargo.toml
```

Test de démarrage : avec `ZENTHRA_SMOKE=1`, le launcher démarre sans fenêtre et se ferme avec le code 0 si l'interface a bien chargé. `ZENTHRA_DATA_DIR` change le dossier des données.

Essai d'installation réelle (télécharge plusieurs centaines de Mo, n'ouvre pas le jeu) :

```powershell
$env:ZENTHRA_DATA_DIR = "$env:TEMP\zenthra-essai"
cargo test --manifest-path src-tauri/Cargo.toml real_install -- --ignored --nocapture
```

Ensuite, `real_launch` ouvre Minecraft en démo jusqu'au menu puis le ferme (`$env:ZENTHRA_TEST_VERSION` obligatoire, par exemple `1.8.9`).

## Client Fabric

Il faut un JDK 25.

```powershell
cd client
.\gradlew.bat build
.\gradlew.bat :26.4.1:runClientGameTest
.\gradlew.bat :1.21.11:runClientGameTest
```

`runClientGameTest` ouvre le vrai jeu, utilise les menus et prend des captures.

## Diffuser

Compiler d'abord le client (`.\gradlew.bat build` dans `client`), car le launcher le contient. Ensuite, toujours avec `npm run release` : cette commande retire les chemins du PC du programme et refuse un résultat qui contient le nom du compte Windows.

## Licence

GPL-3.0. Composants repris : [docs/COMPOSANTS_TIERS.md](docs/COMPOSANTS_TIERS.md). Non affilié à Mojang ni à Microsoft.
