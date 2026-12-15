# StellarOBD

Prototype Java du projet CLAP pour le suivi des échéances d’entretien sur Stepway X52.

- `Elm.java` dialogue avec un adaptateur ELM et décode les réponses CAN/ISO-TP.
- `X52.java` lit les échéances et contient la logique de remise à zéro après confirmation, avec relecture de contrôle.

**Prototype non validé sur véhicule.** Les tests couvrent uniquement le décodage de trames simulées. La compatibilité avec un compteur réel reste à vérifier. En cas de perte de liaison après envoi, le résultat est inconnu. Ne pas répéter automatiquement la commande.

Le transport Bluetooth, l’interface Android et la configuration de construction de l’APK restent à intégrer. L’application devra notamment implémenter les contrôles de confirmation et de persistance prévus par `Events.beforeSend()`.

## Tests hors ligne

Avec un JDK 17 ou supérieur, depuis la racine du dépôt sous Bash, exécuter

```sh
javac --release 17 -encoding UTF-8 -d out app/src/main/java/fr/intervalle/stepway/*.java tests/ElmTest.java
java -cp out fr.intervalle.stepway.ElmTest
```
