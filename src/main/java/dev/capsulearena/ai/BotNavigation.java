package dev.capsulearena.ai;

import dev.capsulearena.battle.*;

import dev.capsulearena.entity.UnitEntity;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.Vec3;

/** Uses Minecraft's map collision and path search, while the combat movement FSM owns travel. */
final class BotNavigation {
    static final double DIRECT_SWEEP_LIMIT = TerrainTraversal.DIRECT_SWEEP_LIMIT;
    private final boolean loadedTerrainOnly;
    private Path path;
    private SpacePathSearch airPath;
    private Vec3 destination;
    private long replanAt;
    private int searches;

    BotNavigation() { this(false); }
    BotNavigation(boolean loadedTerrainOnly) { this.loadedTerrainOnly=loadedTerrainOnly; }

    Vec3 waypoint(UnitEntity actor, Vec3 goal, long now, int repathMs) {
        return waypoint(actor,goal,now,repathMs,false);
    }

    Vec3 completeWaypoint(UnitEntity actor, Vec3 goal, long now, int repathMs) {
        return waypoint(actor,goal,now,repathMs,true);
    }

    private Vec3 waypoint(UnitEntity actor, Vec3 goal, long now, int repathMs,boolean requireComplete) {
        var space=actor.sourceMapSpace();
        if (space==null) return groundWaypoint(actor,goal,now,repathMs,requireComplete);
        if (!space.insidePlay(actor.position()) || !space.insidePlay(goal)) {
            airPath=null;
            return null;
        }
        if (actor.onGround()) {
            var supported=groundWaypoint(actor,goal,now,repathMs,true);
            if (supported!=null && space.insidePlay(supported)) {
                airPath=null;
                return supported;
            }
        }
        Vec3 origin=actor.position();
        Vec3 planarGoal=new Vec3(goal.x,origin.y,goal.z);
        if (origin.distanceTo(planarGoal)<=space.stepCell()*4 && space.clearAirEdge(actor,origin,planarGoal)) {
            airPath=null;
            return planarGoal;
        }
        if (airPath==null || !airPath.targets(goal)) airPath=new SpacePathSearch(space,origin,planarGoal);
        Vec3 next=airPath.next(actor);
        boolean planning=airPath.pending();
        if (next==null && !planning) airPath=null;
        return requireComplete && planning ? null : next;
    }

    private Vec3 groundWaypoint(UnitEntity actor, Vec3 goal, long now, int repathMs, boolean requireComplete) {
        if (safeStep(actor, goal,DIRECT_SWEEP_LIMIT,loadedTerrainOnly)) {
            path = null;
            return goal;
        }
        // A navigation search can stop at its local follow radius. For a distant objective,
        // use an observed supported step toward it before attempting an obstacle detour.
        var from = actor.position();
        var offset = goal.subtract(from);
        double distance = offset.horizontalDistance();
        if (!requireComplete && actor.onGround() && Math.abs(offset.y) <= .6
                && distance > Math.max(DIRECT_SWEEP_LIMIT, actor.getAttributeValue(Attributes.FOLLOW_RANGE))) {
            var next = from.add(offset.scale(DIRECT_SWEEP_LIMIT / distance));
            if (TerrainTraversal.safeStep(actor, from, next, DIRECT_SWEEP_LIMIT + 1e-7, true, true)) return next;
        }
        if (destination == null || destination.distanceToSqr(goal) > 4 || now >= replanAt) {
            destination = goal;
            replanAt = now + repathMs;
            searches++;
            path = actor.getNavigation().createPath(BlockPos.containing(goal), 0);
        }
        if (path == null || requireComplete && !path.canReach()) return null;
        while (!path.isDone() && path.getNextEntityPos(actor).subtract(actor.position()).horizontalDistanceSqr() < .5)
            path.advance();
        if (path.isDone()) return null;
        var next = path.getNextEntityPos(actor);
        return actor.blocksSourceMapHazard(actor.position(), next) ? null : next;
    }

    /** Bounded short sweep. Every sample needs collision-free volume, world bounds and support. */
    static boolean safeStep(UnitEntity actor, Vec3 destination) {
        return safeStep(actor,destination,DIRECT_SWEEP_LIMIT,false);
    }

    static boolean safeStep(UnitEntity actor, Vec3 destination,double maximumSpan) {
        return safeStep(actor,destination,maximumSpan,true);
    }

    private static boolean safeStep(UnitEntity actor, Vec3 destination,double maximumSpan,boolean loadedTerrainOnly) {
        var space=actor.sourceMapSpace();
        var from=actor.position();
        if (space!=null) {
            if (!space.insidePlay(from) || !space.insidePlay(destination)) return false;
            if (!actor.onGround())
                return from.distanceTo(destination)<=maximumSpan && space.clearAirEdge(actor,from,destination);
        }
        return TerrainTraversal.safeStep(actor, from, destination, maximumSpan, loadedTerrainOnly, actor.onGround());
    }

    int searches() { return searches; }
    boolean routePlanning() { return airPath!=null && airPath.pending(); }

    void clear() { path = null; airPath = null; destination = null; replanAt = 0; }
}
