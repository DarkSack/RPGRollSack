package com.sack.rpgroll.utilities.registry;

import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.api.MenuSection;
import com.sack.rpgroll.utilities.store.ChestType;
import org.bukkit.Material;
import org.bukkit.plugin.Plugin;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/** Tipos de dispositivo y secciones de menú registrados por las expansiones. */
public final class UtilitiesRegistry {
    private static final Pattern ID = Pattern.compile("[a-z0-9_]+");

    private record Entry(Plugin owner, DeviceType type) {}
    private record Section(Plugin owner, MenuSection section) {}

    private final Predicate<Material> isContainer;
    private final Map<String, Entry> types = new ConcurrentHashMap<>();
    private final Map<String, Section> sections = new ConcurrentHashMap<>();
    private final java.util.Set<String> reserved = ConcurrentHashMap.newKeySet();

    /** @param isContainer si el estado por defecto del material es un Container (inyectable: sin servidor no se puede mirar) */
    public UtilitiesRegistry(Predicate<Material> isContainer) {
        this.isContainer = isContainer;
    }

    public void register(Plugin owner, DeviceType type) {
        String id = type.id();
        if (id == null || !ID.matcher(id).matches()) {
            throw new IllegalArgumentException("Id de dispositivo inválido: " + id);
        }
        if (reserved.contains(id)) { // un material con el mismo PDC se tomaría por este dispositivo
            throw new IllegalArgumentException("Id reservado (es un material): " + id);
        }
        Material c = type.carrier();
        if (!c.isBlock() || !c.isSolid() || c.hasGravity() || isContainer.test(c)) {
            throw new IllegalArgumentException("Portador inválido para " + id + ": " + c);
        }
        int size = type.inventorySize();
        int most = type instanceof ChestType ? 270 : 54; // el menú muestra filas completas de un cofre doble como mucho; un cofre mejorado va por páginas
        if (size < 0 || size > most || size % 9 != 0) {
            throw new IllegalArgumentException("inventorySize de " + id + " debe ser múltiplo de 9 entre 0 y " + most + ": " + size);
        }
        if (type.plainDrop()) { // sin fila ni inventario que conservar al romperlo: solo cables o dispositivos sin energía
            if (size > 0) {
                throw new IllegalArgumentException("plainDrop de " + id + " exige inventorySize 0: " + size);
            }
            EnergySpec e = type.energy();
            if (e != null && e.role() != EnergyRole.CABLE) {
                throw new IllegalArgumentException("plainDrop de " + id + " solo vale con rol CABLE: " + e.role());
            }
        }
        if (types.putIfAbsent(id, new Entry(owner, type)) != null) {
            throw new IllegalArgumentException("Dispositivo duplicado: " + id);
        }
    }

    /** Ids que ya usan otros ítems de Utilities (los materiales): ningún dispositivo puede llevarlos. */
    public void reserve(java.util.Collection<String> ids) {
        reserved.addAll(ids);
    }

    public void registerSection(Plugin owner, MenuSection s) {
        if (sections.putIfAbsent(s.id(), new Section(owner, s)) != null) {
            throw new IllegalArgumentException("Sección de menú duplicada: " + s.id());
        }
    }

    public Optional<DeviceType> get(String id) {
        Entry e = types.get(id);
        return e == null ? Optional.empty() : Optional.of(e.type());
    }

    /** Cada tipo registrado con la expansión que lo aportó. */
    public Map<String, Plugin> owners() {
        Map<String, Plugin> out = new java.util.TreeMap<>();
        types.forEach((id, e) -> out.put(id, e.owner()));
        return out;
    }

    public java.util.Set<String> ids() {
        return new java.util.TreeSet<>(types.keySet());
    }

    public List<MenuSection> sections() {
        return sections.values().stream().map(Section::section)
                .sorted(Comparator.comparingInt(MenuSection::order)).toList();
    }

    /** Al deshabilitarse una expansión: sus tipos y secciones dejan de existir. */
    public void unregisterAll(Plugin owner) {
        types.values().removeIf(e -> e.owner() == owner);
        sections.values().removeIf(s -> s.owner() == owner);
    }
}
