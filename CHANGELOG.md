# 2.2.0
- Added new hooks to customize how players and other humanoids pose and hold their items (from upcoming mod Nodule)
- Animated models (using the bedrock format) now render faster
- Glowing layers now only render the parts that actually glow
- Bone hitboxes can now be hit even when they are far away from the mob's body
- Bone hitboxes can now make a mob take more or less damage depending on where it's hit, projectiles included
- Projectiles now hit the bone hitboxes inside the mob's regular hitbox
- Added a mode where players and projectiles can only hit the bone hitboxes of a mob, ignoring its regular hitbox
- Bone hitboxes can now deal the mob's normal melee damage to whatever they touch
- By default bone hitboxes no longer touch anything through walls
- Added an event for when a player right clicks an entity
- Fixed some hits on bone hitboxes being ignored when turning quickly or after the server turned them on or off
- Fixed bone hitboxes being slightly misplaced far away from spawn
- Fixed hits on bone hitboxes being ignored when the player had extra reach
- Fixed LivingDeathEvent not firing on fabric when a player died
- Fixed LivingHurtEvent firing on fabric when the entity was immune to the damage
- Fixed PlayerChangedDimensionEvent giving the wrong origin dimension on fabric
- Fixed blocks cancelled with EntityPlaceBlockEvent still using up the item and removing what was there before on fabric
- Fixed blocks cancelled with EntityPlaceBlockEvent showing fewer items than you really had on neoforge
- Fixed KnightLibUtil#getEntitiesInLineOfSight not finding mobs or players
- Fixed KnightLibColor#toInt giving wrong colors when a value was above 1

# 2.1.1
- Fixed a random crash on neoforge startup when several mods using knightlib register their content at the same time
- Fixed a random crash on neoforge client startup when several mods register persistent sound profiles at the same time

