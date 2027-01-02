# Eldritch Horror

A Fabric mod for Minecraft 26.4.1. Each player has a count of the nights they have lived through,
sanity they are never shown, and something that occasionally comes looking for them.

The mod is in early development. Three steps of it are built:

1. The night count and its stages, omen nights, hidden sanity, and the screecher, which comes looking
   for you.
2. The stranger, who watches from behind cover and at windows; night-gaunts, which carry players off
   from under the open night sky; and the warding lantern, which holds them back.
3. Deep Ones, who come ashore in groups at night and remember who killed them; and the kraken, which crushes
   boats and eats swimmers on deep ocean, can be killed with much effort, and is kept off by a warding float.

- Playtest notes, on how to install it and try it: [step 1](docs/playtest-step-1.md),
  [step 2](docs/playtest-step-2.md) and [step 3](docs/playtest-step-3.md)
- Decisions made while building, and open questions: [step 1](docs/step-1-decisions.md),
  [step 2](docs/step-2-decisions.md) and [step 3](docs/step-3-decisions.md)
- [Design](docs/superpowers/specs/2027-01-01-eldritch-horror-mod-design.md): what the whole mod is meant to be
- [Credits](CREDITS.md): where every picture, model and sound comes from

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
