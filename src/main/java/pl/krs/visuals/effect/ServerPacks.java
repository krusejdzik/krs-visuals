package pl.krs.visuals.effect;

import net.minecraft.client.network.ServerInfo.ResourcePackPolicy;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;

/**
 * Leaves out the resource packs of servers. It only gives the game the answer "Disabled" that every server has in its own settings, so the server is
 * told the truth: the pack was declined. A pack the server insists on still brings up the game's question, and an own choice for a server comes first.
 */
public class ServerPacks extends Module {
    public ServerPacks() { super("ServerPacks", "Skip server resource packs without being asked. If a server requires its pack, the game still asks.", Category.SCREEN); }

    public static ResourcePackPolicy policy(ResourcePackPolicy chosen) {
        return chosen == ResourcePackPolicy.PROMPT && ModuleManager.get(ServerPacks.class) instanceof ServerPacks m && m.isEnabled() ? ResourcePackPolicy.DISABLED : chosen;
    }
}