# 2.1.0
- Added multiple client sided events for passenger rendering and weapon custom swing animations
- The essence entity blacklist and whitelist accept entity tags (like #minecraft:skeletons), and whitelisted entities drop essence even when they aren't monsters
- Polished the config screen and added list config entries
- Fixed config screen edits to a value that was already changed not being written to disk
- Fixed config file comments showing the current value as the default once it was changed
- Fixed server update tags and block entity data packets stopping client animation controllers
- Fixed the GAME_RENDERER_TAIL post shader stage handing out a broken projection matrix
- Fixed cutscene camera inheriting movement bobbing from the player

# 2.0.5
- Fixed sodium freezing knightlib animated textures on their first frame

# 2.0.4
- Refactor internal automaton into a modular way to implement it easier
- Internal automaton no longer searches for creative/spectator players
- Internal automaton now uses plain states instead of literal ids
- Internal Automaton behaviors now receive the damage source when damaged
- Fixed internal automaton forced exits freezing behaviors

# 2.0.3
- Fixed mirrored box UVs assigning east/west textures to the wrong faces

# 2.0.2
- Fixed particle keyframe locators not working with shaderpacks

# 2.0.1
- Fixed particle keyframe worldspace transform using the inverse view rotation matrix incorrectly

# 2.0.0
- Added a brand-new animation system, as an extension of the vanilla rendering system, compatible with bedrock's convention
- Added 4 new conventional client-sided events
- No longer using geckolib as a mandatory dependency

# 1.6.2
- Entity drops internal api now resolves entity matching in a different order, preventing mods like JER from showing incorrect drops

# 1.6.1
- Bossbar links are now cleared on world reload

# 1.6.0
- Added a [dev] campath manager (experimental) to easily create custom camera cutscenes
- Added an attachment processor utility that can be hooked to any entity (syncs data automatically)
- Added new client and server knightlib events
- Fixed a case where the neoforge's persistent data utility wouldn't be correctly loaded on a dedicated server
- Fixed a case where the tick scheduler could crash the game on very rare occasions
- Fixed a case where some very occasional crashes could occur due to a race condition caused by a parallel registration stage on neoforge

# 1.5.5
- Visual rework of the in-game config screen (for knightlib and dependant mods)
- Fixed a case where unsaved modified values inside the in-game config screen would be cleared when resizing the game's window

# 1.5.4
- Fixed a case where the great chalice geo model would be split into different parts when using Geckolib 4.9

# 1.5.3
- Fixed a case where knightlib would override one of the default vanilla atlas textures and could break custom unicode icons from other mods (such as Dungeon Difficulty)
- Fixed a case where Fabric would crash when launching a random S2C packet, caused by a wrong packet registration supplier

# 1.5.2
- Fixed a case where green essences would be dropped by hostiles even though no explicit mods were using them

# 1.5.1
- Fixed a case where the persistent sound engine generated desync first person sounds whose value decreased based on where you looked
- Added a baked model retrieval wrapper since the extra model registration query differs between loaders

# 1.5.0
- License changed from GPLv3 to LGPL
- Updated wiki
- The internal configuration system has been completely rewritten. In addition to specifying more information per se in the configuration entries, now KnightLib automatically creates a configuration screen/menu for each configuration file that a mod (that uses KnightLib) has in use
- The forge version no longer replicates its own configuration system, avoiding irrelevant alerts in the logs, among other issues
- Added a common event bus abstraction that automatically derives registration and execution calls to their loader-specific derivatives, with sticky system applicability (mainly for fabric)
- Added an automaton system (finite state machine) for handling complex entity logic.
- Added an experimental OBB (Oriented Bounding Box) system that allows assigning dynamic hitboxes to bones in geckolib entities
- The networking system has been generalized so that each mod represents its own communication channel instead of using knightlib to register and send its own packets, which led to untimely crashes and packets that never arrived
- Added utilities to work with post shaders (and accumulating multitarget post shaders) more uniformly
- Added utilities to manage the spawning of entities in specific biomes in a simpler and more centralized way
- Added utilities to manage entity loot tables in a simpler and more centralized way
- Added utilities to manage persistent sounds
- Added utilities to manage persistent entity data
- Added extra additional utilities, such as Math or EasingTypes
- Enhanced the registrar system and added various extra abstractions
- Completely rewritten the camera shaking system to make it more configurable and less limited to a simple randomized "vibration"
- Added some convenience S2C packets to facilitate the use of certain utilities
- Added a config option to prevent the filled grail from getting yeeted when using the empty grail in the great chalice, and to automatically add it to the player's inventory.
- Added a config option to allow entities to be added to a whitelist or blacklist, in order to avoid unnecessary essence drops on all entities.
- Potentially fixed issues with config file locks that caused the game to crash
- Refactored some of the internal package distribution
- Small and Big Essences now have a new item icon, made by joosh_7889
- The knightlib icon can now be seen in the ingame configuration menu
- Fixed a bug in forge where too much essence was dropped when an explosion occurred, such as when a creeper exploded. This happened because all blocks in the explosion were automatically taken into account, each of which also calculated the drop probability separately.
- Fixed a crash due to an illegal thread access that could randomly occur when generating camera shake
- Fixed a crash that occurred when rendering the starset ring in a JEI menu when the mod lazyyyy was present. This occurs due to an incompatibility with geckolib, not with knightlib, so now the ring causing the crash is not rendered if lazyyyy is in the modpack.
- Fixed icons texture breaking mipmaps (fix by pokesmells)
- Fixed a crash using the camera shake utility
- Fixed a crash when booting with the mod Immersive Engineering in the same pack
- Successfully added geckolib as a mandatory dependency
- Fixed non-capitalized item names
- Added a brand-new registrar system
- Updated license assets
- Now the content that's not used by any mod won't be obtainable ingame
- Fixed config composer creating multiple .bak files in the forge version
- Added a brand-new ARGB wrapper and extra utilities
- Added a brand-new networking API along with a custom tracking bossbar event
- Refactor internal package distribution
- Added ja_jp translation keys by elinka47
- Added ru_ru translation keys by Tefnya
- Added pt_br translation keys by Bea-CEO
- Added zh_cn translation keys by Junnaturefox
