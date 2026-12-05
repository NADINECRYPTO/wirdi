# Vérifications et limites

État au 5 décembre 2026. Ce document sera mis à jour avec les résultats effectifs des compilations et des workflows.

## Données et droits

- Fichier officiel Quranpedia mushaf 4 : SHA-256 comparé au manifeste officiel 2026-12-01 et identique. 114 sourates, 6 214 versets, séquences de numéros contrôlées. Aucune modification du fichier gzip distribué.
- Police Warsh 3.0 : fichier original WOFF2 conservé. EULA embarquée extraite et conservée ; autorisation d’utilisation, copie et distribution, sans vente ni modification de la police.
- 17 collections audio explicitement identifiées par rewaya_id 2/10/18 dans l’API MP3Quran. Liste exacte dans SOURCES.md. Cinq collections ont moins de 114 sourates. Autorisation de copie/liens dans la politique officielle MP3Quran consultée le 5 décembre 2026.
- Ces vérifications de provenance et structure ne constituent pas une relecture savante du texte ni une audition humaine de chaque fichier.

## Compilation et tests automatisés

Premier essai : échec de métadonnées AAR, les versions Compose 2026.11.01 demandaient API 37.1. Versions ajustées vers Compose BOM stable 2025.12.01 et Media3 1.9.0 pour API 36. Vérification locale finale réussie : `assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug`, BUILD SUCCESSFUL en 2 min 51 s. Cinq tests unitaires réussis, zéro échec. APK de tests Android compilé, pas exécuté localement. Lint : zéro erreur et 15 avertissements (versions plus récentes disponibles, cible Android, service multimédia exporté requis et recommandation KTX). Une annotation opt-in Media3 manquante a été corrigée avant cette exécution.

Cinq tests unitaires couvrent le jour local, minuit, la suspension et les bornes de l’accès urgent. Les tests Android vérifient données Warsh, catalogue, rejet des fichiers absents/corrompus, Room et parcours français/arabe. Leur présence dans le dépôt ne signifie pas qu’ils ont été exécutés.

## Émulateur local et téléphone

ADB ne voit aucun appareil réel. L’AVD Pixel_8 local refuse de démarrer : accélération matérielle requise, Windows Hypervisor Platform non accessible au processus. Aucun essai sur téléphone réel n’est revendiqué. Un job d’instrumentation Linux est fourni dans le workflow pour tenter les essais sur émulateur GitHub. Le mode logiciel local a aussi été tenté, sans appareil ADB disponible.

## Essais à réaliser sur téléphone

1. Installer et ouvrir l’APK, refaire l’accueil en français puis en arabe. Contrôler RTL, petits écrans, grande police, thème sombre et rendu de tous les signes Warsh avec un lecteur compétent.
2. Choisir plusieurs récitateurs ; vérifier les collections incomplètes et écouter les sourates. Tester mise en veille, écran verrouillé, Bluetooth, casque débranché, appel entrant, minuterie et perte d’audio focus.
3. Télécharger une courte sourate, vérifier la progression, annuler puis relancer, activer le mode avion et écouter le fichier local. Tester stockage faible, interruption réseau et suppression d’un fichier ; un fichier corrompu doit proposer une suppression et un nouveau téléchargement.
4. Valider un Wird de lecture puis, un autre jour, d’écoute ; vérifier historique, marque-pages, reprise du verset choisi et changement de date/fuseau. L’accès urgent ne valide pas le Wird, expire après 15 minutes et ne traverse pas minuit local.
5. Refuser/révoquer les notifications ; relancer et redémarrer. Contrôler le rappel approximatif. Téléphone, réglages, désinstallation et ouvertures directes des applications doivent rester disponibles.

## Limites fonctionnelles explicites

- Rappel des applications limité aux ouvertures lancées depuis Wirdi ; aucune interception globale.
- Progression déclarative binaire, sans preuve de lecture ni mesure automatique d’écoute. Objectifs en sourates uniquement.
- Minuterie liée au service de lecture : pas de restauration après mort du processus. Reprise audio manuelle, pas de redémarrage automatique après reboot.
- Téléchargements WorkManager soumis aux délais et contraintes Android ; pas de poursuite garantie au-delà de la limite d’exécution d’un Worker. Une nouvelle tentative recommence le fichier, sans reprise HTTP partielle. Validation du conteneur et première trame, pas décodage intégral.
- Catalogue figé et consultable hors ligne, extensible par fichier de collections vérifiées. Pas de mise à jour automatique non auditée.
- Rappel quotidien à l’heure pleine, pas à la minute ; recalcul à la réouverture après changement de fuseau.
- Pas de synchronisation texte/audio, boucle par verset, objectif de pages/hizb/juz, traduction, ni signature de production.

## Contrôles supplémentaires

Tous les caractères du texte et des marqueurs sont couverts par la table cmap de la police Warsh livrée. Une requête HTTP HEAD sur une sourate de chacune des 17 collections audio a renvoyé 200 ; résultats exacts dans AUDIO-ENDPOINT-AUDIT.json. Cela ne prouve pas la conformité auditive de tous les fichiers.
