# StellarOBD — Guide d’utilisation (v0.1.0)

StellarOBD lit les échéances d’entretien (prochaine vidange) du compteur d’une **Dacia Sandero II Stepway X52** à l’aide d’un adaptateur **Vgate ELM327 Bluetooth**. L’application est **en lecture seule** : elle ne modifie, n’efface et ne réinitialise rien sur le véhicule.

> **Prototype non validé sur véhicule.** Les adresses, signatures et champs lus proviennent du prototype existant et ne sont pas certifiés sur un compteur réel. Comparez toujours les valeurs affichées avec le tableau de bord.

## 1. Ce qu’il faut

| Élément | Détail |
| --- | --- |
| Téléphone | Android 6.0 (API 23) ou plus récent, avec Bluetooth |
| Adaptateur | Vgate ELM327 en **Bluetooth classique (SPP)**. Les variantes **BLE uniquement** et **Wi-Fi** ne sont pas prises en charge |
| Véhicule | Dacia Sandero II Stepway X52 (compteur dont l’identification correspond aux versions prises en charge) |
| Appairage | Le Vgate doit être appairé au téléphone dans les réglages Android |

## 2. Installation

1. Ouvrir [GitHub Actions](https://github.com/PatrickRioche/STELLAR-OBD/actions) et télécharger l’artefact **`StellarOBD-v0.1.0`** d’une exécution réussie.
2. Extraire l’archive. Vérifier l’empreinte de l’APK avec `SHA256SUMS.txt` :
   ```sh
   sha256sum -c SHA256SUMS.txt
   ```
3. Installer `StellarOBD-v0.1.0.apk` sur le téléphone. L’APK est signé avec une clé de **debug** : Android peut demander d’autoriser temporairement l’installation depuis la source utilisée (navigateur, gestionnaire de fichiers…).

## 3. Préparer le véhicule et l’adaptateur

1. Stationner le véhicule, **frein de stationnement engagé**.
2. **Couper le moteur**, puis **mettre uniquement le contact** (sans démarrer).
3. Brancher le Vgate sur la prise de diagnostic (OBD).
4. Dans les réglages Bluetooth d’Android, **appairer** le Vgate (code PIN habituel selon le modèle).

## 4. Faire une lecture

1. Ouvrir **StellarOBD**.
2. Autoriser l’accès aux appareils Bluetooth si Android le demande (Android 12 et plus : permission « Appareils à proximité »).
3. Appuyer sur **Actualiser les appareils** si besoin, puis choisir le Vgate dans la liste (affiché sous la forme `nom · adresse`).
4. Appuyer sur **Lire les échéances**.
5. Confirmer la fenêtre **« Lecture à l’arrêt »** (véhicule stationné, moteur coupé, contact mis).
6. Attendre la fin de la lecture. L’état affiché passe par les étapes :
   - Connexion au boîtier
   - Initialisation du Vgate
   - Contrôle de l’arrêt du véhicule
   - Identification du compteur
   - Lecture des échéances
7. Le bouton **Annuler la lecture** coupe immédiatement la liaison.

La lecture est également interrompue si l’application passe en arrière-plan ou est fermée.

## 5. Comprendre le résultat

| Zone | Signification |
| --- | --- |
| **Kilomètres restants** | Valeur d’entretien lue sur le compteur, affichée en kilomètres |
| **Jours restants** | Valeur d’entretien lue sur le compteur, affichée en jours |
| **Intervalle configuré** | Intervalle maximal programmé dans le compteur (km / jours) |
| **Compteur** | Version du compteur (par exemple `13.00`) et tension batterie mesurée par le Vgate |

Les valeurs doivent être **comparées au tableau de bord**. En cas d’écart, ne vous fiez pas à l’application.

## 6. Contrôles effectués avant et pendant la lecture

L’application refuse de lire si l’un de ces contrôles échoue :

- **Tension** comprise entre 12,0 V et 14,8 V.
- **Moteur arrêté** (régime nul) et **véhicule immobile** (vitesse nulle).
- **Compteur reconnu** : l’identification doit correspondre à l’une des versions prises en charge.
- **Valeurs plausibles** : intervalle entre 1 000 et 50 000 km et entre 30 et 1 096 jours, valeurs restantes jamais supérieures à l’intervalle.

La liaison est **fermée après chaque lecture**, en cas d’erreur, d’annulation ou de passage en arrière-plan. Il n’y a **pas de nouvelle tentative automatique** : en cas d’échec, relancez la lecture manuellement.

## 7. Messages d’erreur fréquents

| Message | Cause probable | Que faire |
| --- | --- | --- |
| Bluetooth non disponible / Activez le Bluetooth | Bluetooth absent ou désactivé | Activer le Bluetooth dans les réglages |
| Autorisez l’accès aux appareils Bluetooth | Permission refusée | Accorder la permission puis actualiser la liste |
| Aucun appareil appairé | Vgate non appairé | Appairer le Vgate dans les réglages Android |
| Boîtier non reconnu | Adaptateur non compatible ELM327 ou réponse inattendue | Utiliser un Vgate ELM327 Bluetooth classique |
| Tension hors plage | Batterie faible ou mauvais contact | Contrôler la batterie et le branchement |
| Moteur en marche / Véhicule en mouvement | Condition d’arrêt non remplie | Stationner, couper le moteur, remettre uniquement le contact |
| Le compteur ne répond pas | Contact coupé ou adaptateur incompatible CAN | Mettre le contact, vérifier le Vgate |
| Compteur non pris en charge | Version de compteur non reconnue | Ne pas insister ; vérifier sur le tableau de bord |
| Valeurs incohérentes ou indisponibles | Lecture invalide | Relancer ; en cas de répétition, se fier au tableau de bord |
| Identification incomplète | Le Vgate ne gère pas les réponses multi-trames | Essayer un autre adaptateur ELM327 compatible |
| Liaison Bluetooth interrompue | Perte de liaison, délai dépassé | Rapprocher le téléphone, relancer la lecture |

**Si la lecture échoue, ne tentez ni commande brute ni remise à zéro** : l’application n’en propose pas et ces actions ne sont pas validées.

## 8. Remise à zéro

La remise à zéro est **verrouillée dans cette version** : le bouton est inactif, et la commande est bloquée dans l’interface, le profil X52, la couche ELM et le transport. Aucun effacement de défaut, aucune modification du kilométrage ni des intervalles n’est possible. Cette fonction ne sera envisagée qu’après validation sur véhicule (voir le [README](README.md)).

## 9. Sécurité et confidentialité

- **Liste blanche stricte** : seules 27 commandes sont autorisées (réglages ELM327, lecture régime et vitesse, ouverture/fermeture de session de diagnostic, identification et lecture de 4 champs d’entretien). Tout le reste est bloqué avant l’envoi.
- **Session de diagnostic temporaire** : la lecture ouvre une session de diagnostic sur le compteur, refermée en fin de lecture. En cas d’erreur de communication, la session expire d’elle-même.
- **Aucune connexion Internet**, aucune collecte de données. L’application ne demande que les permissions Bluetooth.
- Seuls les appareils **déjà appairés** sont utilisés ; l’application ne lance pas de recherche d’appareils.

## 10. Limites connues

- Prototype non validé sur véhicule réel ; les tests automatiques sont hors ligne (simulation) et ne couvrent pas la communication Bluetooth réelle.
- Un seul modèle de véhicule et un nombre limité de versions de compteur sont acceptés.
- Les adaptateurs ELM327 qui ne gèrent pas correctement le multi-trame ou les réglages CAN (`ATCAF`, `ATFC…`) peuvent échouer.
- L’interface est uniquement en français.

## 11. Compiler et tester (développeurs)

JDK 17, Gradle 8.10.2, Android SDK 35. Depuis la racine du dépôt :

```sh
bash tests/run.sh
gradle --no-daemon :app:assembleDebug :app:lintDebug
```

Voir le [README](README.md) pour le détail et les conditions préalables à toute version permettant une écriture.
