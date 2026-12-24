package io.github.ijdmloveri.classicpigman;

import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.ZombieAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * The neutral Nether zombie from before 1.16. It leaves players alone until one of them hits a pigman, then
 * every pigman nearby gets angry, and an angry pigman attacks any player it sees.
 *
 * <p>It is its own class on purpose: a hit on a pigman does not anger zombified piglins, and the other way
 * round. It also does not use the game's NeutralMob: that is the 1.16 anger, with only one target and with
 * the forgiveDeadPlayers and universalAnger rules. docs/old-pigman-comparison.md lists the details.
 */
public class ZombiePigman extends Zombie {
    private static final Identifier ANGRY_SPEED_ID = ClassicPigman.id("angry");
    private static final AttributeModifier ANGRY_SPEED =
            new AttributeModifier(ANGRY_SPEED_ID, 0.05, AttributeModifier.Operation.ADD_VALUE);
    private static final TargetingConditions REVENGE =
            TargetingConditions.forCombat().ignoreLineOfSight().ignoreInvisibilityTesting();
    private static final double CALL_RANGE_Y = 10.0;
    /** The follow range of a zombie is 35, and up to 2.5 times that with its random bonus. */
    private static final double ZOMBIE_CALL_RANGE = 88.0;

    /** Counts down only while the mob is loaded, like the old "Anger" tag. The tests read it. */
    int angerTicks;
    private int angrySoundIn;
    private @Nullable UUID angryAt;
    private boolean usesOwnLimit;
    private boolean checkingDespawn;

    public ZombiePigman(EntityType<? extends ZombiePigman> type, Level level) {
        super(type, level);
        this.setPathfindingMalus(PathType.LAVA, 8.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Zombie.createAttributes()
                .add(Attributes.SPAWN_REINFORCEMENTS_CHANCE, 0.0)
                .add(Attributes.MOVEMENT_SPEED, 0.23)
                .add(Attributes.ATTACK_DAMAGE, 5.0);
    }

    public static boolean checkSpawnRules(EntityType<? extends ZombiePigman> type, LevelAccessor level,
            EntitySpawnReason reason, BlockPos pos, RandomSource random) {
        return level.getDifficulty() != Difficulty.PEACEFUL;
    }

    @Override
    protected void addBehaviourGoals() {
        this.goalSelector.addGoal(2, new ZombieAttackGoal(this, 1.0, false));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.targetSelector.addGoal(1, new RevengeGoal(this));
        this.targetSelector.addGoal(2, new AttackPlayersWhileAngryGoal(this));
    }

    /** For pigmen from this mod's own spawners, which come on top of the game's monsters. */
    void setUsesOwnLimit() {
        this.usesOwnLimit = true;
    }

    boolean usesOwnLimit() {
        return this.usesOwnLimit;
    }

    /**
     * The game asks this in two places. When it counts mobs for its limits it leaves out those that answer yes, as it
     * does with endermen that hold a block. When it lets mobs despawn, those stay, but the pigmen must not. All other
     * pigmen, from eggs, spawners, other mods or spawn lists in data packs, count as the monsters they are.
     */
    @Override
    public boolean requiresCustomPersistence() {
        return this.usesOwnLimit && !this.checkingDespawn || super.requiresCustomPersistence();
    }

    @Override
    public void checkDespawn() {
        this.checkingDespawn = true;
        try {
            super.checkDespawn();
        } finally {
            this.checkingDespawn = false;
        }
    }

    /** Like the game's own count: mobs that never despawn, with a name tag, on a leash or riding, do not fill a limit. */
    boolean fillsOwnLimit() {
        return this.usesOwnLimit && !this.isPersistenceRequired() && !super.requiresCustomPersistence();
    }

    public boolean isAngry() {
        return this.angerTicks > 0;
    }

    private void becomeAngryAt(LivingEntity attacker) {
        this.angerTicks = randomAngerTicks();
        this.angrySoundIn = this.random.nextInt(40);
        this.setLastHurtByMob(attacker);
    }

    /** 20 to 39.95 seconds. */
    private int randomAngerTicks() {
        return 400 + this.random.nextInt(400);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.getEntity() instanceof Player player && !player.isCreative()
                && !this.isInvulnerableTo(level, source) && this.hasLineOfSight(player)) {
            this.becomeAngryAt(player);
        }
        return super.hurtServer(level, source, damage);
    }

