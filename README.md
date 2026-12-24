# Zenthra

Launcher Minecraft Java pour Windows (Rust, adapté de OneClient de Polyfrost) et client Fabric. En reconstruction : voir la [feuille de route](ROADMAP.md) pour ce qui fonctionne vraiment.

## Launcher

Il faut Rust avec la chaîne `stable-x86_64-pc-windows-msvc`, les Build Tools de Visual Studio, Node.js 22 ou plus, et un JDK 25 pour le client.

```powershell
cd client; .\gradlew.bat build; cd ..\desktop   # le launcher contient le client
node scripts/packs.mjs                            # prépare les packs de mods livrés dedans
$env:SQLX_OFFLINE = 'true'
cargo build -p oneclient_app                      # version de développement : target/debug/zenthra.exe
$env:RUST_MIN_STACK = 8388608; cargo test --workspace
```

En développement, les données vont dans `%APPDATA%\Zenthra\Launcher-dev`. `zenthra.exe --launch "1.21.11 Fabric"` lance une version. `ZENTHRA_PAGE_FILE` donne un fichier texte : la page écrite dedans (par exemple `/app/wardrobe`) s'ouvre.

`launcher/` est le launcher précédent (Tauri), gardé jusqu'à ce que le nouveau l'ait remplacé partout.

## Client Fabric

Il faut un JDK 25.

```powershell
cd client
.\gradlew.bat build
.\gradlew.bat :26.4.1:runClientGameTest
.\gradlew.bat :1.21.11:runClientGameTest
```

`runClientGameTest` ouvre le vrai jeu, utilise les menus et prend des captures. `ZENTHRA_TEST=audit` vérifie seulement, sans fenêtre, que chaque mixin convient à la version. Avec `ZENTHRA_MODS`, il charge aussi les mods du dossier `<ZENTHRA_MODS>/<version>`, par exemple ceux que le launcher installe.

## Diffuser

Toujours avec `node scripts/release.mjs` dans `desktop` : cette commande retire les chemins du PC du programme, refuse un résultat qui contient le nom du compte Windows, puis fait l'installateur, le signe et écrit `target/release/latest.json`. Pour publier : une version GitHub `v<version>` avec l'installateur et `latest.json`.

## Licence

GPL-3.0. Composants repris : [docs/COMPOSANTS_TIERS.md](docs/COMPOSANTS_TIERS.md). Non affilié à Mojang ni à Microsoft.
