package com.esoterra.spires.lizard;

import com.esoterra.spires.lizard.body.LevelTerrain;
import com.esoterra.spires.lizard.body.LizardBody;
import com.esoterra.spires.lizard.body.LizardRig;
import com.esoterra.spires.lizard.body.LizardSpec;
import com.esoterra.spires.lizard.body.Steps;
import com.esoterra.spires.lizard.body.TerrainPatch;
import com.esoterra.spires.lizard.climb.ClimbMoveControl;
import com.esoterra.spires.lizard.climb.ClimbNavigation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import javax.annotation.Nullable;

/**
 * The Sunback: a great six-legged lizard that lives in the ruined cities, kin to the Mossback of Esoterra: Depths' caves but larger and with nobody to fear.
 * By day it looks for a warm place, a roof or the head of a wall the sun falls on, and lies there; in between it walks the streets, and its feet carry it up
 * any wall as easily. In the rain and at night it rests where it is. It harms nobody. Struck, it runs, as often as not straight up the nearest tower.
 *
 * <p>The game moves only its box, which clings to one side of itself ({@link #surface}); its body, its spine laid over the stones, its six feet each on a
 * block of its own, is worked out by whoever sees it ({@link LizardBody}).
 */
public class Sunback extends PathfinderMob implements ClimbMoveControl.Climber {
    /** What it is about: walking or standing about; lying in the sun; sleeping; running from what hurt it. */
    public static final byte ROAM = 0, BASK = 1, SLEEP = 2, FLEE = 3;
    /** Its skins, one for each kind of land. */
    public static final int GREEN = 0, SAND = 1, RED = 2, PALE = 3;

