"""Breaks the mod on purpose, to see that the tests notice it. Only for a copy of the project:
python3 tools/break.py A               changes src/main (A, B or C, each has several breaks in different places)
./gradlew runGameTestServer > broken.log
python3 tools/break.py A broken.log    fails if one of the tests that belong to these breaks was still green"""
import re
import sys

EXPECTED = {
    "A": "natural_groups normal_monster limits own_pigmen_despawn spawn_data_files spawn_data_format spawners_installed refused_target "
         "hit_zombie_does_not_anger_pigmen late_call_of_zombie portal_spawns game_spawn_lists pigman_spawn_data babies_and_jockeys",
    "B": "natural_groups own_pigmen_despawn reinforcement normal_monster limits spawner_tick spawn_data_files spawners_installed",
    "C": "natural_groups own_pigmen_despawn anger_is_saved limits spawner_tick spawn_data_files",
}
base = "src/main/java/io/github/ijdmloveri/classicpigman/"
k = sys.argv[1]
if len(sys.argv) > 2:
    log = open(sys.argv[2], encoding="utf-8", errors="replace").read()
    failed = dict(re.findall(r"classicpigman:(\w+) failed at [^!]*! (.*)", log))
    for name, why in failed.items():
        print(f"red: {name}: {why[:200]}")
    green = [name for name in EXPECTED[k].split() if name not in failed]
    print("still green, although their code is broken:", green or "none")
    print("red, although not expected:", [name for name in failed if name not in EXPECTED[k].split()] or "none")
    sys.exit(1 if green else 0)


def r(f, a, b):
    path = f if f.startswith("src") else base + f
    text = open(path, encoding="utf-8").read()
    assert text.count(a) == 1, (f, a)
    open(path, "w", encoding="utf-8", newline="\n").write(text.replace(a, b))


if k == 'A':
    r('PigmanSpawner.java','                && SpawnPlacements.checkSpawnRules(type, level, EntitySpawnReason.NATURAL, pos, level.getRandom())\n','')
    r('ZombiePigman.java','return this.usesOwnLimit && !this.checkingDespawn || super.requiresCustomPersistence();','return super.requiresCustomPersistence();')
    r('PigmanSpawnData.java','            file.remove.forEach(id -> resolve(lookup, registry, id).forEach(result::remove));\n','')
    r('PigmanSpawns.java','Codec.intRange(1, 4)','Codec.intRange(1, 5)')
    r('ClassicPigman.java','if (spawners.stream().noneMatch(PigmanSpawner.class::isInstance)) {','if (true) {')
    r('ZombiePigman.java','if (accepted != null && accepted != before) {\n            this.becomeAngryAt(accepted);','if (true) {\n            this.becomeAngryAt(target);')
    r('ZombiePigman.java','} else if (!this.isCallOfZombie(target)) {','} else {')
    r('PortalPigmanSpawner.java','if (!level.anyPlayerCloseEnoughForSpawning(chunk.getPos())) {','if (false) {')
    r('ClassicPigman.java','        ServerLevelEvents.LOAD.register','        net.fabricmc.fabric.api.biome.v1.BiomeModifications.addSpawn(net.fabricmc.fabric.api.biome.v1.BiomeSelectors.foundInTheNether(), MobCategory.MONSTER, ZOMBIE_PIGMAN, 1, 1, 1);\n        ServerLevelEvents.LOAD.register')
    r('src/main/resources/data/classicpigman/data_maps/worldgen/structure/zombie_pigman_spawns.json','"limit": 10','"limit": 11')
    r('ZombiePigman.java','    @Override\n    protected boolean convertsInWater() {','''    @Override
    public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(net.minecraft.world.level.ServerLevelAccessor level, DifficultyInstance difficulty,
            EntitySpawnReason reason, net.minecraft.world.entity.@Nullable SpawnGroupData data) {
        return super.finalizeSpawn(level, difficulty, reason, null);
    }

    @Override
    protected boolean convertsInWater() {''')
if k == 'B':
    r('PigmanSpawner.java','if (!NaturalSpawner.isValidPositionForMob(level, pigman, distance)) {','if (false) {')
    r('ZombiePigman.java','        this.checkingDespawn = true;\n','')
    r('ZombiePigman.java','    private boolean usesOwnLimit;\n','    private boolean usesOwnLimit = true;\n')
    r('PigmanSpawner.java','if (!spawnEnemies || level.getDifficulty() == Difficulty.PEACEFUL || highestLimit','if (highestLimit')
    r('PigmanSpawnData.java','                result.clear();\n','')
    r('ClassicPigman.java','            spawners.add(new PortalPigmanSpawner());\n','')
if k == 'C':
    r('PigmanSpawner.java','if (level.getEntity(pigman.getUUID()) != pigman) {','if (false) {')
    r('ZombiePigman.java','input.getBooleanOr("UsesOwnLimit", false)','false')
    r('ZombiePigman.java','return this.usesOwnLimit && !this.isPersistenceRequired() && !super.requiresCustomPersistence();','return this.usesOwnLimit;')
    r('PigmanSpawnData.java','keys.forEach(key -> result.put(key, spawns));','keys.forEach(key -> result.putIfAbsent(key, spawns));')
    r('PigmanSpawner.java','level.getRandom().nextFloat() < spawns.chance()','level.getRandom().nextFloat() < 1.0F')
    r('PigmanSpawnData.java','if (entry.getValue() instanceof JsonObject value && value.has(CONDITIONS)) {','if (false) {')
