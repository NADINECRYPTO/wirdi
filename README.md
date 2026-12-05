# Wirdi — وِردي

Application Android de PureNica, sans compte ni publicité. Première version de validation ; les résultats réellement obtenus sont consignés dans `docs/VALIDATION.md`.

## Installation

Télécharger l’artefact `Wirdi-debug` du workflow **Android validation**, décompresser et ouvrir l’APK sur un téléphone Android 8.0 ou ultérieur. Autoriser ponctuellement l’installation depuis la source utilisée. La signature debug sert aux essais et ne constitue pas une signature de production.

## Fonctionnement

- Texte Warsh ‘an Nafi‘ intégré hors ligne : Quranpedia, mushaf 4, édition 2026-12-01, 114 sourates, 6 214 versets selon sa numérotation Madani dernier. Aucun texte Hafs de remplacement. Police Warsh fournie avec la source ; texte, signes et marqueurs conservés. Le lecteur affiche à partir du verset choisi ; revenir au verset 1 pour la sourate entière.
- Catalogue local de **17 récitateurs / 17 collections**, dont **5 incomplètes**. Recherche par nom arabe ou translittéré, favoris, choix par défaut et aperçu de 20 secondes. Détail exact dans [Sources](docs/SOURCES.md).
- Media3 : lecture par sourate, déplacement, pause, reprise locale de la position, répétition, minuterie, service d’arrière-plan et notification multimédia. Aucun alignement ou bouclage par verset, faute de repères vérifiés. Après une erreur réseau, la reprise demande une action explicite.
- Téléchargements privés autorisés par la politique MP3Quran : sélection de sourates, WorkManager, progression, annulation, nouvelles tentatives limitées, contrôle d’espace et analyse du conteneur audio avant disponibilité. Les fichiers partiels ne sont jamais proposés à la lecture. Pas de préchargement audio dans l’APK.
- Objectif personnel de lecture ou d’écoute exprimé en nombre de sourates, confirmation explicite, historique Room, calendrier du mois et marque-pages. Le temps passé n’est pas assimilé à une lecture. Progression binaire déclarée : à faire / accompli. La confirmation du jour est unique ; le mode et l’objectif sont figés dans l’entrée d’historique.
- Rappel quotidien approximatif via WorkManager, respectant les économies d’énergie Android. Le téléphone peut retarder la notification. La configuration est recalculée à l’ouverture ; WorkManager conserve les tâches après redémarrage.
- Français et arabe RTL, thèmes clair/sombre/système, taille du texte arabe réglable.

## Applications distrayantes : portée réelle

Cette version propose **un rappel lors d’une ouverture depuis la liste Wirdi**, avec lecture, écoute, accès urgent de 15 minutes ou suspension. Elle ne détecte pas les ouvertures depuis un autre lanceur, ne se substitue pas à Android Bien-être numérique et ne bloque pas un appareil. Cet état est expliqué dans l’interface. Aucune permission Usage Access, superposition, Device Admin, root ou service d’accessibilité n’est utilisée.

La visibilité des applications se limite à une requête d’intent `MAIN/LAUNCHER`, sans `QUERY_ALL_PACKAGES`. Téléphone, réglages, applications d’urgence reconnues et Wirdi sont exclus de la sélection. Les appels d’urgence et la désinstallation restent disponibles via Android. L’accès urgent ne valide jamais le Wird et n’est valable que pendant son jour local d’activation. Après validation, l’autorisation du jour expire à la prochaine date locale ; les décisions sont recalculées à chaque seconde dans l’interface.

Un véritable verrouillage par `setPackagesSuspended` relève d’un appareil/profil administré, pas d’une application Android ordinaire : https://developer.android.com/work/dpc/security. Une interception par accessibilité nécessiterait une étude et des déclarations Google Play distinctes ; elle n’est pas revendiquée ici. Aucune conformité ou approbation Google Play n’est garantie.

## Permissions et confidentialité

`INTERNET` et `ACCESS_NETWORK_STATE` : chargement audio et téléchargement. `FOREGROUND_SERVICE` et `FOREGROUND_SERVICE_MEDIA_PLAYBACK` : écoute en arrière-plan. `POST_NOTIFICATIONS` : demandée lorsque l’utilisateur active un rappel sur Android 13+. Refuser les notifications n’empêche pas la lecture. Aucun droit de stockage partagé, localisation ou contacts.

Historique, réglages et audio restent dans le stockage privé. Aucun compte, SDK publicitaire ou analytique ; sauvegarde Android désactivée. MP3Quran reçoit les requêtes réseau et l’adresse IP. La lecture du texte fonctionne sans réseau. Effacer les données ou désinstaller supprime les données locales.

## Compiler

JDK 21 recommandé, SDK Android 36, Build Tools 36, Gradle Wrapper 9.5.0 avec somme de contrôle. AGP 9.3.3, Kotlin 2.2.20, Compose BOM 2025.12.01, Room 2.8.5, DataStore 1.2.0, WorkManager 2.11.0, Media3 1.9.0. Versions figées, sans dépendances dynamiques. Compatibilité actuelle : https://developer.android.com/build/releases/agp-9-3-0-release-notes.

```sh
./gradlew assembleDebug testDebugUnitTest lintDebug
./gradlew connectedDebugAndroidTest   # appareil ou émulateur requis
```

Windows : utiliser `gradlew.bat`. Définir `ANDROID_HOME` ou créer `local.properties` avec `sdk.dir` (non versionné). Sur cet environnement Codex Windows, Java indique le dossier Documents non inscriptible malgré des écritures possibles ; la compilation locale est effectuée depuis une copie temporaire, puis les résultats sont copiés dans outputs. Aucun outil Android n’est modifié.

Le workflow `.github/workflows/android.yml` compile, teste et lance Lint avec permissions `contents: read`. Il conserve l’APK debug et les rapports. Le job d’instrumentation du même workflow utilise un émulateur GitHub Linux. Une exécution verte ne remplace pas les essais Bluetooth et téléphonie réels.

## Release et signature

```sh
./gradlew bundleRelease
```

Ce résultat est un AAB **non signé** tant qu’aucune configuration de signature de production n’existe. Pour produire une version distribuable, utiliser un keystore externe ou GitHub Secrets (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEY_ALIAS`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_PASSWORD`) dans un workflow release dédié et autorisé ; décoder uniquement dans un fichier temporaire, brancher une `signingConfig` depuis les variables d’environnement, puis supprimer le fichier. Ne jamais stocker le keystore ou les mots de passe dans Git. Aucun secret de production fourni, aucune release publique ni publication Google Play effectuée.

## Avant diffusion

Relire le rendu Warsh avec une personne compétente et l’édition source, vérifier les corrections Quranpedia (`https://quranpedia.net/api/v1/changes?since=2026-12-01`), puis tester sur téléphone les scénarios de [validation](docs/VALIDATION.md). Les droits et attributions du texte, de la police et de l’audio sont distincts de ceux du code. Conserver les fichiers de licence dans les assets.
