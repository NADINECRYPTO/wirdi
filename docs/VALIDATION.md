# Vérifications et limites — 5 décembre 2026

## Résultats vérifiés

Version de code testée : `0a84bfcc3b3f38fab385703ae913b970a85a49f8`, branche `feat/wirdi-android`.

[Workflow GitHub réussi](https://github.com/NADINECRYPTO/wirdi/actions/runs/47511818651) — les deux jobs sont terminés avec succès.

| Vérification | Résultat réel |
|---|---|
| GitHub, JDK 21 : assembleDebug, testDebugUnitTest, lintDebug | Réussite, 3 min 31 s |
| Tests unitaires | 5 réussis : date locale, minuit, expiration urgente, déclaration et suspension |
| Tests sur émulateur GitHub Android 15 / API 35 | 5 réussis, installation et lancement de MainActivity inclus, 3 min 26 s |
| Parcours Compose | Accueil français, liste des sourates, ouverture du lecteur, passage aux paramètres arabes |
| Données et stockage sur émulateur | Intégrité Warsh, 17 collections, rejet de fichiers absents/corrompus, persistance Room |
| Compilation locale Windows, JDK 25 | APK debug et APK de tests générés ; Lint réussi ; dernier build applicatif en 1 min 54 s |
| Android Lint local | 0 erreur, 15 avertissements : mises à jour disponibles, API cible, service multimédia exporté et recommandation KTX |
| Signature de l’APK local | APK Signature Scheme v2 vérifié avec apksigner ; signature debug uniquement |
| Téléphone réel | Aucun appareil accessible ; aucun essai revendiqué |

[APK debug GitHub](https://github.com/NADINECRYPTO/wirdi/actions/runs/47511818651/artifacts/15928344671) · [Rapports compilation](https://github.com/NADINECRYPTO/wirdi/actions/runs/47511818651/artifacts/15928823346) · [Rapports émulateur](https://github.com/NADINECRYPTO/wirdi/actions/runs/47511818651/artifacts/15929318401).

Les commits documentaires postérieurs ne modifient pas le code applicatif testé. Les APK debug locaux et GitHub ont des certificats debug distincts ; utiliser une seule provenance, ou désinstaller avant de changer de provenance.

## Données et droits

Le gzip officiel Quranpedia mushaf 4 est conservé dans les sources et son SHA-256 correspond au manifeste officiel 2026-12-01 : `cfbc5fa19d88f4b362620a4db39929a1c71a0d63b3faea6193f73980764b54c1`. Il contient 114 sourates et 6 214 versets selon sa numérotation. Les séquences ont été contrôlées.

Le merger d’assets Android décompresse automatiquement `warsh.json.gz` en `warsh.json` dans l’APK. Le chargeur utilise ce nom effectif. Les 2 863 505 octets livrés ont été comparés au fichier officiel décompressé : identiques. SHA-256 du JSON : `a23abd7ee5b01333eefb639784fea75e4e9fdba716b9132f0d51f0681a84d18d`. Le test Android vérifie cette empreinte, sans modification ni normalisation du texte.

La police Warsh 3.0 originale WOFF2 est conservée. Tous les caractères du texte et des marqueurs sont couverts par sa cmap. Son EULA autorise usage, copie et distribution gratuits ; la vente et la modification de la police sont interdites. Licence complète dans les assets.

Les 17 collections audio sont explicitement identifiées par rewaya_id 2, 10 ou 18 dans l’API officielle MP3Quran. Cinq sont incomplètes ; liste exacte dans SOURCES.md. Une requête HEAD sur un fichier de chacune a renvoyé HTTP 200 ; détail dans AUDIO-ENDPOINT-AUDIT.json. La politique officielle autorise copie et liens. Ces contrôles ne constituent ni une relecture savante du Coran ni une audition humaine de chaque enregistrement.

## Échecs corrigés

- Incompatibilité initiale de la dernière BOM Compose avec SDK 36 : versions stables compatibles sélectionnées.
- Annotation opt-in Media3 requise par Lint : ajoutée.
- Ancien paquet SDK `tools` supprimé des dépôts Android : installation explicite SDK 36 dans le workflow.
- Nom d’asset gzip incorrect à l’exécution : corrigé après échec du test sur émulateur.
- Test supposant un décalage fixe pour Casablanca : remplacé par des bornes de minuit calculées avec les règles du fuseau système.
- Une résolution Maven transitoire du plugin Kotlin a échoué sur un ancien runner ; le workflow final a résolu les dépendances et réussi.

L’AVD Windows local ne démarre pas avec l’accélération disponible au processus. Le mode logiciel a été tenté sans appareil ADB opérationnel. Les essais sur émulateur réussis proviennent du runner GitHub Linux.

## Essais restant à faire sur téléphone

1. Contrôler le rendu de tous les signes Warsh avec une personne compétente et l’édition source ; vérifier les petits écrans, la grande police et le thème sombre.
2. Écouter plusieurs récitateurs ; tester écran verrouillé, Bluetooth, casque débranché, appel entrant, minuterie et audio focus. Ces scénarios audio n’ont pas été exécutés par les cinq tests Android.
3. Télécharger une courte sourate, annuler puis relancer ; activer le mode avion et écouter localement. Tester espace faible, réseau interrompu et fichier supprimé/corrompu. La validation du conteneur et de la première trame ne remplace pas un décodage intégral.
4. Déclarer un Wird de lecture puis, un autre jour, d’écoute. Vérifier historique, marque-pages, reprise du verset choisi, changement de date et fuseau.
5. Refuser/révoquer les notifications, redémarrer et contrôler le rappel approximatif. L’accès urgent ne valide pas le Wird et ne traverse pas minuit local. Téléphone, réglages, désinstallation et ouvertures directes doivent rester disponibles.

## Limites fonctionnelles explicites

- Rappel des applications uniquement pour les ouvertures lancées depuis Wirdi ; aucune interception globale ni verrouillage système.
- Progression déclarative binaire, sans preuve de lecture ou mesure automatique d’écoute. Objectifs en sourates uniquement.
- Reprise du verset explicitement choisi, sans déduction automatique du verset visible pendant un défilement.
- Minuterie liée au service de lecture, sans restauration après mort du processus. Reprise audio manuelle, pas de démarrage automatique après reboot.
- WorkManager soumis aux délais et limites Android. Une nouvelle tentative recommence le fichier ; pas de reprise HTTP partielle ni de téléchargement continu garanti au-delà de la durée maximale d’un Worker.
- Catalogue figé, consultable hors ligne et extensible par collections auditées ; aucune mise à jour automatique non vérifiée.
- Rappel à l’heure pleine, approximatif et recalculé à la réouverture après changement de fuseau.
- Aucune synchronisation texte/audio, boucle par verset, objectif de pages/hizb/juz, traduction, signature de production ou publication Google Play.
