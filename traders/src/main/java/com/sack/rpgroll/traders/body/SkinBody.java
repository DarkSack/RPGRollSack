package com.sack.rpgroll.traders.body;

import com.destroystokyo.paper.profile.ProfileProperty;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import net.kyori.adventure.key.InvalidKeyException;
import net.kyori.adventure.key.Key;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Pose;
import org.bukkit.profile.PlayerTextures.SkinModel;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/** Maniquí con la skin de {@code models/skins/<archivo>.yml}: una textura del paquete de recursos o una firmada de
 * mineskin.org. El servidor no pide nada a internet. */
public final class SkinBody implements Body {

    /** Las que admite un maniquí. */
    private static final Set<Pose> POSES = Set.of(Pose.STANDING, Pose.SNEAKING, Pose.SLEEPING, Pose.SWIMMING, Pose.FALL_FLYING);
    private static final Pattern NAME = Pattern.compile("[a-z0-9_-]+");

    private final Path skins;
    private final BooleanSupplier packServed;
    private final Logger log;
    private final Set<String> warned = new HashSet<>();

    /** @param packServed ¿reparte SackResourcePack el paquete de este plugin? Sin él, una textura suya se vería morada y negra */
    public SkinBody(Path skins, BooleanSupplier packServed, Logger log) {
        this.skins = skins;
        this.packServed = packServed;
        this.log = log;
    }

    /**
     * Cómo se ve.
     *
     * @param texture la del paquete de recursos; null = la firmada
     * @param value   la firmada de mineskin.org; null si se usa la del paquete
     */
    record Look(Key texture, SkinModel model, String value, String signature, Pose pose) {
    }

    /** El archivo, o vacío si no existe o el nombre se sale de la carpeta. */
    Optional<Path> file(String name) {
        return NAME.matcher(name).matches()
                ? Optional.of(skins.resolve(name + ".yml")).filter(Files::isRegularFile) : Optional.empty();
    }

    /** Primero la del paquete, si se reparte; si no, la firmada; vacío si tampoco hay. */
    Optional<Look> look(String name) {
        YamlConfiguration c = file(name).map(f -> YamlConfiguration.loadConfiguration(f.toFile())).orElse(null);
        if (c == null) {
            return Optional.empty();
        }
        Pose pose = pose(c.getString("pose", "STANDING"));
        Key texture = c.isSet("texture") ? texture(name, c.getString("texture", "")) : null;
        if (texture != null && packServed.getAsBoolean()) {
            return Optional.of(new Look(texture, model(name, c.getString("model", "CLASSIC")), null, null, pose));
        }
        String value = c.getString("value", "");
        return value.isBlank() ? Optional.empty()
                : Optional.of(new Look(null, SkinModel.CLASSIC, value, c.getString("signature", ""), pose));
    }

    private Key texture(String name, String raw) {
        try {
            return Key.key(raw);
        } catch (InvalidKeyException e) {
            warn(name, "texture «" + raw + "» no vale: se escribe como rpgroll_traders:entity/skins/herrera");
            return null;
        }
    }

    private SkinModel model(String name, String raw) {
        try {
            return SkinModel.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            warn(name, "model «" + raw + "» no existe: CLASSIC o SLIM. Se usa CLASSIC");
            return SkinModel.CLASSIC;
        }
    }

    /** Una vez por archivo: el cuerpo se pone cada vez que se carga su sitio. */
    private void warn(String name, String what) {
        if (warned.add(name)) {
            log.warning("✘ models/skins/" + name + ".yml: " + what + ".");
        }
    }

    @Override
    public void reload() {
        warned.clear();
    }

    private static ResolvableProfile profile(Look look) {
        ResolvableProfile.Builder profile = ResolvableProfile.resolvableProfile();
        if (look.texture() != null) {
            profile.skinPatch(patch -> patch.body(look.texture()).model(look.model()));
        } else {
            profile.addProperty(look.signature().isBlank() ? new ProfileProperty("textures", look.value())
                    : new ProfileProperty("textures", look.value(), look.signature()));
        }
        return profile.build();
    }

    @Override
    public Optional<LivingEntity> spawn(Location at, String value, Consumer<LivingEntity> prepare) {
        return look(value).map(look -> at.getWorld().spawn(at, Mannequin.class, false, e -> {
            e.setProfile(profile(look));
            e.setDescription(null); // sin esto enseña «NPC» debajo del nombre
            e.setImmovable(true);
            if (look.pose() != Pose.STANDING) {
                e.setPose(look.pose(), true);
            }
            prepare.accept(e);
        }));
    }

    private static Pose pose(String name) {
        try {
            Pose pose = Pose.valueOf(name.trim().toUpperCase(Locale.ROOT));
            return POSES.contains(pose) ? pose : Pose.STANDING;
        } catch (IllegalArgumentException e) {
            return Pose.STANDING;
        }
    }
}
