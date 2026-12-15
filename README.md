# MCTD Link

> **Projet archivé.** Ce dépôt n'est plus maintenu. Il est conservé comme projet d'exemple : le développement s'est arrêté avant la fin et certaines fonctionnalités ne sont pas terminées (voir [État du projet](#état-du-projet)).

MCTD Link (*Minecraft To Discord Link*) relie un compte Minecraft à un compte Discord. Un joueur demande un code au bot Discord, puis le saisit en jeu sur le serveur Minecraft pour lier les deux comptes.

## Fonctionnement

```
 Discord                         Backend partagé                     Minecraft (Paper)
 ───────                         ───────────────                     ─────────────────
 /link ───────────────▶  code temporaire (16 caractères)
                          stocké dans MongoDB (temp_codes)
                                                         ◀────────── le joueur saisit le code
                          liaison enregistrée dans MongoDB
                          + mise en cache dans Redis
```

1. Sur Discord, l'utilisateur lance la commande slash `/link`.
2. Le bot vérifie dans le cache Redis si le compte est déjà lié. Sinon, il renvoie le code temporaire existant ou en génère un nouveau (`SecureRandom`, 16 caractères alphanumériques) et l'enregistre dans MongoDB.
3. En jeu, le joueur saisit ce code. Le service `LinkService#linkPlayer` vérifie le code, enregistre la liaison Discord ↔ Minecraft dans MongoDB et la met en cache dans Redis.

## Architecture

Le projet est un build Gradle multi-module :

| Module    | Rôle |
|-----------|------|
| `common`  | Code partagé : services (configuration, bases de données, liaison, joueurs liés), modèles et accès MongoDB / Redis. |
| `discord` | Application autonome : bot Discord (JDA) avec un petit système de commandes slash par annotations. |
| `paper`   | Plugin pour serveur Minecraft Paper/Spigot 1.20.2. |

Points de conception :

- **Séparation API / implémentation** : chaque service est déclaré par une interface (`common/.../api`) et implémenté séparément (`common/.../impl`).
- **Asynchrone** : les opérations de liaison renvoient des `CompletableFuture` pour ne pas bloquer le thread principal du bot ou du serveur.
- **Deux stockages** : MongoDB est la source de vérité (codes temporaires, liaisons) ; Redis (via Redisson) sert de cache partagé pour les liaisons, indexées par UUID Minecraft et par identifiant Discord.
- **Commandes Discord par annotations** : une méthode annotée `@CommandMethod(name, description)` est découverte par réflexion, enregistrée auprès de Discord, puis appelée à la réception de la commande (`CommandsServiceImpl`).
- **Configuration JSON** : au premier lancement, un `config.json` par défaut est copié puis lu avec Jackson.

## Stack technique

- Java 17 (cible de compilation, minimum requis par Paper 1.20.2)
- Gradle 9.7 (Kotlin DSL) et [Shadow](https://gradleup.com/shadow/) pour produire des JAR autonomes
- [JDA](https://github.com/discord-jda/JDA) 5 (beta) pour le bot Discord
- Spigot API 1.20.2 et [Cloud Command Framework](https://github.com/Incendo/cloud) pour le plugin
- MongoDB (driver synchrone) et Redis ([Redisson](https://github.com/redisson/redisson))
- Jackson, SLF4J / Logback

## Lancer le projet

### Prérequis

- JDK 17 ou plus récent
- Une instance MongoDB et une instance Redis
- Un bot Discord et son token

### Compiler

```bash
./gradlew shadowJar
```

Les JAR sont produits dans `<module>/build/libs/` (`mctdlink-discord-1.0-SNAPSHOT-all.jar`, `mctdlink-paper-1.0-SNAPSHOT-all.jar`).

### Bot Discord

```bash
export MCTDLINK_TOKEN="<token du bot>"
java -jar discord/build/libs/mctdlink-discord-1.0-SNAPSHOT-all.jar
```

Au premier lancement, le fichier `config/config.json` est créé dans le dossier courant. Il contient les accès MongoDB et Redis :

```json
{
  "mongodb": { "host": "127.0.0.1", "username": "...", "password": "...", "database": "...", "port": 27017 },
  "redis":   { "host": "127.0.0.1", "username": null, "password": null, "database": 0, "port": 6379 }
}
```

### Plugin Paper

Copier le JAR `mctdlink-paper` dans le dossier `plugins/` d'un serveur Paper 1.20.2. Le plugin ne contient pas encore de `config.json` par défaut (voir ci-dessous).

## État du projet

Le développement s'est arrêté avant la fin. Ce qui fonctionne et ce qui manque :

**Fait**
- Connexion et déconnexion propres à MongoDB et Redis
- Système de commandes slash Discord par annotations
- Commande Discord `/link` : création ou récupération d'un code temporaire
- Logique de liaison côté backend (`LinkService#linkPlayer`) et cache Redis des joueurs liés

**Non terminé**
- Pas de commande en jeu : le plugin Paper ne fait qu'initialiser les bases de données, rien n'appelle encore `linkPlayer`.
- Le module `paper` n'embarque pas de `config.json` : le plugin échoue au démarrage tant que ce fichier n'est pas ajouté à ses ressources.
- Les codes temporaires n'expirent pas et ne sont pas supprimés après utilisation.
- Pas de commande pour délier un compte, ni de tests automatisés.

**Défaut connu**
- Quand un joueur déjà lié saisit un code, `LinkService#linkPlayer` passe son pseudo Minecraft à `LinkResult.AlreadyLinked`, dont le message annonce un compte Discord.
