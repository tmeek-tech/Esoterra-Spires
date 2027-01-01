# Reference

For pack makers and for whoever works on the mod next. The [README](../README.md) says what a player meets.

## Where the cities stand

The overworld is divided into cells of `spacing` x `spacing` chunks (160, so 2,560 blocks a side). Each cell holds one
city at most. The mod looks at the lie of the land all over the cell, before any of it is made, and takes the best
place for one: a low hill or a broad level with room on every side, water or mountains in sight if there are any, and
no cliffs through its streets. Of places about as good it takes the one in the rarer land, so that deserts, badlands,
jungles and cherry groves get their share.

A city stands in one kind of land, by the tags `grows/...` [below](#biome-tags): at least 85 in 100 of the places in it and
within 40 blocks of its walls are of the kind its middle is of, and where another kind begins, its wall stops six
blocks before that. Only a strip of other land less than 40 blocks wide does not stop it. Water, rivers and shores
(`grows/any`) count as either, but a city's middle never lies on one, for nothing would tell what sort of city that is. So a
city never lies half in the desert and half in the green (`city/Site.welcome`, `city/City.limits`).

A cell that is all sea or all peaks has none. With Tectonic and Esoterra:
Depths three to four cells in five have a city; in the plain overworld, where a river is never far, one in five or six.

`data/esoterra_spires/worldgen/structure_set/cities.json`

| Field | |
|---|---|
| `spacing` | the side of a cell, in chunks. At least 56; a city and its aqueduct need some 45 |
| `salt` | changes which cities a seed gives |

The set's type is the mod's own (`esoterra_spires:city`): it asks the city planner where its chunks are. Put a file of
the same name in a data pack to change it. Every city is worked out from the world's seed, so these must not change in
a world that already has cities: chunks made later would no longer fit.

`data/esoterra_spires/worldgen/structure/city.json` is the structure itself: what `/locate`, maps and advancements know
of a city. `spawn_overrides` keeps monsters from spawning in it.

The structure builds nothing. That is done by a feature, `esoterra_spires:city`, which
`data/esoterra_spires/forge/biome_modifier/city.json` gives to every biome at the `fluid_springs` step, and which does
nothing where no city lies. The reason is Distant Horizons. In its default mode it makes its far land with the world's
own generator, four chunks a side at a time, and never sees a structure that starts outside those; a city starts up to
eight chunks away. As a feature it is in every chunk it belongs in, whoever makes the chunk. For the same reason the
ground is shaped by asking where the cities are (`BeardifierMixin`), not which structures reach into a chunk. A world
made without structures has no cities.

Distant Horizons 3.5.0 also has structures drawn into its rough first look of far land, into a stand-in world with no
chunks. It takes only those of the `surface_structures` step, which is why `city.json` names that one, and of a random
spread only one start to a cell. For that world, and no other, a city's pieces do build (`Builder.outline`): the 114
blocks round the middle, bare, without what is hidden, and of the houses only their roofs and upper walls, which keeps
it under the quarter of a million blocks that Distant Horizons will remember.

## The cities below

They are built only where Esoterra: Depths makes its deep layers (`world/DepthsCaves` asks it, by name).

**The ancient cities.** `StructureMixin` looks at every structure start as it is made. An ancient city that begins in those
layers is made over by `DeepCities.ancient`: of the game's pieces only the one with the portal is kept, as it is, turned so
that its front looks to where the caves lie most open, and one piece of ours (`esoterra_spires:deep_city`) holds the whole city
round it. The structure stays `minecraft:ancient_city`, so `/locate`, maps, advancements and whatever else asks for it find
it, and its own `spawn_overrides` hold. Where they stand is Depths' affair: one to each cell of its Blue Reaches that has
the room.

**The cities of the Deep Gardens** are a structure of this mod, `data/esoterra_spires/worldgen/structure/gardens_city.json`,
spread by `structure_set/gardens_cities.json` (`random_spread`, 64 chunks apart, at least 32). Of nine places round the chunk
that gives, the city takes the one farthest from Depths' ways down, and there is none if all lie within 104 blocks of one.
`tags/worldgen/biome/has_structure/gardens_city.json` has the biomes of that layer, though where the layer is counts, not the tag:
Depths gives a place down there its biome only when it fills the chunk. `spawn_overrides` keeps everything from spawning
in it by itself.

Neither changes the land's shape. A city is one drawing that says of every block in it what it is: stone, air, or rock where
there is none. It is laid into each chunk after everything else in that chunk is done (the end of
`applyBiomeDecoration`), so nothing grows through it, and whoever was set down in those caves is taken out again. Features that
would start inside a city or within 14 blocks of one are left out as well, for they may reach into a chunk that is done. Ore
may. A structure reaches eight chunks at most, which is why they are no larger.

What they are built of is in the lands `reaches` and `gardens`, as for the others. Some fields are for them alone:

| Field | |
|---|---|
| `rock` | what stands for the land's rock where the city needs some and there is none |
| `sculk`, `veins` | what has overgrown the ancient cities |
| `fix` | single blocks that stand there as they are, by the names in `city/Fix.java`, in small letters: `"fix": {"lantern": "minecraft:lantern"}`. One that comes in several ways takes a list |

Chests are filled from `minecraft:chests/ancient_city` (one from its `_ice_box`), `esoterra_spires:chests/gardens_city` and
`esoterra_spires:chests/gardens_den`.

**Who hears whom.** A sculk sensor hears eight blocks far. None is set within ten of a street that is not the sculk's, and
each shrieker has two within seven. `Reaches.reach` walks the city keeping 8.5 from every sensor: from the gate one gets to
the portal and to some nine tenths of those streets.

**The dens** are vents made the way Depths makes its own, tall and wide enough that its chimney spiders can live in them; each
spider is set down by Depths' own code (`LurkerVents.find`, `settleAt`). Depths brings new ones only to the vents of its own
field, so a den stays empty once its spider is dead. No lane passes within the spider's hearing but the one that leads to it.

## The Sunback

`esoterra_spires:sunback`, 60 health, harmless, in a box 2.85 blocks wide and 1.95 high; the spawn egg is in the creative inventory. It does not come by the biomes'
spawn lists. `world/Dwellers` looks round each player in or near a city on the land every two seconds, and while fewer than
eight are within a hundred blocks one may move in, at least 36 blocks away, on open ground or a roof, where nobody can see it
come: the first at once, the last after a few minutes. They stay for good, and keep within some 50 blocks of where they came. So
cities that were made before there were any have them too. `doMobSpawning` off keeps new ones out.

The skin (`Skin`: 0 green, 1 sand, 2 red, 3 pale) goes by the biome it came into. `data/esoterra_spires/loot_tables/entities/sunback.json`
says what it leaves.

Its box is an ordinary one that clings to a side of itself and finds its way over floors, walls and ceilings
(`lizard/climb`). What one sees is worked out by each player's own game (`lizard/body`): a spine laid over the stones, and six
feet, each on a block of its own, found anew with every step. `LizardSpec.SIZE` says how much larger it is than its cousin; the box
in `Lizards` has to grow with it. All of that came from the Mossback of Esoterra: Depths, by the same
author, and grew a third pair of legs. `tools/art/sunback.py` makes its shape and its skins.

## Biome tags

| Tag (`esoterra_spires:...`) | |
|---|---|
| `has_structure/city` | where a city may stand: its middle, and most of the land round it |
| `has_structure/gardens_city` | the biomes of the Deep Gardens, see [above](#the-cities-below) |
| `grows/woodland`, `cherry`, `cold`, `wetland`, `jungle`, `savanna`, `desert`, `badlands` | which land a biome counts as: what a city there is built of and buried in, and where it ends. Biomes in none go by their weather |
| `grows/any` | water, rivers and shores, which go with any land |

Esoterra: Depths' own biomes are in the tags as optional entries. The land in a city's middle says what the whole of it is
built of; what may grow in it is asked of the biomes, part by part (see
[below](#what-a-city-takes-from-the-land-under-it)).

## Lands: what a city is built of and what has become of it

One file for each land, `data/<namespace>/esoterra_spires/lands/<land>.json`. The mod's own are in the namespace
`esoterra_spires`; a file of the same name in any other namespace goes before it, and so does one in a data pack that
stands above the mod. `/reload` reads them again; cities that have been looked at already keep what they had until the
world is opened again.

| Field | |
|---|---|
| `veil` | what has laid itself over the city, and what it was built for: `green` (grass, ivy, trees), `snow` (the same, with snow blown against the walls; steep roofs), `sand` (dunes over the streets and through the ground floors; thick walls, flat roofs, wind catchers) or `dust` (the same, 0.62 as deep) |
| `great` | the stones its great buildings may be of, with weights. A city takes one |
| `houses` | the stones its houses may be of, with weights. A family's houses are of one |
| `roofs`, `slates` | what covers domes and spires, and gabled roofs |
| `bronze`, `bronze_post` | rings, figures and inlays; thin posts |
| `lamp`, `lamp_out`, `glass` | a lamp that still burns, one that does not, what is left in the windows |
| `turf`, `earth` | the ground and what lies under it, where the land itself has none that anything grows in (bare rock, say) |
| `drift`, `drift_layer`, `drift_slab` | what the dunes are of: whole blocks, thin layers (a block with `layers` from 1 to 8), and the half block that stands in where no mod has such layers |
| `gravel` | loose stones in worn paving |
| `moss`, `moss_carpet`, `moss_face` | moss in blocks, on floors and on walls (a block with a side for each wall, as vines have), for biomes that have beds of it |
| `creepers` | what may climb on the walls (a block with a side for each wall), the likeliest in such a land first and without weights. A whole city has only the first of them that grows on at least a quarter of its ground, never two kinds: two together look like a mistake |
| `hang`, `hang_tip`, `tufts` | plants that hang from arches and their lowest block; grasses and bushes. Only those of them are set that some feature of the biome sets as well |
| `planted` | trees of Esoterra: Depths (`esoterra_depths:tree/<name>`) that people were fond of. They stand along the avenues where the biome has trees of that wood and those leaves; elsewhere it is one of the biome's own that does not get tall |
| `planted_else` | the same by any configured feature's full name |

Blocks are written `"3 create:cut_limestone_bricks | minecraft:stone_bricks"`: a weight (left out, it is 1), then the
block, then what to take where that one is missing, as many as you like. Properties go in brackets as in commands
(`immersive_weathering:ivy[age=10]`). A field can be a list of such lines or a single one, and can be left out or be `[]`
where a land has none of it.

## What a city takes from the land under it

Nothing here is written in a file: it is read off the biomes and the ground, so other mods' lands count as well.

| | |
|---|---|
| The ground in streets and courts | the land's own top block, as the chunk has it before the city lies on it, if anything grows in that: turf, podzol, sand. Where it is rock, scree or clay, the `turf` of the land's file |
| Dunes | in the desert and the badlands, of that land's `drift`, in layers an eighth of a block thick. They run with Depths' wind and end 14 to 38 blocks outside the walls, in tongues and bays |
| Moss | in blocks and carpets only where some feature of the biome lays those. Elsewhere there are mossy stones only, 0.35 to 0.85 of what there would be in the dampest wood, and none where it is dry (`lush` under 0.36) or cold (`Climate.moss`) |
| Snow | where it falls in that biome at that height |
| Grass, flowers, bushes | those of the land's `tufts` that some feature of the biome sets as well, and its small flowers. The biome's own features run after the city and add theirs. Dead bushes on the sand are among them |
| Ivy or vines | the one of the land's `creepers` that the biomes under the city have, on the whole city |
| Trees in and on the houses | of the biome's own kinds, the common ones more often, in the height bands Depths keeps them to; none where it has none |
| Wild trees, bamboo | the biome's own, where `City.roots` finds light: seven courts in ten, here and there in a square or a lane, never on a roof |

`Growth` reads what a biome grows from its list of features as the game runs them, with every mod's additions. It leaves
out what looks for places in caves, and trees that only stand by a river, at a gorge or alone in miles of land.
`/spires dev grows` writes what it found for each biome to `grows.txt` beside the server.

## Stones

`data/<namespace>/esoterra_spires/stones/<stone>.json`: the blocks of one stone, by what is made of them. Lands name them.

| Field | Left out, it is as | |
|---|---|---|
| `wall` | | sound walls. The one field that must be there |
| `cracked`, `mossy`, `worn` | `wall`, `wall`, `cracked` | walls that time has got at |
| `rough`, `rough_mossy`, `rough_worn` | `cracked`, `rough`, `rough` | the core of a wall where its face has dropped off, and heaps |
| `base` | `rough` | footings and buttresses |
| `trim`, `carved`, `sign`, `smooth`, `column` | `wall`, `trim`, `carved`, `wall`, `trim` | dressed edges, ornaments, the people's signs, statues, columns (a block with an `axis`) |
| `floor`, `floor_worn` | `wall`, `cracked` | floors |
| `paving`, `paving_worn`, `paving_mossy` | `floor`, `paving`, `paving` | streets |

Stairs, slabs and walls are not written down: they are found by the block's name, as `create:cut_tuff_brick_stairs` for
`create:cut_tuff_bricks`. For blocks that have none, the table `SHAPED` in `city/Dress.java` names a stand-in; where
that fails as well, the whole block is set.

Everything in these files is looked for by name when a city is first planned, so a block of a mod that is not
installed costs nothing. A land file that cannot be used is reported in the log, and its cities are built as woodland's.

## What is kept out of the cities

- **Boulders, lakes, fallen logs, cave mouths** and whatever else a biome sets on the ground (`world/KeepOut`), and its
  trees and bamboo except where they have room and light. Anything deeper than 14 blocks under the streets is left alone, and so is
  what players grow with saplings and bone meal.
- **Outside the walls** the same things come where they like, but not on the ruins there: no tree within two blocks of a stone or
  on an old road, no bush within one, no boulder, pool or fallen log in a chunk with ruins in it or close beside it. What dresses the mouths
  of caves is let be.
- **Not** what only lays another top on the land: Depths' bare rock, scree, pavement, salt, thin sand and patches of soil go
  on up to the walls. With a Depths older than 0.50.7 these stay out, a chunk at a time, some 22 blocks before them.
- **Other structures** of the surface (villages, pyramids, portals, Depths' ruin towns) that would start within 170 blocks of the
  walls, badlands mineshafts too; pillager outposts and mansions within 260.
- **Monsters** born of the dark, by night's own spawning, a patrol, reinforcements or a phantom's sky, from any mod, in the
  cities on the land and in those below; there also those that Depths sets down by itself. Spawners, eggs and commands
  still work, what is already about can walk in, and a shrieker still calls its warden.

## Commands

| Command | |
|---|---|
| `/locate structure esoterra_spires:city` | the nearest city on the land |
| `/locate structure minecraft:ancient_city` | the nearest ancient city |
| `/locate structure esoterra_spires:gardens_city` | the nearest city of the Deep Gardens. The first time it takes some seconds, for Depths has to work out its ways down first |
| `/spires cities [cells]` | every city within that many cells (operators), with its land and its stones |
| `/spires dev grows` | writes what cities would grow in every biome of the world |
| `/spires dev ruins <x> <z> <file>` | writes down every ruin, every piece of the older wall and every stretch of road outside the walls of the city whose cell that place lies in |
| `/spires dev land <x> <z> <size> <step> <file>` | writes a stretch of land for the offline look |

## Worlds from version 0.1.0

That version had 262 blocks of its own. `world/Before` turns each into the block that stands in its place now as the
world is opened, on Forge's `MissingMappingsEvent`; no other version needs it.

## How a city is made

`com.esoterra.spires.city` plans and draws the cities and knows nothing of the game; `com.esoterra.spires.world` puts
them into it.

1. `Site` finds the place, `Survey` smooths the ground there to slopes a street can climb and heaps it a little toward
   the middle, as old cities stand on their own rubble. `Cover` looks at the land every sixteen blocks: how damp it is and how
   much sand, moss and snow it has, and goes over smoothly from one to the next.
2. `City` plans it whole, in the order it grew: how far it reaches in each direction before water, a cliff or another land
   stops it, the citadel's terrace, the gates and the wall's towers, the aqueduct's way. `Ways` then treads the streets: each is
   the cheapest path between two places over a net of small steps, where slopes, turns and uneven ground cost and an
   existing street costs little, so that they bend and run together. Halls and towers are set beside them, tallest
   toward the middle so that they make one skyline. Lanes go to every door that has none and to all ground too far from
   a street. `Plots` gives what is left to houses, which grow until they meet; what no house can use is a court or a gap.
   Each house then learns what stands against each stretch of its walls, so that it has no window there and, if it is
   family, a door. Last come the rooms and arches over the lanes. It took half a second to two seconds on the two slow cores
   this was tested on, once for each city.
3. `Lot` draws a building when a chunk first needs it. `Great`, `Towers`, `Halls`, `Homes`, `Houses` and `Works` build
   its body from solids cut to half blocks (`Solid`, `Vox`, `Kit`), and set the hand-drawn pieces into it (`Pieces`;
   windows, doors, arcades, oriels, courses, fountains and the like in
   `src/main/resources/esoterra_spires/pieces/*.txt`, one letter a block; `README.txt` there is the key).
4. `Age` lets it stand empty for a few thousand years: vaults fall in, tops break off along a slanting line, sides open,
   whatever lost its support comes down and lies in heaps, the facing falls from the walls, and moss, ivy and
   trees (`Grove`) move in, as far as the land has them: `Paint` and `Dress` leave out what it has not. No part of a building is ever wood but the trees that came later.
   Little grows on the heads of walls or hangs down right to a ledge, and no flower stands over a wall that shows from the
   side, for the sake of Distant Horizons: it leaves out what one can walk through, gives its colour to the block right
   under it, and has only a few colours to a column, so that what is uppermost dyes much of the wall below. For the same
   reason a bronze roof ends in a course of stone.
5. `Paint` lays the ground, the wall and the buildings a column at a time, each choice from the plan or a hash of the
   place, so a city comes out the same whichever chunk is made first. `veil` lays the land's sand, earth or snow over it
   all, up to the height that `Mantle` gives: dunes with a lee and a crest, washed-up earth, drifts. Outside the walls the
   dunes lie on the land as it is and even its steps out, the more the deeper they lie.
6. `CityBeardifier` draws the land round it toward its streets while the chunk's terrain is made. `CityFeature` then has
   `Builder` lay the chunk's part of it, after the land's own ground is laid and before anything grows: `Soil` reads what
   the ground is of, `Dress` says which block stands for each part, from the files above, `Palette` finds it in the game,
   and the trees of the avenues are planted last. Nothing grows in a thin layer of sand, so `Builder` only notes where those
   go, and `DustFeature` (`esoterra_spires:dust`, at the `top_layer_modification` step) lays them when all has grown. A plant
   that would stand half a block or more under them gets a whole block of sand under it instead of a hole, and beside a
   cactus, which breaks where anything firm lies against it, there are none.

### Outside the walls

What lies out there is planned by `Outskirts`, last of all and by chances of its own, and nothing in the city asks after it: a city is
block for block the same with it and without. Nothing of it is nearer to the walls than twelve blocks but the roads, and nothing
farther from the city's middle than 336, a little less than what a city answers for. The land keeps its shape.

1. **The older wall** runs 54 blocks outside the city's own, never nearer than 38, straight from one corner to the next with a corner
   every fifty blocks or so, and a gate wherever one of the city's roads goes out. Where it would stand in water, on a cliff, in a land of
   another kind, or over or under everything round it, there never was any. At the gates and at three corners in four something
   is left: a stump of a tower, or a tower, and some wall to either side of it that falls away to rubble; between them, now and then, a length
   by itself. `Ring.column` says for each column near the line what it holds: the wall's face or its heart and the row it
   ends at, a piece no higher than a man, its foot, the stones that came off it, or only those it stood on. At least one piece
   of it is always as high as it was, nine rows with a walk and battlements.
2. **The roads** run on from the city's gates through the outer ones and some thirty blocks past them, less and less of them as they go. Beside them
   stand tombs, steles, milestones and tomb houses, and two figures before the greatest gate.
3. **The pockets.** One by every road, more in every quarter, and then one in each of the widest gaps that are left, until there is
   none wider than some fifty blocks. Each is a shell or a wall that shows from afar with four to seven ruins round it, nearly all of them
   of the kind one steps over, most of one family's stone. Some two dozen more lie by themselves. Paths, mostly lost, go from the
   pockets to the roads.

`Remains` has the drawings, 22 shapes of every size, each drawn as it lies now and in two layers: what *stands*, on a level floor, and what
*lies*, every stone of it on its own column's ground, so that a house's outline follows a slope. `Age` then goes over the first as over
any building. A ruin is set down only where the land is dry, of the city's own kind and level enough for its shape
(`Outskirts.put`). In game they are lots like the city's buildings (`Lot.outer`), and the wall and the roads are laid with the ground
(`Paint.beyond`). The plan knows nothing of caves, so where one has broken through to the surface the ground lies far under its place in the plan;
nothing is laid in such a column (`Paint.HOLE`), and a road or a house ends at the edge. The structure of the city does not count
any of them (`CityStructure`), so its rule about monsters ends where it did.

### Those below

`Deep` is one drawing for a whole city (`Vox`, with its own way of turning). `Reaches` and `Gardens` draw in it, ground and halls first;
`Quarter` then fills what is left with houses wall to wall, `House` and `Houses` build those, and `Pieces`
(`pieces/deep.txt`) dresses them. Each took two to six seconds on those two cores, once for each city, on the thread that makes its
first chunk. The game has one such thread less than the computer has cores, and needs them for small things that must not wait,
so `Aside` has it put another to work for as long as a city is planned or waited for, above ground too. What the server does
every tick (`Calm`, `Dwellers`) never waits for a plan.

- `Reaches` has a fixed plan, gate, nave, square, portal, lake, with everything about it loose: terraces that step in and out,
  stairs, houses, where the caves come in (it looks where they are and cuts a way from each), and five hearts from which the
  sculk spreads. `light` goes over the streets that are not the sculk's and sets a crystal or a lamp wherever it is too dark to see
  them from afar.
- `Gardens` has five levels, and halls that reach through several of them, each turned and placed anew. `Warren` digs lanes that sway
  between them and the gates until no house is without one; `knit` joins what is still apart; `Light` floods the city with
  the light of all that glows in it, and where a lane stays dark something is made to grow or a lamp to burn.
- `Walk` goes through a finished drawing on foot, for the tests and for the chests: none stands where one cannot get to.
- `DeepCities` keeps the plans, `DeepPiece` is the structure's piece, `DeepBuilder` lays a chunk's part. How far a city reaches
  is known from its seed alone (`Deep.Outline`), so asking whether a place is in one costs next to nothing.

### Between the mods

The lie of the land comes from `Lay`: with Esoterra: Depths from that mod's own surface oracle, found by name, and
without it from the world's density at a few points of a column. Both answer the same for the same place whatever was
asked before, which the cities rest on.

`DepthsLand` is where the two mods agree with each other, through Depths' class `BuiltLand` (from 0.50.7 on, found by name
as well). We tell it how far any column lies outside a city, how high the land itself is there, and how deep in sand the
city is buried. Its dunes, pools and benches then run out before the walls by themselves, as they do before a temple; what
only lays another top on the land goes on up to them; it does not take a roof in the next chunk for a cliff; and in the
badlands its sheets of red sand close up within some 90 blocks of a city that is buried in it (from 0.50.8 on). It tells us
which way its wind blows, and in the chunk that is being made how far the thin layers of its own sand will reach over the
top block of a column (`fine`), so that the city's sand goes on at the very height the land's ends at.

## Working on it

- `./gradlew build` makes the jar.
- `python3 tools/art/sounds.py` makes the sounds (or only those named: `wind`, `ring`, `glass`, `sunback`),
  `python3 tools/art/icon.py` the icon, `python3 tools/art/sunback.py` the lizard's shape and skins.
- `src/test` holds the planner to what must always be so: the same seed gives the same city, houses stand wall to wall
  and in nobody else's ground, every street can be walked to, spans rest on two houses, no timber anywhere, a city stops
  where another kind of land begins and none stands across two, deserts lie under sand, one plant climbs its walls and not
  two, nothing grows in a city that the land has not, no land is touched beyond its edge, and every land finds its blocks
  with all of the other mods or none. Of what lies outside the walls (`OutskirtsTest`): the city comes first and is not touched by it, it keeps to
  dry, level ground and out of the roads, there are ruins on every side and of every shape, the older wall stands in pieces, some of them high, and
  never as a ring, no stone hangs in the air, and nothing is built down into a hole. Of the cities below (`DeepTest`): one comes from the gate to the portal unheard, a good part
  of the city is the sculk's and its shriekers can be woken, the portal has its room, one gets to every level, every chest and
  every den of a Gardens city, and from no place in one sees a tenth of it. Of the lizard (`SunbackBodyTest`): it has six feet, they
  stand on the ground and do not slide.
- `src/preview` and `tools/look` look at the cities without the game (never in the jar); `tools/look/look.sh` runs them.
  `LookPlan` lays a city on a stretch of land written out by `/spires dev land <x> <z> <size> <step> <file>`, `Check`
  plans many and looks for drawings that do not fit their lots and stones that hang in the air, `LookRemains` lays the ruins outside
  the walls out in rows, a shape to a row. `render.c` draws what
  they write with the real blocks, as `blocks.py` finds them in the unpacked jars of the game and the mods, and
  `world.py` turns a real world's region files into the same. `LookDeep reaches|gardens OUT seed x y z turn [rock file]` does
  it for the cities below; with `LOOK_CAVE` set `render` draws by the light of the blocks alone.
