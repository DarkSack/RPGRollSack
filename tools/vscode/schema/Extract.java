import com.sun.source.tree.*;
import com.sun.source.util.JavacTask;

import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Lee el código de los módulos y saca qué claves YAML lee cada parser, con su tipo, su valor por defecto y el enum al
 * que se convierte. No compila nada: recorre el árbol sintáctico siguiendo por dónde pasa cada ConfigurationSection.
 *
 * Uso: java Extract.java <raíz del repo> <salida.json>
 */
public class Extract {

    // ---------- valores simbólicos ----------

    sealed interface Val permits Node, Key, Entries, Entry, Cls, Obj, Lits, FileRef, Lam { }
    /** Un punto del YAML: raíz (qué parser) y ruta; "*" es una clave libre y "[]" un elemento de lista. */
    record Node(String root, List<String> path) implements Val {
        Node child(String key) {
            List<String> p = new ArrayList<>(path);
            for (String s : key.split("\\.")) if (!s.isEmpty()) p.add(s);
            return new Node(root, p);
        }
    }
    record Key(Node of) implements Val { }
    record Entries(Node of) implements Val { }
    record Entry(Node of) implements Val { }
    record Cls(String name) implements Val { }
    record Obj(String cls, Map<String, Val> fields) implements Val { }
    record Lits(List<String> values) implements Val { }
    record FileRef(String name) implements Val { }
    record Lam(LambdaExpressionTree tree, Ctx ctx) implements Val {
        @Override public String toString() { return "lam@" + System.identityHashCode(tree); }
    }

    static final class Fact {
        final Set<String> types = new TreeSet<>();
        final Set<String> enums = new TreeSet<>();
        final Set<String> keyEnums = new TreeSet<>();
        final Set<String> values = new TreeSet<>();
        String def;
    }

    static final class Ctx {
        Clazz cls;
        Map<String, Val> env = new HashMap<>();
        Map<String, String> types = new HashMap<>();
        Map<String, Val> self = Map.of();
        Map<String, String> cases = new HashMap<>();
        Val ret;
        int depth;
    }

    static final class Clazz {
        String name, module, pkg;
        ClassTree tree;
        CompilationUnitTree unit;
        Clazz outer;
        final Map<String, List<MethodTree>> methods = new HashMap<>();
        final Map<String, VariableTree> fields = new HashMap<>();
        List<String> enumConstants;
        String id() { return module + ":" + name; }
    }

    static final Set<String> CONFIG_TYPES = Set.of("ConfigurationSection", "YamlConfiguration", "FileConfiguration",
            "MemorySection", "MemoryConfiguration", "Configuration");
    static final Map<String, List<Clazz>> CLASSES = new HashMap<>();
    static final Map<String, Map<String, Fact>> FACTS = new TreeMap<>();
    static final Map<String, Val> MEMO = new HashMap<>();
    static final Map<String, Set<String>> LITERALS = new TreeMap<>();
    static final List<String[]> MANAGERS = new ArrayList<>();
    static final Map<String, Set<String>> REQUIRED = new TreeMap<>();

    static Fact fact(Node n, Ctx c) {
        String root = n.root;
        String label = c == null ? null : c.cases.get(root);
        if (label != null) {
            Fact last = null;
            for (String l : label.split(",")) last = rawFact(root + "|" + l, n.path);
            return last;
        }
        return rawFact(root, n.path);
    }

    static Fact rawFact(String root, List<String> path) {
        return FACTS.computeIfAbsent(root, k -> new TreeMap<>())
                .computeIfAbsent(String.join("/", path), k -> new Fact());
    }

    // ---------- arranque ----------

