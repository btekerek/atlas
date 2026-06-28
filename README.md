# ATLAS

A 2D logistics and economic strategy game built in Java. You run a transportation company — lay road networks, bridge rivers, build garages, buy vehicles, assign routes, and turn a profit moving cargo between industrial facilities and cities before the money runs out.

---

## Features

### Map & Terrain

The game world is a large grid (96 × 56 tiles by default) with nine distinct tile types: empty land, roads, cities, industrial facilities, water, forest, bridges, stops, and garages.

Terrain is procedurally generated at map creation. Every new game starts with a horizontal river that winds sinusoidally across the map, widens to two tiles on larger maps, and sprouts a vertical branch in the upper-right quadrant. Two elliptical lakes are placed deterministically using the same seed, so the geography is varied but reproducible. Forest clusters are seeded in the upper-right and lower-left corners of the map with random tree counts (1–4 per tile).

### Supply Chain

The economy runs on two parallel production chains:

```
MINE        → Iron Ore  →  STEEL MILL   → Steel  → (city demand)
FOREST CAMP → Wood      →  PAPER MILL   → Paper  → (city demand)
```

Raw extractors (mines, forest camps) produce one unit of their output every five simulation ticks without needing any input. Processors (steel mills, paper mills) consume one unit of input and produce one unit of output per tick, but only when they have stock. All facilities cap at 50 units per cargo type so they never balloon indefinitely.

Six cities are pre-placed on the map. Each city has a per-cargo demand level that drifts slowly up or down over time, so optimal routes become suboptimal and players need to adapt. Cities also act as sources for passenger cargo.

### Infrastructure

**Roads** cost €500 per tile on empty land and €900 on forested tiles (clearing cost). Every placed road tile must be connected — via the existing network — to a city, facility, or garage anchor. The connectivity check runs a full BFS so isolated floating roads are impossible.

**Bridges** span contiguous water tiles and come in three grades:

| Type   | Cost per tile | Max span | Speed limit |
|--------|--------------|----------|-------------|
| Wooden | €1,500       | 2 tiles  | 1           |
| Stone  | €3,000       | 4 tiles  | 2           |
| Steel  | €5,000       | 8 tiles  | 4           |

The bridge service automatically detects the shortest horizontal or vertical water crossing from the selected tile and validates that both banks are road-network tiles before building.

**Stops** are placed on roads or bridges and automatically link to any adjacent facility or city. They serve as the pickup and delivery points vehicles use to exchange cargo.

**Garages** are 3 × 2 structures placed on empty land for €5,000. They are the home base for vehicles and the site where maintenance happens.

### Vehicles

Four vehicle types are available, each with a fixed speed, cargo capacity, purchase price, and maintenance cost:

| Vehicle       | Cargo          |
|---------------|----------------|
| Bus           | Passengers     |
| Minivan       | Passengers     |
| Truck         | Raw materials (ore, wood) |
| Freight Truck | Finished goods (steel, paper) |

Vehicles age over time. As they get older their mandatory maintenance interval shortens (down to a minimum), so older fleets cost more to run. When maintenance is due, a vehicle automatically navigates back to its nearest garage tile (via BFS), pays its maintenance fee, and resumes its route.

### Routes & Pathfinding

Routes are ordered lists of at least two stops. Vehicle movement between stops is computed each tick using BFS over road-network tiles (roads, stops, bridges, city tiles). Traversal respects bridge speed limits — a vehicle faster than the limit waits the proportional number of extra ticks before crossing.

Vehicles follow a ping-pong pattern: they travel from stop A to stop B to stop C, then back C → B → A, and so on, continuously cycling the route. At each stop the vehicle unloads any cargo the linked entity accepts, then loads compatible cargo from whatever stock is available.

### Economy

The player starts with €100,000. Every build action, vehicle purchase, and maintenance event deducts from capital; every delivery earns revenue:

| Cargo      | Revenue per unit |
|------------|-----------------|
| Passengers | €5              |
| Iron ore   | €8              |
| Wood       | €6              |
| Steel      | €20             |
| Paper      | €15             |

The economy tracks a full transaction log with income/expense totals. If capital hits zero the game triggers bankruptcy. A low-capital warning appears in the UI when funds drop below €20,000.

### Simulation Clock

The simulation runs at four speed settings: **Paused**, **Normal**, **Fast**, and **Very Fast**. All time-driven systems — facility production, forest growth, city demand drift, vehicle movement, vehicle aging, and maintenance scheduling — are driven by a single tick counter so behaviour is fully deterministic and survives save/load.

### Forest Growth

Living forests spread and grow between ticks. Every 24 ticks each forest tile has an 18% chance to increase its tree count (up to 4). Every 30 ticks the service picks candidate empty tiles adjacent to existing forest and, with a 14% chance per attempt, seeds a new one-tree forest there. Roads built into forested tiles clear the trees; the growth system never colonises non-empty tiles.

### Persistence

Game state is saved to JSON files in `~/.atlas/saves/`. Each save records the full tile grid, all facility and city states (including stock and demand), all vehicles (position, cargo, age, route traversal state), all routes, economy capital and transaction history, and the simulation tick count.

Writes are atomic — the file is written to a temporary sibling first, then moved into place, so a crash during serialisation leaves the previous save intact. The system supports multiple named save slots and a dedicated quick-save slot. The load screen lists all saves sorted by time, showing capital, vehicle count, and route count for each entry without parsing the full file again.

When a save is loaded, vehicles that were mid-route resume from their exact tile position with their cargo intact and their next maintenance tick preserved.

### User Interface

- **Main menu** — New Game, Load Game, Exit
- **Game screen** — scrollable tile map rendered using the Kenney RPG Urban tileset, with pixel-smooth vehicle animation between tiles
- **Minimap** — always-visible compact overview of the full map; click or drag to jump the main viewport
- **Inspector sidebar** — shows tile type, facility stock levels, city demand, and vehicle details on hover/click
- **Toolbar** — mode buttons for placing roads, bridges (with type selector), stops, and garages; route creation panel; vehicle purchase panel; speed controls
- **Save / Load screens** — named saves with timestamps and metadata previews

### Testing & CI

Tests are written with JUnit 5 and cover the economy, road and bridge services, forest growth, game map operations, route creation and validation, vehicle service, persistence round-trips, and edge cases in the mapper. Code coverage is measured with JaCoCo.

The GitLab CI pipeline runs two stages: a `build` stage that packages the JAR (skipping tests) and a `test` stage that runs the full test suite and publishes JUnit XML reports and a JaCoCo coverage report as pipeline artifacts.

---

## Tech Stack

- **Language:** Java 21
- **GUI:** Swing
- **Architecture:** MVC
- **Build:** Maven
- **Testing:** JUnit 5
- **Coverage:** JaCoCo
- **Serialisation:** Gson
- **Tileset:** [Kenney RPG Urban Pack](https://kenney.nl)
- **CI:** GitLab CI

---

## Running the Project

```bash
mvn exec:java
```

Or build a JAR first and run that:

```bash
mvn package -DskipTests
java -jar target/atlas-1.0-SNAPSHOT.jar
```

Run the test suite:

```bash
mvn verify
```
