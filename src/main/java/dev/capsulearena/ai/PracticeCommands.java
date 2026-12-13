package dev.capsulearena.ai;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import dev.capsulearena.api.CombatModes;
import dev.capsulearena.api.PracticeMatch;
import dev.capsulearena.battle.SourceBattleSession;
import dev.capsulearena.battle.SourceRoomUnitBanks;
import dev.capsulearena.entity.UnitEntity;
import dev.capsulearena.hud.SourceUnitCatalog;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Minimal world entry point for installations without a room browser. */
final class PracticeCommands {
    private record Drill(ServerPlayer player,ServerLevel level,PracticeMatch match,UnitEntity suit,
                         Vec3 position,float yaw,float pitch) {}
    private static final Map<ServerPlayer,Drill> active=new IdentityHashMap<>();
    private PracticeCommands() {}
    static boolean busy(ServerPlayer p) {return active.containsKey(p);}
    static void commands(RegisterCommandsEvent event) {
        var enemy=Commands.argument("opponent",IntegerArgumentType.integer(1))
                .suggests((c,b)->SharedSuggestionProvider.suggest(units(),b))
                .executes(c->start(c.getSource().getPlayerOrException(),IntegerArgumentType.getInteger(c,"pilot"),
                        IntegerArgumentType.getInteger(c,"opponent"),1));
        for(String key:AiPolicyRegistry.DIFFICULTIES)enemy.then(Commands.literal(key)
                .executes(c->start(c.getSource().getPlayerOrException(),IntegerArgumentType.getInteger(c,"pilot"),
                        IntegerArgumentType.getInteger(c,"opponent"),AiPolicyRegistry.DIFFICULTIES.indexOf(key))));
        event.getDispatcher().register(Commands.literal("capsuleai")
                .then(Commands.literal("start").then(Commands.argument("pilot",IntegerArgumentType.integer(1))
                        .suggests((c,b)->SharedSuggestionProvider.suggest(units(),b)).then(enemy)))
                .then(Commands.literal("stop").executes(c->stop(c.getSource().getPlayerOrException(),true))));
    }
    private static List<String> units() {
        return SourceUnitCatalog.bundled().entries().stream().filter(SourceUnitCatalog.Entry::catalogEnabled)
                .map(e->Integer.toString(e.unitId())).toList();
    }
    private static int refuse(ServerPlayer p,String code) {
        p.sendSystemMessage(Component.translatable("capsulearena_ai."+code));return 0;
    }
    private static int start(ServerPlayer p,int id,int opponent,int difficulty) {
        if(!p.isCreative() || !p.isAlive() || p.isPassenger() || CombatModes.occupied(p))return refuse(p,"busy");
        var allowed=units();
        if(!allowed.contains(""+id)||!allowed.contains(""+opponent))return refuse(p,"unit");
        var level=p.serverLevel();var position=p.position();
        var match=PracticeMatch.create(level,180,2);
        try {
            match.configureDifficulty(difficulty);
            var suit=match.spawn(p.getUUID(),1,""+id,SourceRoomUnitBanks.forms(id,11),position,p.getYRot());
            if(suit==null || !level.getWorldBorder().isWithinBounds(suit.getBoundingBox())
                    || !level.noCollision(suit,suit.getBoundingBox()))
                return refuse(p,"space");
            suit.setNoAi(true);
            double gap=Math.max(12,suit.getBbWidth()*4);
            var forward=Vec3.directionFromRotation(0,p.getYRot());
            var anchor=position.add(forward.scale(gap));
            int selected=match.selectPracticeBotUnit(opponent,level.random);
            var bot=match.spawnPracticeBot(UUID.randomUUID(),2,""+selected,SourceRoomUnitBanks.forms(selected,11),
                    anchor,p.getYRot()+180);
            if(bot==null || !level.getWorldBorder().isWithinBounds(bot.getBoundingBox())
                    || !level.noCollision(bot,bot.getBoundingBox())
                    || level.noCollision(bot,bot.getBoundingBox().move(0,-.1,0)))return refuse(p,"space");
            var drill=new Drill(p,level,match,suit,position,p.getYRot(),p.getXRot());
            if(!p.startRiding(suit,true) || !match.start())return refuse(p,"space");
            active.put(p,drill);
            p.sendSystemMessage(Component.translatable("capsulearena_ai.started"));
            return 1;
        } catch(RuntimeException failure){
            dev.capsulearena.CapsuleArena.LOGGER.warn("Unable to start practice",failure);
            return refuse(p,"failed");
        } finally {
            if(!active.containsKey(p))match.close();
        }
    }
    private static int stop(ServerPlayer p,boolean restore) {
        var entry=active.remove(p);if(entry==null)return 0;
        entry.match.close();
        if(restore && p.serverLevel()==entry.level && p.isAlive() && !p.isPassenger()){
            var pos=entry.position;
            p.teleportTo(entry.level,pos.x,pos.y,pos.z,Set.of(),entry.yaw,entry.pitch);
        }
        return 1;
    }
    static void tick(LevelTickEvent.Post event) {
        if(!(event.getLevel() instanceof ServerLevel level) || active.isEmpty())return;
        for(var entry:List.copyOf(active.values()))if(entry.level==level){
            var p=entry.player;
            if(entry.match.session().phase()!=SourceBattleSession.Phase.RUNNING || !p.isAlive() ||
                    !p.isCreative() || p.getVehicle()!=entry.suit || p.serverLevel()!=level)stop(p,true);
        }
    }
    static void unload(LevelEvent.Unload event) {
        if(event.getLevel() instanceof ServerLevel level)
            for(var entry:List.copyOf(active.values()))if(entry.level==level)stop(entry.player,false);
    }
    static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if(event.getEntity() instanceof ServerPlayer p)stop(p,true);
    }
}
