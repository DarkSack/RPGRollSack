package com.sack.rpgroll.traders.body;

import com.destroystokyo.paper.profile.ProfileProperty;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Pose;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/** Maniquí con la skin de {@code models/skins/<archivo>.yml}. El servidor no pide nada a internet. */
public final class SkinBody implements Body {

    private static final Pattern NAME = Pattern.compile("[a-z0-9_-]+");

    private final Path skins;

    public SkinBody(Path skins) {
        this.skins = skins;
    }

    /** El archivo, o vacío si no existe o el nombre se sale de la carpeta. */
    Optional<Path> file(String name) {
        return NAME.matcher(name).matches()
                ? Optional.of(skins.resolve(name + ".yml")).filter(Files::isRegularFile) : Optional.empty();
    }

    @Override
    public Optional<LivingEntity> spawn(Location at, String value, Consumer<LivingEntity> prepare) {
        YamlConfiguration c = file(value).map(f -> YamlConfiguration.loadConfiguration(f.toFile())).orElse(null);
        String texture = c == null ? null : c.getString("value");
        if (texture == null || texture.isBlank()) {
            return Optional.empty();
        }
        String signature = c.getString("signature", "");
        ResolvableProfile profile = ResolvableProfile.resolvableProfile().addProperty(signature.isBlank()
                ? new ProfileProperty("textures", texture)
                : new ProfileProperty("textures", texture, signature)).build();
        return Optional.of(at.getWorld().spawn(at, Mannequin.class, false, e -> {
            e.setProfile(profile);
            e.setDescription(null); // sin esto enseña «NPC» debajo del nombre
            e.setImmovable(true);
            Pose pose = pose(c.getString("pose", "STANDING"));
            if (pose != Pose.STANDING) {
                e.setPose(pose, true);
            }
            prepare.accept(e);
        }));
    }

    private static Pose pose(String name) {
        try {
            Pose pose = Pose.valueOf(name.trim().toUpperCase(Locale.ROOT));
            return Mannequin.validPoses().contains(pose) ? pose : Pose.STANDING;
        } catch (IllegalArgumentException e) {
            return Pose.STANDING;
        }
    }
}