    private static final EntityDataAccessor<Byte> SURFACE = SynchedEntityData.defineId(Sunback.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(Sunback.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> SKIN = SynchedEntityData.defineId(Sunback.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Vector3f> FORWARD = SynchedEntityData.defineId(Sunback.class, EntityDataSerializers.VECTOR3);

    /** How fast it goes, blocks a tick: at its ease, and running. */
    private static final double PACE = 0.115, RUN = 2.6;
    /** How far it roams from where it belongs, how far it looks for its next place, and how near somebody has to come to be looked at. */
    private static final int HOME = 48, AROUND = 22, CURIOUS = 17;
    /** Rounding an edge it touches nothing for a moment; farther or longer than that and it falls. */
    private static final double AIR_REACH = 1.8;
    private static final int AIR_GRACE = 12;

    @Nullable private BlockPos home;
    /** How long what it is doing goes on yet, and how long it stands before it goes anywhere again. */
    private int left, rest = 40;
    /** Whether it has gone anywhere since it lay last. */
    private boolean walked = true;
    private int airTicks;
    private double airDist;
    private Vec3 forward = new Vec3(0, 0, 1);

    public Sunback(EntityType<? extends Sunback> type, Level level) {
        super(type, level);
        moveControl = new ClimbMoveControl(this);
        setMaxUpStep(1.0F);
        xpReward = 3;
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 60).add(Attributes.MOVEMENT_SPEED, PACE).add(Attributes.FOLLOW_RANGE, 32).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected PathNavigation createNavigation(Level level) { return new ClimbNavigation(this, level); }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(SURFACE, (byte) Direction.DOWN.get3DDataValue());
        entityData.define(STATE, ROAM);
        entityData.define(SKIN, (byte) 0);
        entityData.define(FORWARD, new Vector3f(0, 0, 1));
    }

    public byte state() { return entityData.get(STATE); }

    public int skin() { return Mth.clamp(entityData.get(SKIN), 0, 3); }

    /** Lying flat on its belly. */
    public boolean lies() { return state() == BASK || state() == SLEEP; }

    /** The side of its box that it clings with, as the way to its rock; null while it touches none. */
    @Nullable
    public Direction surface() {
        byte s = entityData.get(SURFACE);
        return s < 0 ? null : Direction.from3DDataValue(s);
    }

    // ================================================================================================ where it comes from

    /** The skin it has in a land. */
    static int skin(Holder<Biome> b) {
        if (b.is(BiomeTags.IS_BADLANDS)) return RED;
        float t = b.value().getBaseTemperature();
        return t >= 1.2F && !b.value().hasPrecipitation() ? SAND : t < 0.3F ? PALE : GREEN;
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType why, @Nullable SpawnGroupData group, @Nullable CompoundTag tag) {
        entityData.set(SKIN, (byte) skin(level.getBiome(blockPosition())));
        home = blockPosition();
        setPersistenceRequired();
        return super.finalizeSpawn(level, difficulty, why, group, tag);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("Skin", entityData.get(SKIN));
        tag.putByte("State", state());
        tag.putInt("Left", left);
        tag.putByte("Surface", entityData.get(SURFACE));
        if (home != null) tag.put("Home", NbtUtils.writeBlockPos(home));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(SKIN, tag.getByte("Skin"));
        entityData.set(STATE, (byte) Mth.clamp(tag.getByte("State"), 0, 3));
        left = tag.getInt("Left");
        if (tag.contains("Surface")) entityData.set(SURFACE, tag.getByte("Surface"));
        if (tag.contains("Home")) home = NbtUtils.readBlockPos(tag.getCompound("Home"));
    }

    @Override
    public boolean removeWhenFarAway(double distance) { return false; }

    // ================================================================================================ how it clings (as Depths' Mossback does)

    @Override
    public boolean onFloor() { return surface() == Direction.DOWN; }

    @Override
    public boolean canSteer() { return hurtTime < 6; }

    @Override
    public boolean airborne() { return airDist > AIR_REACH || airTicks > AIR_GRACE; }

    @Override
    public boolean holdStill() {
        Direction d = surface();
        return d != null && d != Direction.DOWN;
    }

    /** It climbs in its own way; vines and ladders do not lift it. */
    @Override
    public boolean onClimbable() { return false; }

    /** Its head and its long tail reach well past its box. */
    @Override
    public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(6); }

    private Vec3 up() {
        Direction d = surface();
        return d == null ? new Vec3(0, 1, 0) : Vec3.atLowerCornerOf(d.getOpposite().getNormal());
    }

    private boolean touching(AABB b, Direction d) {
        double e = 0.08, m = 0.06;
        return !level().noCollision(this, switch (d) {
            case DOWN -> new AABB(b.minX + m, b.minY - e, b.minZ + m, b.maxX - m, b.minY, b.maxZ - m);
            case UP -> new AABB(b.minX + m, b.maxY, b.minZ + m, b.maxX - m, b.maxY + e, b.maxZ - m);
            // the sides reach almost to its foot and its back, so it keeps hold of a wall until it is over the edge
            case WEST -> new AABB(b.minX - e, b.minY + 0.02, b.minZ + m, b.minX, b.maxY - 0.02, b.maxZ - m);
            case EAST -> new AABB(b.maxX, b.minY + 0.02, b.minZ + m, b.maxX + e, b.maxY - 0.02, b.maxZ - m);
            case NORTH -> new AABB(b.minX + m, b.minY + 0.02, b.minZ - e, b.maxX - m, b.maxY - 0.02, b.minZ);
            case SOUTH -> new AABB(b.minX + m, b.minY + 0.02, b.maxZ, b.maxX - m, b.maxY - 0.02, b.maxZ + e);
        });
    }

    /** The floor when it touches one, else the wall or ceiling it was on, else any wall, else the ceiling. */
    private void updateSurface() {
        AABB box = getBoundingBox();
        Direction was = surface(), now = null;
        if (onGround() || touching(box, Direction.DOWN)) now = Direction.DOWN;
        else if (isInWater()) now = null;
        else if (was != null && was != Direction.DOWN && touching(box, was)) now = was;
        else {
            Vec3 m = getDeltaMovement();
            for (Direction d : Direction.Plane.HORIZONTAL) if (touching(box, d) && (now == null || m.dot(Vec3.atLowerCornerOf(d.getNormal())) > m.dot(Vec3.atLowerCornerOf(now.getNormal())))) now = d;
            if (now == null && touching(box, Direction.UP)) now = Direction.UP;
        }
        entityData.set(SURFACE, (byte) (now == null ? -1 : now.get3DDataValue()));
        if (now == null && !isInWater()) airTicks++;
        else {
            airTicks = 0;
            airDist = 0;
        }
        boolean off = now != null && now != Direction.DOWN;
        setNoGravity(off);
        if (off) resetFallDistance();
    }

    /** The way it points along its rock: the way it went last. */
    private void updateForward() {
        Vec3 up = up(), went = position().subtract(xo, yo, zo), along = went.subtract(up.scale(went.dot(up)));
        if (along.lengthSqr() > 1.0E-4) {
            Vec3 want = along.normalize();
            if (forward.dot(want) < -0.99) forward = forward.add(up.cross(forward).scale(0.3));
            forward = forward.lerp(want, 0.6);
        }
        Vec3 f = forward.subtract(up.scale(forward.dot(up)));
        forward = f.lengthSqr() > 1.0E-3 ? f.normalize() : Vec3.directionFromRotation(0, getYRot());
        Vector3f s = entityData.get(FORWARD);
        if (s.x * forward.x + s.y * forward.y + s.z * forward.z < 0.995) entityData.set(FORWARD, forward.toVector3f());
    }

    @Override
    public void travel(Vec3 input) {
        // pressed against its wall or ceiling it stays in touch with it
        Direction d = surface();
        if (d != null && d != Direction.DOWN && !level().isClientSide) setDeltaMovement(getDeltaMovement().add(Vec3.atLowerCornerOf(d.getNormal()).scale(0.04)));
        super.travel(input);
    }

    @Override
    public void calculateEntityAnimation(boolean includeHeight) { super.calculateEntityAnimation(true); }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }

