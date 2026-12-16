# StellarOBD — Android v0.1.0

Prototype natif Java du projet CLAP pour le suivi des échéances d’entretien sur Dacia Sandero II Stepway X52. Interface en français, Android 6.0+ (API 23), Bluetooth classique SPP.

**Prototype non validé sur véhicule.** Les adresses, signatures, sessions temporaires et champs d’entretien X52 proviennent du prototype existant ; ils ne sont pas certifiés sur un compteur réel. Le logiciel n’écrit ni ne réinitialise les valeurs véhicule. Le profil de lecture utilise des sessions de diagnostic temporaires et le contrôle de l’arrêt véhicule. Aucun effacement de défaut, aucune modification du kilométrage ni des intervalles. La remise à zéro est bloquée dans l’interface, le profil X52, la couche ELM et le transport. Pas de terminal libre ni de nouvelle tentative automatique.

## Installation et premier essai

1. Télécharger l’artefact `StellarOBD-v0.1.0` dans [GitHub Actions](https://github.com/PatrickRioche/STELLAR-OBD/actions), après réussite de la compilation. Extraire l’APK et vérifier son SHA-256 avec `SHA256SUMS.txt`.
2. Installer l’APK de test signé avec une clé debug (autoriser temporairement l’installation depuis la source utilisée si Android le demande).
3. Véhicule stationné, frein de stationnement engagé, moteur coupé et contact mis : brancher le Vgate, l’appairer dans les réglages Android. Les variantes BLE uniquement ou Wi-Fi ne sont pas prises en charge.
4. Ouvrir StellarOBD, actualiser la liste, autoriser les appareils Bluetooth si demandé, sélectionner le Vgate, puis lire les échéances. Comparer les résultats au tableau de bord. Si la lecture échoue, ne pas tenter de commande brute ou de remise à zéro.

Aucune connexion Internet ni collecte de données dans l’application. La liaison est fermée après chaque lecture, en cas d’erreur, d’annulation ou de passage en arrière-plan.

## Construction et tests

JDK 17, Gradle 8.10.2, Android SDK 35. Depuis la racine :

```sh
bash tests/run.sh
gradle --no-daemon :app:assembleDebug :app:lintDebug
```

GitHub Actions exécute les tests CAN/ISO-TP, la lecture simulée du compteur, les refus d’écriture, les garde-fous, l’assemblage, le lint et la vérification de signature. Les tests hors ligne ne sont pas une validation physique et ne couvrent pas la communication Bluetooth réelle.

## Avant toute version permettant la remise à zéro

Vérifier la référence exacte du Vgate et du tableau de bord, les trames de lecture et les valeurs par rapport au compteur, les conditions d’arrêt, la tension et les erreurs de session. Une éventuelle écriture devra faire l’objet d’une validation indépendante spécifique à la référence ECU, d’une confirmation explicite, d’un marqueur persistant avant envoi et d’une relecture de contrôle. En cas de perte de liaison après envoi, le résultat resterait inconnu : pas de réémission automatique. Ces fonctions d’écriture ne sont pas présentes dans cet APK.
