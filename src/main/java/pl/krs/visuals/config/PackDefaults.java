package pl.krs.visuals.config;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** Only the distributed pack opts in. A loose KRS jar must leave other mods' settings alone. */
public final class PackDefaults implements PreLaunchEntrypoint {
    @Override public void onPreLaunch() {
        var loader = FabricLoader.getInstance();
        if (!loader.isModLoaded("voicechat")) return;
        try {
            initialize(loader.getConfigDir(), Boolean.getBoolean("krs.pack"));
        } catch (IOException e) {
            System.err.println("[KRS Visuals] Cannot initialize local voice chat settings: " + e.getMessage());
        }
    }

    static void initialize(Path config, boolean versionFolder) throws IOException {
        if (!versionFolder && !Files.isRegularFile(config.resolve("krsvisuals-pack"), LinkOption.NOFOLLOW_LINKS)) return;
        Path dir = config.resolve("voicechat");
        Files.createDirectories(dir);
        if (!Files.isDirectory(dir, LinkOption.NOFOLLOW_LINKS)) throw new IOException("linked voice chat directory");
        try {
            // Voice Chat loads these settings before normal client entrypoints. Do not skip its onboarding.
            Files.writeString(dir.resolve("voicechat-client.properties"), "config_version=1\nrun_local_server=false\n",
                    StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        } catch (FileAlreadyExistsException keepPlayersSettings) {
            // Including updates and two starts at once.
        }
    }
}
