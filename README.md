# LAN Scanner

Application Android (Kotlin + Jetpack Compose) qui liste les appareils présents
sur votre réseau local (Wi-Fi et Ethernet), avec une interface sombre inspirée
de la capture d'écran fournie (type app de box internet).

## Fonctionnalités

- Détection automatique de votre IP locale et de votre sous-réseau.
- Balayage ("ping sweep") du sous-réseau pour trouver les appareils actifs.
- Lecture de la table ARP du système (`/proc/net/arp`) pour associer IP ↔ adresse MAC.
- Résolution du constructeur (vendeur) à partir de l'adresse MAC, via une table
  locale intégrée + tentative optionnelle en ligne (api.macvendors.com) si le
  téléphone a accès à Internet.
- Résolution du nom d'hôte (reverse DNS) quand disponible.
- Icône par type d'appareil (téléphone, ordinateur, caméra, TV/streaming, robot,
  imprimante, routeur, objet connecté...) déduite du nom d'hôte / du vendeur.
- Badge de connexion Wi-Fi / Ethernet **pour votre propre appareil**.
- Bouton de rafraîchissement en haut à droite, avec barre de progression du scan.
- **Écran de détail par appareil** (au clic sur une ligne) : icône, statut,
  informations (IP, MAC, constructeur, temps de réponse, dernière détection),
  et pour votre propre téléphone un vrai indicateur Wi-Fi (SSID, qualité du
  signal) et un débit mesuré en direct via les compteurs système.
- **Personnalisation du nom** d'un appareil (bouton "PERSONNALISER" dans le
  détail) : alias enregistré localement sur le téléphone, sans toucher au
  réseau.
- Bouton "Bloquer cet appareil" présent pour la fidélité visuelle avec
  l'interface d'origine ; il explique honnêtement pourquoi une app tierce ne
  peut pas réellement bloquer un appareil sans accès admin au routeur (voir
  section limitations).

## Limitations importantes (à lire avant de comparer avec l'app de votre box)

L'application de votre Freebox/box (visible dans la capture) obtient ses
informations **directement depuis le routeur**, qui sait exactement quel
appareil est en Wi-Fi ou en Ethernet, et peut mesurer le débit de chacun.

Une application Android classique, sans accès admin au routeur, ne peut pas
obtenir ces informations pour les *autres* appareils du réseau :

- **Wi-Fi vs Ethernet** : impossible à déterminer pour les autres appareils
  (seul votre propre appareil peut être identifié avec certitude). Les autres
  apparaissent avec un badge "LAN" neutre.
- **Débit montant/descendant par appareil** : non disponible sans accès root
  ou API du routeur.
- **Adresses MAC** : la lecture de `/proc/net/arp` fonctionne sur de nombreux
  appareils Android mais peut être restreinte selon la version d'Android ou le
  constructeur. Si l'adresse MAC n'est pas lisible, seule l'adresse IP est
  affichée pour cet appareil.
- **Base de constructeurs (OUI)** : la table embarquée couvre les vendeurs les
  plus courants (Apple, Google, Samsung, TP-Link, Roborock, Espressif...) mais
  n'est pas exhaustive. Une résolution en ligne est tentée en complément.

Pour une app avec la fidélité exacte de la capture d'écran (débit temps réel,
Wi-Fi/Ethernet par appareil), il faudrait interroger l'API de la box
elle-même (ex. API Freebox officielle) plutôt que scanner le réseau depuis un
simple téléphone client.

## Ouvrir et compiler le projet

### Option A — Android Studio (recommandé)

1. Installez [Android Studio](https://developer.android.com/studio) (dernière version).
2. `Fichier > Ouvrir`, sélectionnez le dossier `NetworkScanner`.
3. Laissez Android Studio synchroniser Gradle (il génère automatiquement le
   wrapper Gradle si besoin, aucune action manuelle requise).
4. Branchez un appareil Android (ou utilisez un émulateur connecté au même
   réseau que votre PC) et cliquez sur ▶ Run.

### Option B — Ligne de commande

Ce projet ne contient pas le wrapper Gradle (fichier binaire `gradle-wrapper.jar`,
généré automatiquement par Android Studio à l'ouverture). Pour builder en CLI
sans passer par Android Studio, deux solutions :

- Le plus simple : ouvrez une fois le projet dans Android Studio (il génère le
  wrapper), puis utilisez ensuite `./gradlew assembleDebug` depuis un terminal.
- Ou, si vous avez Gradle installé globalement (`gradle -v` pour vérifier),
  générez le wrapper vous-même à la racine du projet :
  ```bash
  gradle wrapper --gradle-version 8.7
  ./gradlew assembleDebug
  ```
  L'APK généré se trouve alors dans `app/build/outputs/apk/debug/`.

Assurez-vous que la variable `ANDROID_HOME` (ou `local.properties` avec
`sdk.dir=...`) pointe vers votre installation du SDK Android.

Le projet cible `minSdk 26` (Android 8.0+) et `compileSdk/targetSdk 34`.

## Structure du projet

```
app/src/main/java/com/example/networkscanner/
├── MainActivity.kt              # Point d'entrée, gestion des permissions
├── model/Device.kt              # Modèle de données d'un appareil
├── network/
│   ├── NetworkScanner.kt        # Logique de scan (ping sweep + ARP + reverse DNS)
│   └── OuiVendors.kt            # Résolution constructeur à partir de la MAC
├── storage/DeviceNameStore.kt   # Alias de noms personnalisés (SharedPreferences locales)
├── viewmodel/DeviceViewModel.kt # État UI (StateFlow) + renommage
└── ui/
    ├── NetworkScannerApp.kt     # Navigation liste <-> détail
    ├── DeviceListScreen.kt      # Écran principal (liste des appareils)
    ├── DeviceDetailScreen.kt    # Écran de détail d'un appareil
    └── theme/                   # Couleurs, typographie (thème sombre)
```

## Permissions utilisées

- `ACCESS_WIFI_STATE`, `ACCESS_NETWORK_STATE` : lire l'état réseau courant.
- `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` : requis par Android sur
  certaines versions pour accéder aux informations Wi-Fi détaillées.
- `INTERNET` : uniquement pour la résolution optionnelle du constructeur en
  ligne (fonctionne aussi hors-ligne, juste avec une base plus limitée).