    // ================================================================================================ its mind

    private void turn(byte state, int ticks) {
        entityData.set(STATE, state);
        left = ticks;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        updateSurface();
        if (home == null) home = blockPosition();
        boolean dark = level().isNight() || level().isThundering();
        if (left > 0) left--;
        switch (state()) {
            case FLEE -> {
                if (left <= 0 || getNavigation().isDone() && !flee()) {
                    turn(ROAM, 0);
                    rest = 60 + random.nextInt(100);
                }
            }
            case BASK, SLEEP -> {
                getNavigation().stop();
                boolean over = state() == SLEEP ? left <= 0 && !dark : left <= 0 || dark || level().isRainingAt(blockPosition());
                if (over || surface() == null || isInWater()) {
                    turn(ROAM, 0);
                    rest = 20 + random.nextInt(60);
                }
            }
            default -> {
                if (!getNavigation().isDone()) break;
                if (--rest <= 0) next(dark);
            }
        }
        // somebody close by is worth a look; a sleeper does not stir
        if (state() != SLEEP && state() != FLEE) {
            Player p = level().getNearestPlayer(this, CURIOUS);
            if (p != null && !p.isSpectator() && (tickCount / 80 + getId()) % 3 != 0) getLookControl().setLookAt(p, 6, 30);
        }
    }

    /** What to do now: lie down where it is, or go somewhere. */
    private void next(boolean dark) {
        rest = 40 + random.nextInt(120);
        boolean held = surface() != null && !isInWater() && !crowded(blockPosition());
        if (held && walked && dark && random.nextInt(3) > 0) {
            walked = false;
            turn(SLEEP, 1200 + random.nextInt(2400));
            return;
        }
        if (held && walked && !dark && !level().isRaining() && onFloor() && warm(blockPosition()) && random.nextInt(3) > 0) {
            walked = false;
            turn(BASK, 500 + random.nextInt(1800));
            return;
        }
        boolean strayed = home != null && !home.closerThan(blockPosition(), HOME);
        BlockPos to = strayed ? somewhere(home, 12, false) : dark || random.nextInt(4) == 0 ? somewhere(blockPosition(), 14, false) : somewhere(blockPosition(), AROUND, true);
        if (to != null && go(to, 1)) walked = true;
        else rest = 20;
    }

    private boolean go(BlockPos to, double speed) {
        Path p = getNavigation().createPath(to, 1);
        return p != null && getNavigation().moveTo(p, speed);
    }

    /** Whether another one is there already: they are long, and would lie across each other. */
    private boolean crowded(BlockPos at) { return !level().getEntitiesOfClass(Sunback.class, new AABB(at).inflate(8, 5, 8), o -> o != this).isEmpty(); }

    private boolean warm(BlockPos at) { return level().canSeeSky(at.above()) && level().getBrightness(net.minecraft.world.level.LightLayer.SKY, at) > 12; }

