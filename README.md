# ATLAS

## 1. Project Description

ATLAS is a sophisticated 2D logistics simulation and economic strategy game developed in Java that tasks players with architecting a profitable transportation empire within a procedurally influenced, grid-based ecosystem. Built on a strict Model-View-Controller (MVC) architecture, the game forces players to act as high-level planners who must bridge the geographical gap between raw material sources, mid-chain processors, and high-demand urban centers. The gameplay loop centers on strategic infrastructure management where every placed road tile and stop carries both an upfront capital cost and a recurring maintenance burden, requiring careful budgetary oversight to avoid a bankruptcy-triggered "Game Over." Players manage their fleet through strategically placed Garages, purchasing specialized vehicles to execute complex, repeating circular routes that drive the global economy.

## 2. Chosen Subtasks

### I. Forests
Trees can appear on empty tiles. There can be 1-4 trees on a tile. Over time, the number of trees on a tile can increase (e.g., 1 → 4), and new trees can appear on adjacent empty tiles.
Roads can also be built on forested tiles, but at a higher cost (clearing).

### II. Rivers and Lakes
The map should also have water fields that, when initially placed (either pre-set or randomly
generated), form lakes and rivers. There should be at least 3 different bridge types in the
game, with different costs, maximum bridge distances, and speed limits.

### III. Garage
The player should be able to build one or more garages, which also need to be connected to the road
network. Vehicles can be purchased and maintained in the garage. Vehicles should automatically
return to the garage for maintenance at specified intervals. The older a vehicle is, the more frequent
maintenance it should require. There should be an option to sell over-aged vehicles to avoid further
operational difficulties and costs.

### IV. Persistence 
It should be possible to save a given game state and later load a selected saved game state to continue
playing. After loading, vehicles that were in motion at the time of saving should resume their journey
from where they were located. The system should also support handling multiple save files.

### V. Continuous Movement
The movement of vehicles between tiles on the game map should not be jumpy but continuous.
Vehicles can still logically be exclusively on a single tile at any time, but their movement between tiles
should be animated and smooth.

### VI. Minimap
The game map should be larger than the displayed area and should be scrollable in both X and Y
dimensions for navigation. For easier orientation, a navigable minimap should be part of the game
interface.


---

## 3. Technical Stack
* **Language:** Java 17+
* **Framework:** MVC Architecture
* **GUI:** Swing / JavaFX
* **Testing:** JUnit 5
* **Build System:** Maven / Gradle


---