    public static void main(String[] args) throws IOException {
        Path repo = Path.of(args[0]);
        List<Path> files;
        try (Stream<Path> top = Files.list(repo)) {
            files = top.map(p -> p.resolve("src/main/java")).filter(Files::isDirectory).flatMap(p -> {
                try {
                    return Files.walk(p).filter(f -> f.toString().endsWith(".java"));
                } catch (IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            }).sorted().toList();
        }
        var compiler = ToolProvider.getSystemJavaCompiler();
        StandardJavaFileManager fm = compiler.getStandardFileManager(null, null, StandardCharsets.UTF_8);
        Iterable<? extends JavaFileObject> units = fm.getJavaFileObjectsFromPaths(files);
        JavacTask task = (JavacTask) compiler.getTask(null, fm, d -> { }, List.of("-proc:none"), null, units);
        for (CompilationUnitTree unit : task.parse()) {
            Path file = Path.of(unit.getSourceFile().toUri());
            String module = repo.toAbsolutePath().normalize().relativize(file.toAbsolutePath().normalize()).getName(0).toString();
            for (Tree t : unit.getTypeDecls()) if (t instanceof ClassTree ct) index(ct, unit, module, null);
        }
        List<Clazz> all = CLASSES.values().stream().flatMap(List::stream)
                .sorted(Comparator.comparing(Clazz::id)).toList();
        for (Clazz c : all) for (List<MethodTree> ms : new TreeMap<>(c.methods).values()) for (MethodTree m : ms) {
            Ctx ctx = new Ctx();
            ctx.cls = c;
            if (m.getBody() == null) continue;
            for (VariableTree p : m.getParameters()) bindTyped(ctx, p, c.name + "#" + m.getName());
            run(m.getBody(), ctx);
        }
        for (Clazz c : all) literals(c);
        write(Path.of(args[1]));
        System.out.println(files.size() + " clases, " + FACTS.size() + " raíces, " + MANAGERS.size() + " gestores");
    }

    static void index(ClassTree ct, CompilationUnitTree unit, String module, Clazz outer) {
        Clazz c = new Clazz();
        c.name = ct.getSimpleName().toString();
        c.module = module;
        c.pkg = unit.getPackageName() == null ? "" : unit.getPackageName().toString();
        c.tree = ct;
        c.unit = unit;
        c.outer = outer;
        if (ct.getKind() == Tree.Kind.ENUM) c.enumConstants = new ArrayList<>();
        for (Tree m : ct.getMembers()) {
            if (m instanceof MethodTree mt) c.methods.computeIfAbsent(mt.getName().toString(), k -> new ArrayList<>()).add(mt);
            else if (m instanceof VariableTree v) {
                if (c.enumConstants != null && v.getInitializer() instanceof NewClassTree n
                        && n.getIdentifier().toString().equals(c.name) && v.getType() != null
                        && v.getType().toString().equals(c.name) && !v.getModifiers().toString().contains("private")) {
                    c.enumConstants.add(v.getName().toString());
                }
                c.fields.put(v.getName().toString(), v);
            } else if (m instanceof ClassTree inner) index(inner, unit, module, c);
        }
        CLASSES.computeIfAbsent(c.name, k -> new ArrayList<>()).add(c);
    }

    static void literals(Clazz c) {
        Set<String> out = LITERALS.computeIfAbsent(c.module, k -> new TreeSet<>());
        new com.sun.source.util.TreeScanner<Void, Void>() {
            @Override public Void visitLiteral(LiteralTree l, Void v) {
                if (l.getValue() instanceof String s) {
                    if (s.matches("[A-Za-z][A-Za-z0-9_.-]{0,48}")) for (String part : s.split("\\.")) out.add(part);
                    var m = java.util.regex.Pattern.compile("(?:obligatori[oa]|required|falta)[^'\"]{0,30}'([a-z][a-z0-9-]*)'").matcher(s);
                    while (m.find()) REQUIRED.computeIfAbsent(c.id(), k -> new TreeSet<>()).add(m.group(1));
                }
                return null;
            }
        }.scan(c.tree, null);
    }

    // ---------- resolución de clases ----------

    static Clazz resolve(String name, Clazz from) {
        if (name == null) return null;
        int lt = name.indexOf('<');
        if (lt > 0) name = name.substring(0, lt);
        String[] parts = name.split("\\.");
        name = parts[parts.length - 1];
        List<Clazz> found = CLASSES.get(name);
        if (found == null) return null;
        if (parts.length > 1) {
            String outer = parts[parts.length - 2];
            List<Clazz> nested = found.stream().filter(k -> k.outer != null && k.outer.name.equals(outer)).toList();
            if (!nested.isEmpty()) found = nested;
        }
        if (from == null || found.size() == 1) return found.getFirst();
        for (Clazz c : found) if (c.unit == from.unit) return c;
        for (Clazz c : found) for (ImportTree i : from.unit.getImports()) {
            String q = i.getQualifiedIdentifier().toString();
            if (q.equals(c.pkg + "." + c.name) || c.outer != null && q.equals(c.pkg + "." + c.outer.name + "." + c.name)) return c;
        }
        for (Clazz c : found) if (c.pkg.equals(from.pkg)) return c;
        for (Clazz c : found) if (c.module.equals(from.module)) return c;
        for (Clazz c : found) if (c.module.equals("common")) return c;
        return null;
    }

    static void bindTyped(Ctx c, VariableTree p, String where) {
        String type = p.getType() == null ? "" : p.getType().toString();
        String name = p.getName().toString();
        c.types.put(name, type);
        Val v = typed(c.cls, type, where + "." + name);
        if (v != null) c.env.put(name, v);
    }

    static Val typed(Clazz cls, String type, String where) {
        if (CONFIG_TYPES.contains(simple(type))) return new Node("cfg:" + cls.module + ":" + where, List.of());
        // Pasos, acciones y componentes ya leídos: sus parámetros se piden por nombre, a menudo dentro de un switch.
        if (type.matches("[A-Za-z]*(Action|Component|Step|Objective|Requirement|Condition|Reward)") && resolve(type, cls) != null) {
            return new Node("obj:" + resolve(type, cls).id(), List.of());
        }
        return null;
    }

    static String simple(String t) {
        int lt = t.indexOf('<');
        if (lt > 0) t = t.substring(0, lt);
        return t.substring(t.lastIndexOf('.') + 1);
    }

    // ---------- sentencias ----------

    static void run(Tree s, Ctx c) {
        switch (s) {
            case null -> { }
            case BlockTree b -> b.getStatements().forEach(x -> run(x, c));
            case VariableTree v -> {
                String name = v.getName().toString();
                String type = v.getType() == null ? "var" : v.getType().toString();
                c.types.put(name, type);
                Val val = v.getInitializer() == null ? null : eval(v.getInitializer(), c);
                if (val == null) val = typed(c.cls, type, c.cls.name + "." + name);
                if (val != null) c.env.put(name, val);
                else c.env.remove(name);
            }
            case ExpressionStatementTree e -> eval(e.getExpression(), c);
            case IfTree i -> {
                eval(i.getCondition(), c);
                run(i.getThenStatement(), c);
                run(i.getElseStatement(), c);
            }
            case EnhancedForLoopTree f -> {
                Val it = element(eval(f.getExpression(), c), c);
                String name = f.getVariable().getName().toString();
                c.types.put(name, String.valueOf(f.getVariable().getType()));
                if (it != null) c.env.put(name, it);
                else {
                    Val t = typed(c.cls, String.valueOf(f.getVariable().getType()), c.cls.name + "." + name);
                    if (t != null) c.env.put(name, t);
                    else c.env.remove(name);
                }
                run(f.getStatement(), c);
            }
            case ForLoopTree f -> {
                f.getInitializer().forEach(x -> run(x, c));
                eval(f.getCondition(), c);
                run(f.getStatement(), c);
                f.getUpdate().forEach(x -> run(x, c));
            }
            case WhileLoopTree w -> { eval(w.getCondition(), c); run(w.getStatement(), c); }
            case DoWhileLoopTree w -> { run(w.getStatement(), c); eval(w.getCondition(), c); }
            case TryTree t -> {
                t.getResources().forEach(r -> { if (r instanceof StatementTree st) run(st, c); });
                run(t.getBlock(), c);
                t.getCatches().forEach(k -> run(k.getBlock(), c));
                run(t.getFinallyBlock(), c);
            }
            case ReturnTree r -> { Val v = eval(r.getExpression(), c); if (c.ret == null || !(c.ret instanceof Node) && v instanceof Node) c.ret = v; }
            case YieldTree y -> { Val v = eval(y.getValue(), c); if (v != null) c.env.put("$yield", v); }
            case ThrowTree t -> eval(t.getExpression(), c);
            case SynchronizedTree t -> run(t.getBlock(), c);
            case LabeledStatementTree l -> run(l.getStatement(), c);
            case SwitchTree sw -> cases(eval(sw.getExpression(), c), sw.getCases(), c);
            case ExpressionTree e -> eval(e, c);
            default -> { }
        }
    }

    static Val cases(Val sel, List<? extends CaseTree> list, Ctx c) {
        Val out = null;
        List<String> pending = new ArrayList<>();
        for (CaseTree k : list) {
            List<String> labels = new ArrayList<>();
            for (CaseLabelTree l : k.getLabels()) {
                if (l instanceof ConstantCaseLabelTree cl) {
                    if (cl.getConstantExpression() instanceof LiteralTree lit && lit.getValue() instanceof String s) labels.add(s);
                    else if (cl.getConstantExpression() instanceof IdentifierTree id) labels.add(id.getName().toString());
                } else if (l instanceof PatternCaseLabelTree p && p.getPattern() instanceof BindingPatternTree b && sel != null) {
                    pattern(b, sel, c);
                }
            }
            pending.addAll(labels);
            String saved = null;
            Node n = sel instanceof Node x ? x : null;
            if (n != null) {
                rawFact(n.root, n.path).values.addAll(labels);
                if (n.root.startsWith("obj:") && n.path.equals(List.of("type")) && !pending.isEmpty()) {
                    saved = c.cases.put(n.root, String.join(",", pending));
                }
            } else if (sel instanceof Key key) fact(key.of, c).keyEnums.add("=" + String.join("|", labels));
            if (k.getStatements() != null) k.getStatements().forEach(x -> run(x, c));
            else if (k.getBody() instanceof ExpressionTree e) { Val v = eval(e, c); if (out == null) out = v; }
            else run(k.getBody(), c);
            if (n != null) {
                if (saved == null) c.cases.remove(n.root);
                else c.cases.put(n.root, saved);
            }
            if (k.getStatements() == null || !k.getStatements().isEmpty()) pending.clear();
        }
        return out != null ? out : c.env.remove("$yield");
    }

    static Val element(Val v, Ctx c) {
        return switch (v) {
            case Node n -> { fact(n, c).types.add("list"); yield n.child("[]"); }
            case Key k -> k;
            case Entries e -> new Entry(e.of);
            case null, default -> null;
        };
    }

    static void pattern(BindingPatternTree b, Val v, Ctx c) {
        String name = b.getVariable().getName().toString();
        String type = String.valueOf(b.getVariable().getType());
        c.types.put(name, type);
        c.env.put(name, v);
        typeOf(v, simple(type), c);
    }

    static void typeOf(Val v, String type, Ctx c) {
        if (!(v instanceof Node n)) return;
        String t = switch (type) {
            case "String", "CharSequence" -> "string";
            case "Number", "Double", "Float" -> "number";
            case "Integer", "Long" -> "int";
            case "Boolean" -> "boolean";
            case "Map", "ConfigurationSection" -> "object";
            case "List", "Collection", "Iterable" -> "list";
            default -> null;
        };
        if (t != null) fact(n, c).types.add(t);
    }

    // ---------- expresiones ----------

    static Val eval(Tree e, Ctx c) {
        return switch (e) {
            case null -> null;
            case ParenthesizedTree p -> eval(p.getExpression(), c);
            case TypeCastTree t -> {
                Val v = eval(t.getExpression(), c);
                typeOf(v, simple(t.getType().toString()), c);
                yield v;
            }
            case LiteralTree l -> l.getValue() instanceof String s ? new Lits(List.of(s)) : null;
            case IdentifierTree id -> name(id.getName().toString(), c);
            case MemberSelectTree m -> {
                if (m.getIdentifier().contentEquals("class")) yield new Cls(m.getExpression().toString());
                if (m.getExpression().toString().equals("this")) yield name(m.getIdentifier().toString(), c);
                Val r = eval(m.getExpression(), c);
                if (r instanceof Obj o) yield o.fields.get(m.getIdentifier().toString());
                Clazz k = resolve(m.getExpression().toString(), c.cls);
                yield k == null || r != null ? null : field(k, m.getIdentifier().toString());
            }
            case AssignmentTree a -> {
                Val v = eval(a.getExpression(), c);
                String n = a.getVariable().toString().replaceFirst("^this\\.", "");
                if (v != null && !n.contains(".")) c.env.put(n, v);
                yield v;
            }
            case CompoundAssignmentTree a -> { eval(a.getExpression(), c); yield null; }
            case ConditionalExpressionTree t -> {
                eval(t.getCondition(), c);
                Val a = eval(t.getTrueExpression(), c), b = eval(t.getFalseExpression(), c);
                yield a instanceof Node ? a : b instanceof Node ? b : a != null ? a : b;
            }
            case InstanceOfTree i -> {
                Val v = eval(i.getExpression(), c);
                if (v != null && i.getPattern() instanceof BindingPatternTree b) pattern(b, v, c);
                else if (i.getType() != null) typeOf(v, simple(i.getType().toString()), c);
                yield null;
            }
            case BinaryTree b -> {
                Val l = eval(b.getLeftOperand(), c), r = eval(b.getRightOperand(), c);
                if (b.getKind() == Tree.Kind.PLUS && (l instanceof Lits || r instanceof Lits)) {
                    yield new Lits(List.of(text(l) + text(r)));
                }
                yield null;
            }
            case UnaryTree u -> { eval(u.getExpression(), c); yield null; }
            case ArrayAccessTree a -> { eval(a.getIndex(), c); Val v = eval(a.getExpression(), c); yield v instanceof Node ? v : null; }
            case NewArrayTree a -> { if (a.getInitializers() != null) a.getInitializers().forEach(x -> eval(x, c)); yield null; }
            case LambdaExpressionTree l -> new Lam(l, c);
            case SwitchExpressionTree s -> cases(eval(s.getExpression(), c), s.getCases(), c);
            case NewClassTree n -> create(n, c);
            case MethodInvocationTree m -> call(m, c);
            default -> null;
        };
    }

    static String text(Val v) {
        return v instanceof Lits l && l.values.size() == 1 ? l.values.getFirst() : "*";
    }

    static Val name(String n, Ctx c) {
        Val v = c.env.get(n);
        if (v != null) return v;
        v = c.self.get(n);
        if (v != null) return v;
        if (c.types.containsKey(n)) return null;
        for (Clazz k = c.cls; k != null; k = k.outer) if (k.fields.containsKey(n)) return field(k, n);
        return null;
    }

    static final Set<String> BUSY = new HashSet<>();

    static Val field(Clazz k, String n) {
        VariableTree f = k.fields.get(n);
        if (f == null) return null;
        String type = String.valueOf(f.getType());
        if (CONFIG_TYPES.contains(simple(type))) return typed(k, type, k.name + "." + n);
        if (f.getInitializer() == null || !f.getModifiers().toString().contains("static")) return null;
        if (!BUSY.add(k.id() + n)) return null;
        Ctx c = new Ctx();
        c.cls = k;
        c.depth = 20;
        Val v = eval(f.getInitializer(), c);
        BUSY.remove(k.id() + n);
        return v instanceof Lits ? v : null;
    }

    static Val create(NewClassTree n, Ctx c) {
        List<Val> args = new ArrayList<>();
        for (ExpressionTree a : n.getArguments()) args.add(eval(a, c));
        String type = simple(n.getIdentifier().toString());
        if (type.equals("File") && !args.isEmpty() && args.getLast() instanceof Lits l) return new FileRef(l.values.getFirst());
        manager(type, n.getArguments(), args, c);
        Clazz k = resolve(type, c.cls);
        if (k == null) return null;
        boolean useful = args.stream().anyMatch(Extract::useful);
        Map<String, Val> fields = new HashMap<>();
        if (useful && c.depth < 14) {
            if (k.tree.getKind() == Tree.Kind.RECORD) {
                int i = 0;
                for (Tree m : k.tree.getMembers()) {
                    if (m instanceof VariableTree v && !v.getModifiers().toString().contains("static") && i < args.size()) {
                        Val a = args.get(i++);
                        if (a != null) fields.put(v.getName().toString(), a);
                    }
                }
            } else for (MethodTree m : k.methods.getOrDefault("<init>", List.of())) {
                if (m.getParameters().size() != args.size() || m.getBody() == null) continue;
                Ctx in = enter(k, m, args, c, Map.of());
                Set<String> before = new HashSet<>(in.env.keySet());
                run(m.getBody(), in);
                in.env.forEach((a, b) -> { if (k.fields.containsKey(a) || !before.contains(a)) fields.put(a, b); });
            }
        }
        if (n.getClassBody() != null) return null;
        return new Obj(k.id(), fields);
    }

    /** new XManager(…, "carpeta", "etiqueta", new XParser()) o super(…) con lo mismo. */
    static void manager(String type, List<? extends ExpressionTree> raw, List<Val> args, Ctx c) {
        for (int i = 0; i + 2 < raw.size(); i++) {
            if (args.get(i) instanceof Lits f && args.get(i + 1) instanceof Lits && raw.get(i + 2) instanceof NewClassTree p) {
                boolean rec = raw.size() > i + 3 && raw.get(i + 3).toString().equals("true");
                MANAGERS.add(new String[]{c.cls.module, f.values.getFirst(), simple(p.getIdentifier().toString()), String.valueOf(rec),
                        ((Lits) args.get(i + 1)).values.getFirst()});
            }
        }
    }

    static boolean useful(Val v) {
        return v instanceof Node || v instanceof Key || v instanceof Entry || v instanceof Entries
                || v instanceof FileRef || v instanceof Obj o && o.fields.values().stream().anyMatch(Extract::useful);
    }

    static Ctx enter(Clazz k, MethodTree m, List<Val> args, Ctx from, Map<String, Val> self) {
        Ctx in = new Ctx();
        in.cls = k;
        in.depth = from.depth + 1;
        in.self = self;
        in.cases = new HashMap<>(from.cases);
        for (int i = 0; i < m.getParameters().size(); i++) {
            VariableTree p = m.getParameters().get(i);
            in.types.put(p.getName().toString(), String.valueOf(p.getType()));
            Val a = i < args.size() ? args.get(i) : null;
            if (a != null) in.env.put(p.getName().toString(), a);
        }
        return in;
    }

    static final Set<String> SAME = Set.of("toString", "trim", "strip", "toUpperCase", "toLowerCase", "replace", "replaceAll",
            "stripLeading", "stripTrailing", "intern", "orElse", "orElseThrow", "orElseGet", "get0", "stream", "filter",
            "sorted", "distinct", "limit", "toList", "iterator", "intValue", "doubleValue", "longValue", "floatValue",
            "booleanValue", "values0", "substring", "collect", "peek");

    static Val call(MethodInvocationTree m, Ctx c) {
        String name;
        Val recv = null;
        String recvText = "";
        if (m.getMethodSelect() instanceof MemberSelectTree s) {
            name = s.getIdentifier().toString();
            recvText = s.getExpression().toString();
            if (!recvText.equals("this") && !recvText.equals("super")) recv = eval(s.getExpression(), c);
        } else name = m.getMethodSelect().toString();

        List<Val> args = new ArrayList<>();
        for (ExpressionTree a : m.getArguments()) args.add(eval(a, c));
        Val a0 = args.isEmpty() ? null : args.getFirst();
        Val a1 = args.size() > 1 ? args.get(1) : null;

        if (name.equals("super") || name.equals("this")) manager(name, m.getArguments(), args, c);

        // Raíces: getConfig() y los archivos con nombre fijo.
        if (args.isEmpty() && name.equals("getConfig")) return new Node("file:" + c.cls.module + ":config.yml", List.of());
        if (name.equals("getConfig") && a0 instanceof Lits l && l.values.getFirst().endsWith(".yml")) {
            return new Node("file:" + c.cls.module + ":" + l.values.getFirst(), List.of());
        }
        if (name.startsWith("load") || name.startsWith("read") || name.startsWith("open")) {
            String f = a0 instanceof FileRef r ? r.name : a0 instanceof Lits l ? l.values.getFirst() : null;
            if (f != null && f.endsWith(".yml") && resolveMethod(name, recvText, recv, args.size(), c).isEmpty()) {
                return new Node("file:" + c.cls.module + ":" + f, List.of());
            }
        }
        if (name.equals("register") && a0 instanceof Lits type && args.size() == 2 && a1 instanceof Lam lam) {
            if (type.values.getFirst().matches("[A-Z][A-Z0-9_]+")) {
                List<Val> bound = new ArrayList<>();
                bound.add(new Node("action:" + c.cls.module + ":" + type.values.getFirst(), List.of()));
                apply(lam, bound, c);
                rawFact("action:" + c.cls.module + ":" + type.values.getFirst(), List.of());
            }
            return null;
        }

        if (recv instanceof Node n) {
            Val v = onNode(n, name, m, args, c);
            if (v != null) return v;
        }
        if (recv instanceof Key k) {
            if (SAME.contains(name)) return k;
            if (name.equals("equals") || name.equals("equalsIgnoreCase")) return null;
        }
        if (recv instanceof Entries && (SAME.contains(name))) return recv;
        if (recv instanceof Entry en) {
            if (name.equals("getKey")) return new Key(en.of);
            if (name.equals("getValue")) return en.of.child("*");
        }
        if (recv instanceof Lits l) {
            if (a0 instanceof Node n && (name.equals("contains") || name.startsWith("equals") || name.equals("containsKey"))) {
                fact(n, c).values.addAll(l.values);
                return null;
            }
            if (SAME.contains(name)) return l;
        }
        if ((name.equals("of") || name.equals("asList")) && Set.of("Set", "List", "Arrays").contains(recvText)
                && !args.isEmpty() && args.stream().allMatch(x -> x instanceof Lits)) {
            return new Lits(args.stream().map(Extract::text).toList());
        }
        if (Set.of("Objects", "Optional", "String", "List", "Set", "Map", "Collections", "Arrays").contains(recvText)
                && Set.of("requireNonNull", "requireNonNullElse", "ofNullable", "of", "valueOf", "copyOf", "unmodifiableList").contains(name)) {
            return a0 instanceof Node || a0 instanceof Key ? a0 : null;
        }

        if (sink(name, recvText, args, c)) return a0;

        // Métodos del propio repo: se entra en ellos con lo que se sabe de sus argumentos.
        boolean useful = args.stream().anyMatch(Extract::useful) || recv instanceof Obj && useful(recv)
                || (recvText.isEmpty() || recvText.equals("this")) && c.self.values().stream().anyMatch(Extract::useful);
        Val out = null;
        if (useful && c.depth < 14) {
            for (Object[] km : resolveMethod(name, recvText, recv, args.size(), c)) {
                Clazz k = (Clazz) km[0];
                MethodTree mt = (MethodTree) km[1];
                if (mt.getBody() == null) continue;
                Map<String, Val> self = recv instanceof Obj o ? o.fields : recvText.isEmpty() || recvText.equals("this") ? c.self : Map.of();
                String memo = k.id() + "#" + name + System.identityHashCode(mt) + args + self + c.cases;
                Val got;
                if (MEMO.containsKey(memo)) got = MEMO.get(memo);
                else {
                    MEMO.put(memo, null);
                    Ctx in = enter(k, mt, args, c, self);
                    run(mt.getBody(), in);
                    got = in.ret;
                    MEMO.put(memo, got);
                }
                // Un método estático de un enum que recibe el texto y devuelve ese enum es su conversor.
                if (k.enumConstants != null && a0 instanceof Node n && String.valueOf(mt.getReturnType()).contains(k.name)) {
                    fact(n, c).enums.add(k.id());
                }
                if (out == null) out = got;
            }
        }
        if (out == null) for (Val a : args) if (a instanceof Lam l) apply(l, List.of(), c);
        return out;
    }

    static void apply(Lam lam, List<Val> bound, Ctx c) {
        applyRet(lam, bound, c);
    }

    static Val applyRet(Lam lam, List<Val> bound, Ctx c) {
        Ctx in = new Ctx();
        in.cls = lam.ctx.cls;
        in.depth = c.depth + 1;
        in.self = lam.ctx.self;
        in.cases = new HashMap<>(c.cases);
        in.env = new HashMap<>(lam.ctx.env);
        in.types = new HashMap<>(lam.ctx.types);
        if (in.depth > 16) return null;
        int i = 0;
        for (VariableTree p : lam.tree.getParameters()) {
            String n = p.getName().toString();
            in.types.put(n, "var");
            if (i < bound.size() && bound.get(i) != null) in.env.put(n, bound.get(i));
            else in.env.remove(n);
            i++;
        }
        if (lam.tree.getBody() instanceof ExpressionTree e) return eval(e, in);
        run(lam.tree.getBody(), in);
        return in.ret;
    }

    static List<Object[]> resolveMethod(String name, String recvText, Val recv, int arity, Ctx c) {
        List<Clazz> where = new ArrayList<>();
        if (recv instanceof Obj o) {
            Clazz k = CLASSES.getOrDefault(o.cls.substring(o.cls.indexOf(':') + 1), List.of()).stream()
                    .filter(x -> x.id().equals(o.cls)).findFirst().orElse(null);
            if (k != null) where.add(k);
        } else if (recvText.isEmpty() || recvText.equals("this") || recvText.equals("super")) {
            for (Clazz k = c.cls; k != null; k = k.outer) {
                where.add(k);
                Tree sup = k.tree.getExtendsClause();
                if (sup != null && resolve(sup.toString(), k) != null) where.add(resolve(sup.toString(), k));
            }
            for (ImportTree i : c.cls.unit.getImports()) if (i.isStatic() && i.getQualifiedIdentifier().toString().endsWith("." + name)) {
                String q = i.getQualifiedIdentifier().toString();
                Clazz k = resolve(q.substring(0, q.lastIndexOf('.')), c.cls);
                if (k != null) where.add(k);
            }
        } else {
            String t = c.types.get(recvText);
            if (t == null) for (Clazz k = c.cls; k != null && t == null; k = k.outer) {
                if (k.fields.containsKey(recvText)) t = String.valueOf(k.fields.get(recvText).getType());
            }
            Clazz k = resolve(t != null ? t : recvText.matches("[A-Za-z_.]+") ? recvText : null, c.cls);
            if (k != null) where.add(k);
        }
        List<Object[]> out = new ArrayList<>();
        for (Clazz k : where) {
            for (MethodTree mt : k.methods.getOrDefault(name, List.of())) {
                if (mt.getParameters().size() == arity) out.add(new Object[]{k, mt});
            }
            if (!out.isEmpty()) break;
        }
        return out;
    }

    /** Conversores: Integer.parseInt(x), Material.matchMaterial(x), MiEnum.valueOf(x), Registry.SOUND.get(x)… */
    static boolean sink(String name, String recv, List<Val> args, Ctx c) {
        Val target = null;
        for (Val a : args) if (a instanceof Node || a instanceof Key) { target = a; break; }
        if (target == null) return false;
        String simple = simple(recv);
        if (recv.contains("Registry.")) return add(target, "bukkit:Registry." + simple, c);
        String type = switch (simple + "." + name) {
            case "Integer.parseInt", "Integer.valueOf", "Long.parseLong", "Long.valueOf" -> "int";
            case "Double.parseDouble", "Double.valueOf", "Float.parseFloat", "Float.valueOf" -> "number";
            case "Boolean.parseBoolean", "Boolean.valueOf" -> "boolean";
            case "DurationParser.parseMillis", "DurationParser.parseTicks" -> "duration";
            case "NamespacedKey.fromString", "NamespacedKey.minecraft", "Key.key" -> "key";
            case "ComponentUtils.parse" -> "text";
            default -> null;
        };
        if (type != null) {
            if (target instanceof Node n) {
                fact(n, c).types.add(type);
                // Se convierte desde texto: entre comillas también vale.
                if (Set.of("int", "number", "boolean").contains(type)) fact(n, c).types.add("q");
            }
            return true;
        }
        if (name.equals("valueOf") || name.equals("matchMaterial") || name.equals("getMaterial") || name.equals("getByName")
                || name.equals("getByKey") || name.equals("fromName") || name.equals("getIfPresent")) {
            if (simple.equals("Enum") && args.getFirst() instanceof Cls k) return add(target, enumId(k.name, c), c);
            Clazz k = simple.isEmpty() ? c.cls : resolve(recv, c.cls);
            if (k != null && k.enumConstants != null) return add(target, k.id(), c);
            if (k == null && !simple.isEmpty() && Character.isUpperCase(simple.charAt(0)) && !simple.equals("String")) {
                return add(target, "bukkit:" + simple, c);
            }
        }
        for (Val a : args) if (a instanceof Cls k && (name.toLowerCase().contains("enum") || resolve(k.name, c.cls) != null
                && resolve(k.name, c.cls).enumConstants != null)) add(target, enumId(k.name, c), c);
        return false;
    }

    static String enumId(String name, Ctx c) {
        Clazz k = resolve(name, c.cls);
        return k != null ? k.id() : "bukkit:" + simple(name);
    }

    static boolean add(Val target, String id, Ctx c) {
        if (target instanceof Node n) fact(n, c).enums.add(id);
        else if (target instanceof Key k) fact(k.of, c).keyEnums.add(id);
        return true;
    }

    static Val onNode(Node n, String name, MethodInvocationTree m, List<Val> args, Ctx c) {
        Val a0 = args.isEmpty() ? null : args.getFirst();
        if (name.equals("getKeys") || name.equals("keySet")) { fact(n, c).types.add("map"); return new Key(n); }
        if (name.equals("getValues") || name.equals("entrySet")) { fact(n, c).types.add("map"); return new Entries(n); }
        if (name.equals("values") && args.isEmpty()) { fact(n, c).types.add("map"); return null; }
        if (name.equals("forEach") && a0 instanceof Lam l) {
            if (l.tree.getParameters().size() == 2) { fact(n, c).types.add("map"); apply(l, List.of(new Key(n), n.child("*")), c); }
            else apply(l, Arrays.asList(element(n, c)), c);
            return n;
        }
        if (Set.of("map", "flatMap", "anyMatch", "allMatch", "noneMatch", "mapToInt", "mapToDouble", "ifPresent", "computeIfAbsent").contains(name)) {
            if (a0 instanceof Lam l) applyRet(l, Arrays.asList(n.child("[]")), c);
            else if (m.getArguments().getFirst() instanceof MemberReferenceTree r) reference(r, n.child("[]"), c);
            return null;
        }
        if (name.equals("equalsIgnoreCase") || name.equals("equals")) {
            if (a0 instanceof Lits l) fact(n, c).values.addAll(l.values);
            return null;
        }
        if (name.equals("filter") && a0 instanceof Lam l) { apply(l, Arrays.asList(n.child("[]")), c); return n; }
        if (SAME.contains(name)) return n;
        if (args.isEmpty()) {
            if (n.root.startsWith("obj:") && n.path.isEmpty()) return name.equals("params") || name.equals("data") ? n : n.child(name);
            return null;
        }

        // Lectura con clave: getX("clave"[, defecto]), get(clave), param("clave", defecto)…
        String key = a0 instanceof Lits l && l.values.size() == 1 ? l.values.getFirst() : a0 instanceof Key ? "*" : null;
        if (key == null) {
            if (name.startsWith("get") && !name.equals("getOrDefault") || name.startsWith("is") || name.equals("contains")) key = "*";
            else return null;
        }
        if (name.equals("set") || name.equals("put") || name.equals("split") || name.equals("startsWith") || name.equals("endsWith")
                || name.equals("matches") || name.equals("indexOf") || name.equals("addDefault") || name.equals("remove")
                || name.equals("createSection") || name.equals("charAt") || name.equals("concat")) return null;
        Node child = n.child(key);
        if (name.equals("contains") || name.equals("isSet") || name.equals("containsKey")) {
            if (key.matches("[A-Za-z*][A-Za-z0-9_.*-]*")) fact(child, c);
            return null;
        }
        if (!key.matches("[A-Za-z*][A-Za-z0-9_.*-]*")) return null;
        Fact f = fact(child, c);
        String lower = name.toLowerCase(Locale.ROOT);
        if (name.equals("getConfigurationSection") || name.equals("isConfigurationSection")) f.types.add("object");
        else if (name.equals("getStringList")) f.types.add("strings");
        else if (name.equals("getMapList")) f.types.add("objects");
        else if (lower.contains("list")) f.types.add("list");
        else if (lower.contains("boolean") || lower.contains("bool")) f.types.add("boolean");
        else if (lower.contains("double") || lower.contains("float") || lower.contains("number") || lower.contains("decimal")) f.types.add("number");
        else if (lower.contains("int") && !lower.contains("print") || lower.contains("long")) f.types.add("int");
        else if (lower.contains("string") || lower.equals("param")) f.types.add("string");
        if (m.getArguments().size() > 1 && f.def == null) {
            ExpressionTree d = m.getArguments().get(1);
            if (d instanceof LiteralTree l && l.getValue() != null) f.def = String.valueOf(l.getValue());
            else if (d instanceof UnaryTree u && u.getExpression() instanceof LiteralTree l) f.def = "-" + l.getValue();
        }
        if (name.startsWith("is")) return null;
        return child;
    }

    static void reference(MemberReferenceTree r, Val arg, Ctx c) {
        String owner = r.getQualifierExpression().toString(), name = r.getName().toString();
        if (sink(name, owner, List.of(arg), c)) return;
        for (Object[] km : resolveMethod(name, owner.equals("this") ? "" : owner, null, 1, c)) {
            MethodTree mt = (MethodTree) km[1];
            if (mt.getBody() == null || c.depth > 12) continue;
            Ctx in = enter((Clazz) km[0], mt, List.of(arg), c, c.self);
            run(mt.getBody(), in);
        }
    }

    // ---------- salida ----------

    static void write(Path out) throws IOException {
        StringBuilder b = new StringBuilder("{\n\"roots\":{");
        boolean[] first = {true};
        FACTS.forEach((root, facts) -> {
            b.append(first[0] ? "\n" : ",\n").append(q(root)).append(":{");
            first[0] = false;
            b.append(facts.entrySet().stream().map(e -> {
                Fact f = e.getValue();
                List<String> parts = new ArrayList<>();
                if (!f.types.isEmpty()) parts.add("\"t\":" + arr(f.types));
                if (!f.enums.isEmpty()) parts.add("\"e\":" + arr(f.enums));
                if (!f.keyEnums.isEmpty()) parts.add("\"k\":" + arr(f.keyEnums));
                if (!f.values.isEmpty()) parts.add("\"v\":" + arr(f.values));
                if (f.def != null) parts.add("\"d\":" + q(f.def));
                return q(e.getKey()) + ":{" + String.join(",", parts) + "}";
            }).collect(Collectors.joining(","))).append("}");
        });
        b.append("},\n\"enums\":{");
        b.append(CLASSES.values().stream().flatMap(List::stream).filter(c -> c.enumConstants != null && !c.enumConstants.isEmpty())
                .sorted(Comparator.comparing(Clazz::id)).map(c -> q(c.id()) + ":" + arr(c.enumConstants))
                .distinct().collect(Collectors.joining(",\n")));
        b.append("},\n\"managers\":[").append(MANAGERS.stream().map(a -> arr(List.of(a))).distinct().collect(Collectors.joining(",\n")));
        b.append("],\n\"required\":{").append(REQUIRED.entrySet().stream().map(e -> q(e.getKey()) + ":" + arr(e.getValue())).collect(Collectors.joining(",\n")));
        b.append("},\n\"literals\":{").append(LITERALS.entrySet().stream().map(e -> q(e.getKey()) + ":" + arr(e.getValue())).collect(Collectors.joining(",\n")));
        b.append("}}\n");
        Files.writeString(out, b);
    }

    static String arr(Collection<String> l) { return l.stream().map(Extract::q).collect(Collectors.joining(",", "[", "]")); }

    static String q(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (char ch : s.toCharArray()) {
            if (ch == '"' || ch == '\\') b.append('\\').append(ch);
            else if (ch < 32) b.append(String.format("\\u%04x", (int) ch));
            else b.append(ch);
        }
        return b.append('"').toString();
    }
}
