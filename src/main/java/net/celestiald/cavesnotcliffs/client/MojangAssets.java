package net.celestiald.cavesnotcliffs.client;

import com.cleanroommc.assetmover.api.AssetRequest;
import com.cleanroommc.assetmover.api.MoveAssetEvent;
import net.celestiald.cavesnotcliffs.CavesNotCliffs;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Mojang's textures and sounds are not redistributed in the jar. AssetMover copies them at launch
 * from the Minecraft client named in {@code mojang-assets.tsv} (the local launcher install, else
 * Mojang's servers, verified against Mojang's hashes) into its hidden resource pack, which sits
 * above vanilla like a mod's own jar, so the {@code minecraft:} overrides keep working.
 */
@SideOnly(Side.CLIENT)
@Mod.EventBusSubscriber(modid = CavesNotCliffs.MODID, value = Side.CLIENT)
public final class MojangAssets {
    static final String LIST = "mojang-assets.tsv";

    private MojangAssets() {
    }

    /** Registered at mod construction, before AssetMover fires this ahead of the first resource reload. */
    @SubscribeEvent
    public static void onMoveAssets(MoveAssetEvent.Client event) {
        Manifest manifest = read();
        // A request keeps one destination per source, and some Mojang files feed several
        // destinations: the n-th destination of a source goes into the n-th request.
        List<AssetRequest> requests = new ArrayList<AssetRequest>();
        Map<String, Integer> uses = new HashMap<String, Integer>();
        for (String[] asset : manifest.assets) {
            Integer previous = uses.get(asset[0]);
            int index = previous == null ? 0 : previous + 1;
            uses.put(asset[0], index);
            if (index == requests.size()) {
                requests.add(event.getAssetMover().fromJava(manifest.version));
            }
            requests.get(index).moveAs(asset[0], asset[1]);
        }
    }

    public static Manifest read() {
        InputStream stream = MojangAssets.class.getResourceAsStream(LIST);
        if (stream == null) {
            throw new IllegalStateException("The jar is missing " + LIST);
        }
        String version = null;
        List<String[]> assets = new ArrayList<String[]>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] columns = line.split("\t");
                if ("version".equals(columns[0])) {
                    version = columns[1];
                } else if (columns.length == 3) {
                    assets.add(new String[] {columns[1], columns[2]});
                }
            }
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
        if (version == null || assets.isEmpty()) {
            throw new IllegalStateException(LIST + " names no Minecraft version or no assets");
        }
        return new Manifest(version, assets);
    }

    /** The source Minecraft version and the {source, destination} pairs. */
    public static final class Manifest {
        public final String version;
        public final List<String[]> assets;

        Manifest(String version, List<String[]> assets) {
            this.version = version;
            this.assets = Collections.unmodifiableList(assets);
        }
    }
}