    @Override
    public void setLastHurtByMob(@Nullable LivingEntity attacker) {
        super.setLastHurtByMob(attacker);
        if (attacker != null) {
            this.angryAt = attacker.getUUID();
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        AttributeInstance speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (this.isAngry()) {
            if (!this.isBaby() && !speed.hasModifier(ANGRY_SPEED_ID)) {
                speed.addTransientModifier(ANGRY_SPEED);
            }
            if (--this.angerTicks == 0) {
                this.stayAngryIfEnemyInSight();
            }
        } else {
            speed.removeModifier(ANGRY_SPEED_ID);
        }

        if (this.angrySoundIn > 0 && --this.angrySoundIn == 0) {
            float pitch = (this.random.nextFloat() - this.random.nextFloat()) * 0.2F + 1.0F;
            this.playSound(SoundEvents.ZOMBIFIED_PIGLIN_ANGRY, this.getSoundVolume() * 2.0F, pitch * 1.8F);
        }

        // The game forgets an attacker after 5 seconds. An angry pigman remembers the player again, which also
        // calls the pigmen around it again and counts its death as a kill by that player.
        if (this.isAngry() && this.angryAt != null && this.getLastHurtByMob() == null
                && level.getPlayerByUUID(this.angryAt) instanceof Player player) {
            this.setLastHurtByMob(player);
            this.setLastHurtByPlayer(player, Math.max(PLAYER_HURT_EXPERIENCE_TIME, this.tickCount));
        }
        super.customServerAiStep(level);
    }

    private void stayAngryIfEnemyInSight() {
        LivingEntity enemy = this.getLastHurtByMob() != null ? this.getLastHurtByMob() : this.getTarget();
        if (enemy == null) {
            return;
        }
        if (this.hasLineOfSight(enemy)) {
            this.angerTicks = this.randomAngerTicks();
        } else {
            this.setLastHurtByMob(null);
            this.setTarget(null);
        }
    }

    /**
     * A target from elsewhere, from another mod or for a pigman called in as reinforcement, also makes it angry.
     * Otherwise nothing would ever end the hunt.
     */
    @Override
    public void setTarget(@Nullable LivingEntity target) {
        boolean fromElsewhere = target != null && !this.isAngry() && target != this.getTarget()
                && target != this.getLastHurtByMob() && this.canAttack(target);
        if (!fromElsewhere) {
            super.setTarget(target);
        } else if (!this.isCallOfZombie(target)) {
            this.hunt(target);
        }
    }

    /** Takes the target and gets angry at it. Another mod can refuse or change the target, then that counts. */
    private void hunt(LivingEntity target) {
        LivingEntity before = this.getTarget();
        super.setTarget(target);
        LivingEntity accepted = this.getTarget();
        if (accepted != null && accepted != before) {
            this.becomeAngryAt(accepted);
        }
    }

    /**
     * A hit zombie gives its attacker as a target to every kind of zombie around it except zombified piglins. The
     * old pigman was that exception. The caller cannot be asked, so this looks for a zombie that has just gone for
     * its attacker, which it does before it calls. It only runs when a calm pigman is given a new target.
     */
    private boolean isCallOfZombie(LivingEntity attacker) {
        AABB area = this.getBoundingBox().inflate(ZOMBIE_CALL_RANGE, CALL_RANGE_Y + 2.0, ZOMBIE_CALL_RANGE);
        // the game calls mobs of the caller's own class and its subclasses, which leaves out husks and the like
        return !this.level().getEntitiesOfClass(Zombie.class, area, zombie -> !(zombie instanceof ZombiePigman)
                && zombie.getClass().isInstance(this) && zombie.getLastHurtByMob() == attacker && zombie.getTarget() == attacker).isEmpty();
    }

    @Override
    protected boolean convertsInWater() {
        return false;
    }

    @Override
    public boolean checkSpawnObstruction(LevelReader level) {
        return level.isUnobstructed(this) && !level.containsAnyLiquid(this.getBoundingBox());
    }

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SWORD));
    }

    @Override
    protected void randomizeReinforcementsChance() {
        this.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE).setBaseValue(0.0);
    }

    @Override
    public boolean isPreventingPlayerRest(ServerLevel level, Player player) {
        return this.isAngry();
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.ZOMBIFIED_PIGLIN_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ZOMBIFIED_PIGLIN_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ZOMBIFIED_PIGLIN_DEATH;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putShort("Anger", (short) this.angerTicks);
        output.storeNullable("HurtBy", UUIDUtil.CODEC, this.angryAt);
        output.putBoolean("UsesOwnLimit", this.usesOwnLimit);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.angerTicks = input.getShortOr("Anger", (short) 0);
        this.angryAt = input.read("HurtBy", UUIDUtil.CODEC).orElse(null);
        this.usesOwnLimit = input.getBooleanOr("UsesOwnLimit", false);
    }

    /** Attacks whoever hit this pigman and makes the pigmen around it angry at the attacker too. */
    private static final class RevengeGoal extends TargetGoal {
        private final ZombiePigman pigman;
        private int answeredHit = -1;

        RevengeGoal(ZombiePigman pigman) {
            super(pigman, true);
            this.pigman = pigman;
            this.setFlags(EnumSet.of(Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            return this.pigman.getLastHurtByMobTimestamp() != this.answeredHit
                    && this.canAttack(this.pigman.getLastHurtByMob(), REVENGE);
        }

        @Override
        public void start() {
            LivingEntity attacker = this.pigman.getLastHurtByMob();
            this.answeredHit = this.pigman.getLastHurtByMobTimestamp();
            this.pigman.setTarget(attacker);
            this.targetMob = attacker;
            this.unseenMemoryTicks = 300;
            if (this.pigman.getSensing().hasLineOfSight(attacker)) {
                this.callOthers(attacker);
            }
            super.start();
        }

        /** Without the first check the goal would bring back the target after the pigman has calmed down. */
        @Override
        public boolean canContinueToUse() {
            return this.pigman.getTarget() != null && super.canContinueToUse();
        }

        private void callOthers(LivingEntity attacker) {
            double range = this.getFollowDistance();
            AABB area = AABB.unitCubeFromLowerCorner(this.pigman.position()).inflate(range, CALL_RANGE_Y, range);
            for (ZombiePigman other : this.pigman.level().getEntitiesOfClass(ZombiePigman.class, area, EntitySelector.NO_SPECTATORS)) {
                if (other != this.pigman && other.getTarget() == null && !other.isAlliedTo(attacker)) {
                    other.hunt(attacker);
                }
            }
        }
    }

    /** Any player in sight, not only the one who hit. */
    private static final class AttackPlayersWhileAngryGoal extends NearestAttackableTargetGoal<Player> {
        private final ZombiePigman pigman;

        AttackPlayersWhileAngryGoal(ZombiePigman pigman) {
            super(pigman, Player.class, true);
            this.pigman = pigman;
        }

        @Override
        public boolean canUse() {
            return this.pigman.isAngry() && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return this.pigman.getTarget() != null && super.canContinueToUse();
        }
    }
}
