package pl.krs.visuals.effect;

import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.AssetInfo;
import pl.krs.visuals.gui.SettingsScreen;
import pl.krs.visuals.gui.SkinScreen;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.ActionSetting;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.TextSetting;

import java.util.HashMap;
import java.util.Map;

/** A skin from a file on your own player, and on friends whose skins you have. Only the picture on this computer changes. */
public class CustomSkin extends Module {
    private final ActionSetting open = add(new ActionSetting("Your skin", "Choose", () -> mc.setScreen(new SkinScreen(new SettingsScreen()))));
    private final ModeSetting arms = add(new ModeSetting("Arms", "By the skin", "By the skin", "Wide arms", "Slim arms"));
    private final BoolSetting friends = add(new BoolSetting("Skins of friends", true));
    private final BoolSetting web = add(new BoolSetting("Skins from Ely.by", false));
    private final TextSetting file = add(new TextSetting("Skin file", "", 200));

    private record Worn(SkinTextures original, Skins.Skin skin, PlayerSkinType model, SkinTextures result) {}
    private static final Map<String, Worn> WORN = new HashMap<>();

    public CustomSkin() {
        super("CustomSkin", "Your own skin from a file, also without a premium account.", Category.PLAYER);
    }

    @Override
    protected void onEnable() { Skins.refresh(); }
    @Override
    protected void onDisable() { WORN.clear(); }

    public static CustomSkin get() { return ModuleManager.get(CustomSkin.class); }
    public String chosen() { return file.get(); }
    public boolean onlineSkins() { return web.isOn(); }

    /** An empty name goes back to the ordinary skin. */
    public void choose(String name) {
        file.set(name);
        if (!name.isEmpty()) setEnabled(true);
    }

    /** What a player wears here; called for every player many times a frame. */
    public static SkinTextures apply(String name, SkinTextures original) {
        CustomSkin m = get();
        if (m == null || !m.isEnabled() || original == null || name == null) return original;
        boolean mine = name.equals(mc.getSession().getUsername());
        Skins.Skin s = mine && !m.file.get().isEmpty() ? Skins.named(m.file.get()) : null;
        if (s == null && m.friends.isOn() && !mine) s = Skins.named(name);
        // somebody's real skin always goes first; only the ordinary Steve and Alex are replaced
        if (s == null && m.web.isOn() && original.body().texturePath().getPath().startsWith("textures/entity/player/")) s = Skins.online(name);
        if (s == null || original.body().texturePath().equals(s.id())) return original;
        PlayerSkinType own = s.slim() ? PlayerSkinType.SLIM : PlayerSkinType.WIDE;
        PlayerSkinType model = !mine || m.arms.is("By the skin") ? own : m.arms.is("Slim arms") ? PlayerSkinType.SLIM : PlayerSkinType.WIDE;
        Worn w = WORN.get(name);
        if (w == null || w.original != original || w.skin != s || w.model != model) {
            if (WORN.size() > 300) WORN.clear();
            w = new Worn(original, s, model, new SkinTextures(new AssetInfo.TextureAssetInfo(s.id(), s.id()), original.cape(), original.elytra(), model, original.secure()));
            WORN.put(name, w);
        }
        return w.result;
    }
}
