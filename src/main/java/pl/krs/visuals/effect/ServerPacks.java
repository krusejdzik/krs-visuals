package pl.krs.visuals.effect;

import net.minecraft.client.network.ServerInfo.ResourcePackPolicy;
import net.minecraft.resource.ResourcePackProfile;
import net.minecraft.resource.ResourcePackSource;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.BoolSetting;

import java.util.ArrayList;
import java.util.List;

/**
 * Leaves out the resource packs of servers. For an optional pack it only gives the game the answer "Disabled" that every server has in its own settings,
 * so the server is told the truth: the pack was declined. A pack the server insists on is downloaded and loaded as always, and the server is told so,
 * but it lies under the textures of the game and of the player. What the server added itself (its own items and signs) still shows.
 */
public class ServerPacks extends Module {
    private final BoolSetting own = add(new BoolSetting("Own textures with required packs", true));
    private boolean below;

    public ServerPacks() { super("ServerPacks", "Skip server textures. A pack the server requires is loaded, but your textures stay on top.", Category.SCREEN); }

    public static ResourcePackPolicy policy(ResourcePackPolicy chosen) {
        return chosen == ResourcePackPolicy.PROMPT && ModuleManager.get(ServerPacks.class) instanceof ServerPacks m && m.isEnabled() ? ResourcePackPolicy.DISABLED : chosen;
    }

    /** The packs from the lowest to the highest. */
    public static List<ResourcePackProfile> order(List<ResourcePackProfile> enabled) {
        if (!(ModuleManager.get(ServerPacks.class) instanceof ServerPacks m)) return enabled;
        m.below = m.isEnabled() && m.own.isOn();
        if (!m.below || enabled.stream().noneMatch(ServerPacks::fromServer)) return enabled;
        List<ResourcePackProfile> list = new ArrayList<>(enabled.stream().filter(ServerPacks::fromServer).toList());
        enabled.stream().filter(p -> !fromServer(p)).forEach(list::add);
        return list;
    }

    private static boolean fromServer(ResourcePackProfile p) { return p.getSource() == ResourcePackSource.SERVER; }

    /** Switched while a pack of the server is on: the textures have to be read again. */
    @Override
    public void onTick() { again(); }

    @Override
    protected void onDisable() { again(); }

    private void again() {
        if (below == (isEnabled() && own.isOn())) return;
        below = !below;
        if (mc.world != null && mc.getOverlay() == null && mc.getResourcePackManager().getEnabledProfiles().stream().anyMatch(ServerPacks::fromServer)) mc.reloadResources();
    }
}