    /** A place round another where it can stand: with {@code high}, the warmest and highest of a few, a roof or a wall's head if there is one. */
    @Nullable
    private BlockPos somewhere(BlockPos from, int around, boolean high) {
        BlockPos best = null;
        double most = -1e9;
        for (int n = 0; n < (high ? 14 : 5); n++) {
            int x = from.getX() + random.nextInt(2 * around + 1) - around, z = from.getZ() + random.nextInt(2 * around + 1) - around;
            if (!level().hasChunk(x >> 4, z >> 4)) continue;
            int y = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (Math.abs(y - from.getY()) > (high ? 26 : 14)) continue;
            BlockPos at = new BlockPos(x, y, z);
            if (crowded(at) || !getNavigation().isStableDestination(at) || level().getFluidState(at.below()).is(FluidTags.WATER)) continue;
            double v = random.nextDouble() * 10 + (high ? 0.5 * (y - from.getY()) + (warm(at) ? 6 : 0) : 0) - 0.15 * Math.sqrt(from.distSqr(at));
            if (v > most) {
                most = v;
                best = at;
            }
        }
        return best;
    }

    /** Away from whoever it was, and up. */
    private boolean flee() {
        LivingEntity who = getLastHurtByMob();
        BlockPos best = null;
        double most = -1e9;
        for (int n = 0; n < 5; n++) {
            BlockPos at = somewhere(blockPosition(), 24, true);
            if (at == null) continue;
            double v = (who == null ? 0 : Math.sqrt(who.distanceToSqr(Vec3.atCenterOf(at)))) + 0.4 * (at.getY() - getY());
            if (v > most) {
                most = v;
                best = at;
            }
        }
        return best != null && go(best, RUN);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide && isAlive()) {
            turn(FLEE, 220 + random.nextInt(120));
            getNavigation().stop();
        }
        return hurt;
    }

    // ================================================================================================ its voice

    @Override
    public int getAmbientSoundInterval() { return 500; }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() { return state() == SLEEP ? null : Lizards.RUMBLES.get(); }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return Lizards.HURT.get(); }

    @Override
    protected SoundEvent getDeathSound() { return Lizards.DIES.get(); }

    @Override
    public float getVoicePitch() { return 0.84F + 0.14F * random.nextFloat(); }

    @Override
    protected float getSoundVolume() { return 0.8F; }

    /** Its feet are heard one by one, where each comes down ({@link #footfall}). */
    @Override
    protected void playStepSound(BlockPos at, BlockState block) {}

    // ================================================================================================ what one sees of it

    /** A body is kept while it was drawn this many ticks ago or somebody is near enough to hear its feet. */
    private static final int KEEP = 40;
    private static final double HEAR = 28;
    private static final double SIZE = LizardSpec.SIZE;

    @Nullable private LizardBody body;
    private LizardBody.Drive drive;
    private TerrainPatch rock;
    private LevelTerrain terrain;
    private final int[] bounds = new int[6];
    private int drawn = -1000, bodyAir;
    private boolean oriented, atStep, known;
    private Vec3 seenUp = new Vec3(0, 1, 0), seenForward = new Vec3(0, 0, 1), lead = new Vec3(0, 0, 1);
    private float low, lowO, yawn, yawnO;
    private int yawning = 200;

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) {
            if (airTicks > 0) airDist += position().distanceTo(new Vec3(xo, yo, zo));
            updateForward();
            return;
        }
        lowO = low;
        yawnO = yawn;
        if (!known) {
            known = true;
            if (lies()) low = lowO = 1;
        }
        if (!isDeadOrDying()) low = Mth.clamp(low + (lies() ? 0.05F : state() == FLEE ? -0.2F : -0.06F), 0, 1);
        // it opens its jaws now and then in the sun, slowly, as lizards do
        if (--yawning < -50) yawning = 700 + random.nextInt(1500);
        yawn += ((yawning < 0 && state() != FLEE && state() != SLEEP ? 0.55F : 0) - yawn) * 0.08F;
        orient();
        boolean near = level().getNearestPlayer(this, HEAR) != null;
        if (body != null && tickCount - drawn > KEEP && !near) body = null;
        else if (body != null || near) move();
    }

    /** Its belly to its rock and its head the way it goes, both eased. */
    private void orient() {
        Direction d = surface();
        atStep = atStep(d);
        boolean flat = d == Direction.DOWN || d == null || atStep;
        Vec3 up = flat ? new Vec3(0, 1, 0) : Vec3.atLowerCornerOf(d.getOpposite().getNormal()), want = flat ? Vec3.directionFromRotation(0, yBodyRot) : new Vec3(entityData.get(FORWARD));
        lead = flat ? Vec3.directionFromRotation(0, getYRot()) : want;
        if (!oriented) {
            oriented = true;
            seenUp = up;
            seenForward = want;
        }
        if (seenUp.dot(up) < -0.99) seenUp = seenUp.add(seenForward.cross(seenUp).scale(0.3));
        seenUp = seenUp.lerp(up, 0.3);
        seenUp = seenUp.lengthSqr() < 1.0E-4 ? up : seenUp.normalize();
        if (seenForward.dot(want) < -0.99) seenForward = seenForward.add(seenUp.cross(seenForward).scale(0.3));
        seenForward = seenForward.lerp(want, 0.25);
        Vec3 f = seenForward.subtract(seenUp.scale(seenForward.dot(seenUp)));
        if (f.lengthSqr() < 1.0E-4) {
            f = Vec3.directionFromRotation(0, yBodyRot);
            f = f.subtract(seenUp.scale(f.dot(seenUp)));
        }
        if (f.lengthSqr() < 1.0E-4) f = Math.abs(seenUp.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(0, 0, 1);
        seenForward = f.normalize();
    }

    /** Whether its box, off its floor, only takes a step, rather than hanging on a wall. */
    private boolean atStep(@Nullable Direction d) {
        if (d == Direction.DOWN || d == Direction.UP || isInWater() || d == null && yo - getY() > 0.35) return false;
        if (terrain == null) terrain = new LevelTerrain(level());
        int side = d == null ? Steps.NONE : d == Direction.WEST ? Steps.WEST : d == Direction.EAST ? Steps.EAST : d == Direction.NORTH ? Steps.NORTH : Steps.SOUTH;
        AABB b = getBoundingBox();
        return Steps.at(terrain, b.minX / SIZE, b.minY / SIZE, b.minZ / SIZE, b.maxX / SIZE, b.maxY / SIZE, b.maxZ / SIZE, side);
    }

    /** Its body to be drawn, laid out on the spot if it has none yet. */
    public LizardBody body() {
        drawn = tickCount;
        if (body == null) {
            if (!oriented) orient();
            move();
        }
        return body;
    }

    private void move() {
        if (drive == null) {
            drive = new LizardBody.Drive();
            rock = new TerrainPatch();
            if (terrain == null) terrain = new LevelTerrain(level());
        }
        if (body == null) {
            body = new LizardBody(LizardRig.shared().spec);
            body.setFootfalls(this::footfall);
        }
        LizardBody.Drive in = drive;
        in.x = getX() / SIZE;
        in.y = (getY() + getBbHeight() / 2) / SIZE;
        in.z = getZ() / SIZE;
        in.halfWidth = getBbWidth() / 2 / SIZE;
        in.halfHeight = getBbHeight() / 2 / SIZE;
        in.up.set(seenUp.x, seenUp.y, seenUp.z);
        in.forward.set(seenForward.x, seenForward.y, seenForward.z);
        in.lead.set(lead.x, lead.y, lead.z);
        bodyAir = surface() == null && !atStep ? bodyAir + 1 : 0;
        in.mode = isDeadOrDying() ? LizardBody.Mode.DEAD : isInWater() && (surface() == null || getFluidHeight(FluidTags.WATER) > getFluidJumpThreshold()) ? LizardBody.Mode.WATER
                : bodyAir > 6 ? LizardBody.Mode.AIR : LizardBody.Mode.GROUND;
        in.crouch = low;
        in.hurry = state() == FLEE;
        in.step = atStep && in.mode == LizardBody.Mode.GROUND;
        body.bounds(in, bounds);
        rock.build(terrain, bounds[0], bounds[1], bounds[2], bounds[3], bounds[4], bounds[5]);
        body.tick(rock, in);
    }

    /** A foot comes down: the stone, or whatever lies there, says so. */
    private void footfall(LizardBody.Foot foot, boolean trotting, double speed) {
        if (isSilent()) return;
        double x = foot.at.x * SIZE, y = foot.at.y * SIZE, z = foot.at.z * SIZE;
        BlockState on = level().getBlockState(BlockPos.containing(x - foot.nrm.x * 0.2, y - foot.nrm.y * 0.2, z - foot.nrm.z * 0.2));
        if (!on.isAir()) level().playLocalSound(x, y, z, on.getSoundType().getStepSound(), getSoundSource(), trotting ? 0.3F : 0.18F, 0.5F + 0.12F * random.nextFloat(), false);
    }

    public float low(float pt) { return Mth.lerp(pt, lowO, low); }

    public float yawn(float pt) { return Mth.lerp(pt, yawnO, yawn); }

    @Override
    protected void doPush(Entity other) { if (!lies()) super.doPush(other); }
}
