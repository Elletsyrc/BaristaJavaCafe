# Barista Milk Tea Simulator - Deluxe Edition

**By Crystelle Villanueva**

A story-driven terminal game in Java. Run a milk tea shop for 7 days, raise $200 for rent, and deal with a rival who wants you gone.

## Features
- Animated cutscenes, transitions and particle bursts in ASCII
- Three story choices with three approaches each
- Eight endings, from heartbreaking to joyful
- Upgrades, achievements, leaderboard and saved profiles

## Requirements
- JDK 8 or later
- A terminal at least 80 columns wide and 28 rows tall, with ANSI color (or use `--plain`)

## Run
From this folder:

    javac -d out src/BaristaGame.java
    java -cp out BaristaGame

Without color:

    java -cp out BaristaGame --plain

## Documentation
- [How to play](docs/GAMEPLAY.md)
- [Story and endings](docs/STORY.md) (spoilers)
- [Code guide](docs/TECHNICAL.md)

## License
MIT. Copyright (c) 2026 Crystelle Villanueva. See [LICENSE](LICENSE).
