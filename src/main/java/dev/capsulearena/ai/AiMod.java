package dev.capsulearena.ai;

import dev.capsulearena.api.CombatModes;
import dev.capsulearena.api.PracticeMatch;
import net.neoforged.fml.common.Mod;

@Mod("capsulearena_ai")
public final class AiMod {
    public AiMod() {
        CombatModes.register(PracticeMatch.ID,SourceAiMatchController::new,PracticeCommands::busy);
        var events=net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
        events.addListener(PracticeCommands::commands);
        events.addListener(PracticeCommands::tick);
        events.addListener(PracticeCommands::unload);
        events.addListener(PracticeCommands::logout);
    }
}
