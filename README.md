# Eldritch Horror

A Fabric mod for Minecraft 26.4.1. Each player has a count of the nights they have lived through,
sanity they are never shown, and something that occasionally comes looking for them.

The mod is in early development. The design is in `docs/superpowers/specs/`.

## Requirements

- JDK 25
- Fabric Loader 0.20.1 or newer, Fabric API and GeckoLib 5.6 (to play)

On Debian or Ubuntu:

```sh
apt-get install -y openjdk-25-jdk-headless
export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64
```

## Building

```sh
./gradlew build
```

The mod jar is written to `build/libs/`. `build` also runs both sets of tests.

## Testing

```sh
./gradlew test          # unit tests (JUnit)
./gradlew runGameTest   # game tests on a headless Minecraft server
```

## Running in development

```sh
./gradlew runClient
./gradlew runServer
```
