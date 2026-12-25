package com.sack.rpgroll.utilities.block;

import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.YAMLException;
import org.yaml.snakeyaml.nodes.MappingNode;
import org.yaml.snakeyaml.nodes.Node;
import org.yaml.snakeyaml.nodes.NodeTuple;
import org.yaml.snakeyaml.nodes.ScalarNode;
import org.yaml.snakeyaml.nodes.SequenceNode;
import org.yaml.snakeyaml.nodes.Tag;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Lleva lo nuevo de un archivo de serie al que ya tiene el servidor, sin tocar lo que cambió su dueño. Compara tres textos,
 * entrada por entrada: lo que se entregó la última vez, lo que hay y lo que trae el jar. Una entrada es una clave de primer
 * nivel o, en los {@link #GROUPS grupos}, cada una de sus hijas; va entera, porque una receta a medias entre la del dueño y
 * la de serie podría duplicar ítems. Solo se cambian las líneas de cada entrada: los comentarios y el orden se quedan.
 */
final class StockMerge {
    /** Los mapas cuyas hijas son entradas, si están escritos por líneas. */
    private static final Set<String> GROUPS = Set.of("materials", "compression", "recipes", "fluids", "energy", "tiers", "network", "name");
    private static final int MAX_DEPTH = 40;

    /** {@code kept}: las entradas que se quedan como las tiene el dueño aunque la de serie cambió, con el texto de la nueva. */
    record Result(String text, boolean changed, List<String> added, List<String> updated, List<String> removed, Map<String, String> kept) {}

    /** Una entrada: de {@code start} a {@code end}, los dos incluidos; {@code group} es null en las de primer nivel. */
    private record Entry(String name, String group, int column, int start, int end, Object value) {}

    /** La cabecera de un grupo escrito por líneas; {@code column} es el sangrado de sus hijas, o -1 si no tiene. */
    private record Group(int line, int end, int column) {}

    private record Doc(List<String> lines, Map<String, Entry> entries, Map<String, Group> groups) {
        /** El final de lo que ocupa una clave de primer nivel, o -1 si no está. */
        int endOf(String key) {
            Group g = groups.get(key);
            Entry e = entries.get(key);
            return g != null ? g.end() : e != null ? e.end() : -1;
        }
    }

    private StockMerge() {}

    /**
     * @param base lo último que se entregó, o null si no se sabe: entonces solo se añade; uno que no se lee cuenta igual
     * @return vacío si {@code mine} no se lee, repite una clave o el resultado no sale como debe: mejor no tocarlo
     */
    static Optional<Result> merge(String base, String mine, String next) {
        String b = base == null || !readable(unix(base)) ? null : unix(base), m = unix(mine), n = unix(next);
        try {
            MappingNode br = b == null ? null : root(b), mr = root(m), nr = root(n);
            Set<String> groups = new HashSet<>(GROUPS); // si en uno de los tres no es un mapa por líneas, se compara entero
            for (MappingNode r : Arrays.asList(br, mr, nr)) groups.removeAll(flat(r));
            Doc bd = b == null ? new Doc(List.of(), Map.of(), Map.of()) : doc(b, br, groups);
            Result r = merge(bd, doc(m, mr, groups), doc(n, nr, groups), groups);
            if (r == null) return Optional.empty();
            String text = m.equals(b) ? n : r.changed() ? r.text() : m; // sin tocar: el nuevo entero, con sus comentarios
            boolean changed = !text.equals(m);
            if (changed && mine.contains("\r\n")) text = text.replace("\n", "\r\n");
            return Optional.of(new Result(changed ? text : mine, changed, r.added(), r.updated(), r.removed(), r.kept()));
        } catch (YAMLException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** null si al releer el resultado no están justo las entradas que tocan. */
    private static Result merge(Doc base, Doc mine, Doc next, Set<String> groups) {
        List<String> added = new ArrayList<>(), updated = new ArrayList<>(), removed = new ArrayList<>();
        Map<String, String> kept = new LinkedHashMap<>();
        Map<Integer, List<String>> insert = new HashMap<>(); // detrás de qué línea; -1, antes de la primera
        Map<Integer, Integer> skipTo = new HashMap<>(); // las líneas que se van: primera → última
        Map<Integer, List<String>> replace = new HashMap<>();
        Map<String, Object> want = new HashMap<>();
        mine.entries().forEach((k, e) -> want.put(k, e.value()));

        for (Entry m : mine.entries().values()) {
            Entry b = base.entries().get(m.name());
            if (b == null || next.entries().containsKey(m.name()) || !b.value().equals(m.value())) continue;
            skipTo.put(m.start(), m.end());
            removed.add(m.name());
            want.remove(m.name());
        }
        mine.groups().forEach((k, g) -> { // un grupo que ya no existe se va si se queda sin entradas
            if (!next.groups().containsKey(k) && base.groups().containsKey(k) && want.keySet().stream().noneMatch(w -> w.startsWith(k + "."))) {
                skipTo.put(g.line(), g.line());
            }
        });

        Map<String, Integer> placed = new HashMap<>(); // dónde se puso cada entrada o cabecera nueva
        for (Entry n : next.entries().values()) {
            Entry b = base.entries().get(n.name()), m = mine.entries().get(n.name());
            if (m == null) {
                if (b != null) continue; // la borró el dueño
                place(n, mine, next, insert, placed);
                added.add(n.name());
            } else if (m.value().equals(n.value())) {
                continue;
            } else if (b != null && b.value().equals(m.value())) {
                skipTo.put(m.start(), m.end());
                replace.put(m.start(), indent(next.lines().subList(n.start(), n.end() + 1), m.column() - n.column()));
                updated.add(n.name());
            } else {
                if (b == null || !b.value().equals(n.value())) {
                    kept.put(n.name(), String.join(" ", next.lines().subList(n.start(), n.end() + 1).stream().map(String::strip).toList()));
                }
                continue;
            }
            want.put(n.name(), n.value());
        }
        if (added.isEmpty() && updated.isEmpty() && removed.isEmpty()) return new Result(null, false, added, updated, removed, kept);

        List<String> out = new ArrayList<>(insert.getOrDefault(-1, List.of()));
        for (int i = 0; i < mine.lines().size(); i++) {
            int last = skipTo.getOrDefault(i, -1);
            if (last < 0) {
                out.add(mine.lines().get(i));
            } else {
                out.addAll(replace.getOrDefault(i, List.of()));
                i = last;
            }
            out.addAll(insert.getOrDefault(i, List.of()));
        }
        String text = String.join("\n", out) + "\n";
        Map<String, Object> got = new HashMap<>();
        doc(text, root(text), groups).entries().forEach((k, e) -> got.put(k, e.value()));
        return got.equals(want) ? new Result(text, true, added, updated, removed, kept) : null;
    }

    /** Apunta una entrada nueva bajo su comentario, si el servidor ya lo tiene; si no, detrás de la que lleva delante en el jar. */
    private static void place(Entry n, Doc mine, Doc next, Map<Integer, List<String>> insert, Map<String, Integer> placed) {
        int shift = 0, at;
        if (n.group() == null) {
            at = before(n.name(), mine, next, placed);
        } else {
            Group g = mine.groups().get(n.group());
            if (g == null && !placed.containsKey(n.group())) { // el grupo entero es nuevo aquí: antes, su cabecera
                int line = next.groups().get(n.group()).line();
                int top = before(n.group(), mine, next, placed);
                List<String> head = insert.computeIfAbsent(top, k -> new ArrayList<>());
                head.addAll(above(next, line));
                head.add(next.lines().get(line));
                placed.put(n.group(), top);
            }
            if (g != null && g.column() >= 0) shift = g.column() - n.column();
            at = g == null ? placed.get(n.group()) : g.line();
            for (Entry e : next.entries().values()) { // la última de su grupo, antes que ella, que ya está
                if (e == n) break;
                if (!n.group().equals(e.group())) continue;
                Entry there = mine.entries().get(e.name());
                if (there != null) at = there.end();
                else if (placed.containsKey(e.name())) at = placed.get(e.name());
            }
        }
        List<String> above = above(next, n.start());
        int same = find(mine, n.group(), above.stream().map(String::strip).filter(l -> !l.isEmpty()).toList());
        if (same >= 0) {
            at = same;
            above = List.of();
        }
        List<String> to = insert.computeIfAbsent(at, k -> new ArrayList<>());
        to.addAll(indent(above, shift));
        to.addAll(indent(next.lines().subList(n.start(), n.end() + 1), shift));
        placed.put(n.name(), at);
    }

    /** Detrás de qué línea va una clave de primer nivel: la de la que lleva delante en el jar o, sin ninguna, el final. */
    private static int before(String key, Doc mine, Doc next, Map<String, Integer> placed) {
        int at = mine.lines().size() - 1;
        for (Entry e : next.entries().values()) {
            String top = e.group() == null ? e.name() : e.group();
            if (top.equals(key)) break;
            int end = mine.endOf(top);
            if (end >= 0) at = end;
            else if (placed.containsKey(top)) at = placed.get(top);
        }
        return at;
    }

    /** Los comentarios pegados encima de una línea, con la línea en blanco que los separa de lo anterior. */
    private static List<String> above(Doc d, int line) {
        int from = line;
        while (from > 0 && d.lines().get(from - 1).stripLeading().startsWith("#")) from--;
        if (from > 0 && d.lines().get(from - 1).isBlank()) from--;
        return d.lines().subList(from, line);
    }

    /** La última línea de esos comentarios si el servidor los tiene seguidos y dentro del grupo (o fuera de todos), o -1. */
    private static int find(Doc d, String group, List<String> what) {
        if (what.isEmpty() || group != null && !d.groups().containsKey(group)) return -1;
        int from = group == null ? 0 : d.groups().get(group).line() + 1, to = d.lines().size();
        if (group != null) { // hasta la siguiente clave de primer nivel
            for (Group g : d.groups().values()) if (g.line() >= from) to = Math.min(to, g.line());
            for (Entry e : d.entries().values()) if (e.group() == null && e.start() >= from) to = Math.min(to, e.start());
        }
        int at = Collections.indexOfSubList(d.lines().subList(from, to).stream().map(String::strip).toList(), what);
        if (at < 0) return -1;
        int last = from + at + what.size() - 1;
        boolean inside = d.entries().values().stream().anyMatch(e -> e.start() <= last && last < e.end())
                || group == null && d.groups().values().stream().anyMatch(g -> g.line() <= last && last < g.end());
        return inside ? -1 : last;
    }

    private static List<String> indent(List<String> lines, int by) {
        if (by == 0) return List.copyOf(lines);
        return lines.stream().map(l -> {
            if (l.isBlank()) return l;
            if (by > 0) return " ".repeat(by) + l;
            return l.substring(Math.min(-by, l.length() - l.stripLeading().length()));
        }).toList();
    }

    private static String unix(String text) {
        return text.replace("\r\n", "\n");
    }

    // ---- lectura

    /** El mapa de primer nivel, o null si el archivo no tiene nada. */
    private static MappingNode root(String text) {
        Node n = new Yaml(new SafeConstructor(new LoaderOptions())).compose(new StringReader(text));
        if (n == null || n.getTag().equals(Tag.NULL)) return null;
        if (n instanceof MappingNode m && m.getFlowStyle() != DumperOptions.FlowStyle.FLOW) return m;
        throw new IllegalArgumentException("no es un mapa por líneas");
    }

    private static boolean readable(String text) {
        try {
            doc(text, root(text), GROUPS);
            return true;
        } catch (YAMLException | IllegalArgumentException e) {
            return false;
        }
    }

    /** Las claves de primer nivel que no son un mapa por líneas ni están vacías. */
    private static Set<String> flat(MappingNode root) {
        Set<String> out = new HashSet<>();
        if (root != null) {
            for (NodeTuple t : root.getValue()) {
                if (!isGroup(t.getValueNode())) out.add(key(t));
            }
        }
        return out;
    }

    private static boolean isGroup(Node v) {
        return v.getTag().equals(Tag.NULL) || v instanceof MappingNode m && m.getFlowStyle() != DumperOptions.FlowStyle.FLOW;
    }

    private static Doc doc(String text, MappingNode root, Set<String> groups) {
        List<String> lines = new ArrayList<>(Arrays.asList(text.split("\n", -1)));
        if (lines.getLast().isEmpty()) lines.removeLast();
        Map<String, Entry> entries = new LinkedHashMap<>();
        Map<String, Group> heads = new HashMap<>();
        if (root != null) value(root, 0); // una clave repetida, a cualquier altura, no se toca
        for (NodeTuple t : root == null ? List.<NodeTuple>of() : root.getValue()) {
            String key = key(t);
            int line = t.getKeyNode().getStartMark().getLine();
            if (!groups.contains(key) || !isGroup(t.getValueNode())) {
                entries.put(key, entry(key, null, t));
                continue;
            }
            int column = -1, end = line;
            if (t.getValueNode() instanceof MappingNode m) {
                for (NodeTuple c : m.getValue()) {
                    Entry e = entry(key + "." + key(c), key, c);
                    if (column < 0) column = e.column();
                    end = e.end();
                    entries.put(e.name(), e);
                }
            }
            heads.put(key, new Group(line, end, column));
        }
        return new Doc(lines, entries, heads);
    }

    private static Entry entry(String name, String group, NodeTuple t) {
        Node k = t.getKeyNode();
        return new Entry(name, group, k.getStartMark().getColumn(), k.getStartMark().getLine(),
                Math.max(k.getStartMark().getLine(), end(t.getValueNode())), value(t.getValueNode(), 0));
    }

    private static String key(NodeTuple t) {
        if (t.getKeyNode() instanceof ScalarNode s && !s.getTag().equals(Tag.MERGE)) return s.getValue();
        throw new IllegalArgumentException("clave que no es un texto");
    }

    /** La última línea con algo de un valor: la marca final de un bloque está donde empieza lo siguiente. */
    private static int end(Node n) {
        if (n instanceof MappingNode m && m.getFlowStyle() != DumperOptions.FlowStyle.FLOW) return end(m.getValue().getLast().getValueNode());
        if (n instanceof SequenceNode s && s.getFlowStyle() != DumperOptions.FlowStyle.FLOW) return end(s.getValue().getLast());
        boolean text = n instanceof ScalarNode s && (s.getScalarStyle() == DumperOptions.ScalarStyle.LITERAL || s.getScalarStyle() == DumperOptions.ScalarStyle.FOLDED);
        return n.getEndMark().getLine() - (text && n.getEndMark().getColumn() == 0 ? 1 : 0);
    }

    /** El valor leído, para comparar sin que cuenten el estilo ni el orden de las claves. */
    private static Object value(Node n, int depth) {
        if (depth > MAX_DEPTH) throw new IllegalArgumentException("demasiado hondo");
        if (n instanceof MappingNode m) {
            Map<Object, Object> out = new HashMap<>();
            for (NodeTuple t : m.getValue()) {
                if (out.put(value(t.getKeyNode(), depth + 1), value(t.getValueNode(), depth + 1)) != null) {
                    throw new IllegalArgumentException("clave repetida");
                }
            }
            return out;
        }
        if (n instanceof SequenceNode s) return s.getValue().stream().map(v -> value(v, depth + 1)).toList();
        return List.of(n.getTag().getValue(), ((ScalarNode) n).getValue());
    }
}
