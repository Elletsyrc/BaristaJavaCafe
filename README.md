<p align="center"><img src="docs/banner.svg" alt="Milk tea cups on a shop counter" width="100%"></p>

# Barista Milk Tea Simulator - Deluxe Edition

**By Crystelle Villanueva**

<p>
  <a href="#features"><img src="https://img.shields.io/badge/Features-FF5666?style=for-the-badge" alt="Features"></a>
  <a href="#screenshots"><img src="https://img.shields.io/badge/Screenshots-495F41?style=for-the-badge" alt="Screenshots"></a>
  <a href="#run"><img src="https://img.shields.io/badge/Run-00FDDC?style=for-the-badge" alt="Run"></a>
  <a href="#documentation"><img src="https://img.shields.io/badge/Docs-FFCCC9?style=for-the-badge" alt="Docs"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License_MIT-2E5339?style=for-the-badge" alt="License MIT"></a>
</p>

A story-driven terminal game in Java. Run a milk tea shop for 7 days, raise $200 for rent, and deal with a rival who wants you gone.

<img src="docs/divider.svg" alt="" width="100%">

## Features
- 🎬 Animated cutscenes, transitions and particle bursts in ASCII
- 🔀 Three story choices with three approaches each
- 🎭 Eight endings, from heartbreaking to joyful
- 🏆 Upgrades, achievements, leaderboard and saved profiles

<img src="docs/divider.svg" alt="" width="100%">

## Screenshots
Rendered from the game's own terminal output. Fonts and colors vary by terminal. Some show story spoilers.

### Animated title
![Animated title](docs/screenshots/01-intro.png)

### Main menu
![Main menu](docs/screenshots/02-main-menu.png)

### Prologue
![Prologue](docs/screenshots/03-prologue.png)

### Meeting the landlord
![Meeting the landlord](docs/screenshots/04-landlord.png)

### Taking an order
![Taking an order](docs/screenshots/05-order.png)

### Brewing and shaking
![Brewing and shaking](docs/screenshots/06-brewing.png)

### Happy customer burst
![Happy customer burst](docs/screenshots/07-reaction.png)

### Supply shop
![Supply shop](docs/screenshots/08-supply-shop.png)

### The rival arrives
![The rival arrives](docs/screenshots/09-rival.png)

### Story choice
![Story choice](docs/screenshots/10-choices.png)

### The storm
![The storm](docs/screenshots/11-storm.png)

### Ending: Legend of Mabini
![Ending: Legend of Mabini](docs/screenshots/12-ending-legend.png)

### Ending: Evicted
![Ending: Evicted](docs/screenshots/13-ending-evicted.png)

### Achievements
![Achievements](docs/screenshots/14-achievements.png)

### Recipe book
![Recipe book](docs/screenshots/15-recipe-book.png)

<img src="docs/divider.svg" alt="" width="100%">

## Requirements
- JDK 8 or later
- A terminal at least 80 columns wide and 28 rows tall, with ANSI color (or use `--plain`)

<img src="docs/divider.svg" alt="" width="100%">

## Run
From this folder:

    javac -d out src/BaristaGame.java
    java -cp out BaristaGame

Without color:

    java -cp out BaristaGame --plain

<img src="docs/divider.svg" alt="" width="100%">

## Documentation
- [How to play](docs/GAMEPLAY.md)
- [Story and endings](docs/STORY.md) (spoilers)
- [Code guide](docs/TECHNICAL.md)

<img src="docs/divider.svg" alt="" width="100%">

## License
MIT. Copyright (c) 2026 Crystelle Villanueva. See [LICENSE](LICENSE).
