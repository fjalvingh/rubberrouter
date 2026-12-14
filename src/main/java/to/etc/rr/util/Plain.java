package to.etc.rr.util;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Plain data written to a stream and read back: records, lists, sets, maps, arrays, boxed numbers,
 * strings, enums, and objects of other classes field by field. What a checkpoint of a run holds.
 *
 * <p>Each object is written where it stands, as a tree: no table of the objects written is kept, so
 * writing takes next to no memory however large the data (a routing of a large board holds tens of
 * millions of small records). The price: an object reached twice is written twice and read back as
 * two, and a cycle never ends. What is written must be a tree, or one whose shared parts may come
 * back apart.
 *
 * <p>A map or set comes back of the kind it was (hash, linked, tree; unmodifiable stays
 * unmodifiable), its entries put in the order they were written, which is the order they were
 * iterated. A tree map or set must have the natural order (a comparator cannot be written).
 * Transient and static fields are not written; an object of another class is made without running
 * a constructor, and its fields are set.
 *
 * <p>The first time a record or other class is written its fields are named, so data written by
 * another version of the program reads back by name: a field the data has and the class no longer
 * has is dropped, one the class has and the data has not is left at its default (null, zero, false);
 * {@link In#changes()} says which. An enum constant goes by its name.
 */
public final class Plain {
  private Plain() {}

  private static final byte NULL = 0;
  private static final byte INT = 1;
  private static final byte LONG = 2;
  private static final byte DOUBLE = 3;
  private static final byte BOOL = 4;
  private static final byte STRING = 5;
  private static final byte INTS = 6;
  private static final byte DOUBLES = 7;
  private static final byte LONGS = 8;
  private static final byte BOOLS = 9;
  private static final byte ARRAY = 10;
  private static final byte LIST = 11;
  private static final byte MAP = 12;
  private static final byte SET = 13;
  private static final byte RECORD = 14;
  private static final byte ENUM = 15;
  private static final byte OBJECT = 16;
  private static final byte FLOAT = 17;
  private static final byte SHORT = 18;
  private static final byte BYTE = 19;
  private static final byte CHAR = 20;
  private static final byte BYTES = 21;

  // kinds of collection
  private static final byte HASH = 0;
  private static final byte LINKED = 1;
  private static final byte SORTED = 2;
  private static final byte FIXED = 3; // List.of, Set.of, Map.of and their copies
  private static final byte UNMODIFIABLE = 4; // Collections.unmodifiable*: read back over a linked one

  /** A writer: the classes it has named, so each name is written once. */
  public static final class Out {
    private final DataOutput out;
    private final Map<Class<?>, Integer> named = new HashMap<>();
    private final Set<Class<?>> described = new HashSet<>();

    public Out(DataOutput out) {
      this.out = out;
    }

    public DataOutput data() {
      return out;
    }

    public void write(Object o) throws IOException {
      switch (o) {
        case null -> out.writeByte(NULL);
        case Integer i -> {
          out.writeByte(INT);
          out.writeInt(i);
        }
        case Double d -> {
          out.writeByte(DOUBLE);
          out.writeDouble(d);
        }
        case Long l -> {
          out.writeByte(LONG);
          out.writeLong(l);
        }
        case Boolean b -> {
          out.writeByte(BOOL);
          out.writeBoolean(b);
        }
        case String s -> {
          out.writeByte(STRING);
          string(s);
        }
        case int[] a -> {
          out.writeByte(INTS);
          out.writeInt(a.length);
          for (int v : a) {
            out.writeInt(v);
          }
        }
        case double[] a -> {
          out.writeByte(DOUBLES);
          out.writeInt(a.length);
          for (double v : a) {
            out.writeDouble(v);
          }
        }
        case long[] a -> {
          out.writeByte(LONGS);
          out.writeInt(a.length);
          for (long v : a) {
            out.writeLong(v);
          }
        }
        case boolean[] a -> {
          out.writeByte(BOOLS);
          out.writeInt(a.length);
          for (boolean v : a) {
            out.writeBoolean(v);
          }
        }
        case byte[] a -> {
          out.writeByte(BYTES);
          out.writeInt(a.length);
          out.write(a);
        }
        case Float f -> {
          out.writeByte(FLOAT);
          out.writeFloat(f);
        }
        case Short s -> {
          out.writeByte(SHORT);
          out.writeShort(s);
        }
        case Byte b -> {
          out.writeByte(BYTE);
          out.writeByte(b);
        }
        case Character c -> {
          out.writeByte(CHAR);
          out.writeChar(c);
        }
        case Enum<?> e -> {
          out.writeByte(ENUM);
          type(e.getDeclaringClass());
          string(e.name());
        }
        case List<?> l -> {
          out.writeByte(LIST);
          out.writeByte(listKind(l));
          out.writeInt(l.size());
          for (Object v : l) {
            write(v);
          }
        }
        case Set<?> s -> {
          out.writeByte(SET);
          out.writeByte(setKind(s));
          out.writeInt(s.size());
          for (Object v : s) {
            write(v);
          }
        }
        case Map<?, ?> m -> {
          out.writeByte(MAP);
          out.writeByte(mapKind(m));
          out.writeInt(m.size());
          for (var e : m.entrySet()) {
            write(e.getKey());
            write(e.getValue());
          }
        }
        case Record r -> {
          out.writeByte(RECORD);
          type(r.getClass());
          describe(r.getClass());
          for (Method m : Shape.of(r.getClass()).accessors) {
            write(get(m, r));
          }
        }
        default -> {
          Class<?> c = o.getClass();
          if (c.isArray()) {
            out.writeByte(ARRAY);
            type(c.getComponentType());
            int n = Array.getLength(o);
            out.writeInt(n);
            for (int i = 0; i < n; i++) {
              write(Array.get(o, i));
            }
          } else if (o instanceof Collection<?>) {
            throw new IllegalArgumentException("a collection of a kind not written: " + c.getName());
          } else {
            out.writeByte(OBJECT);
            fields(o);
          }
        }
      }
    }

    /** The fields of {@code o}, after its class, as {@link In#fields} reads them. */
    public void fields(Object o) throws IOException {
      type(o.getClass());
      describe(o.getClass());
      for (Field f : Shape.of(o.getClass()).fields) {
        try {
          Class<?> t = f.getType();
          if (t == int.class) {
            out.writeInt(f.getInt(o));
          } else if (t == double.class) {
            out.writeDouble(f.getDouble(o));
          } else if (t == boolean.class) {
            out.writeBoolean(f.getBoolean(o));
          } else if (t == long.class) {
            out.writeLong(f.getLong(o));
          } else if (t == float.class) {
            out.writeFloat(f.getFloat(o));
          } else if (t == short.class) {
            out.writeShort(f.getShort(o));
          } else if (t == byte.class) {
            out.writeByte(f.getByte(o));
          } else if (t == char.class) {
            out.writeChar(f.getChar(o));
          } else {
            write(f.get(o));
          }
        } catch (IllegalAccessException e) {
          throw new IllegalStateException(e);
        }
      }
    }

    private void string(String s) throws IOException {
      byte[] b = s.getBytes(StandardCharsets.UTF_8);
      out.writeInt(b.length);
      out.write(b);
    }

    /** The names and kinds of {@code c}'s fields (a record's components), the first time. */
    private void describe(Class<?> c) throws IOException {
      if (!described.add(c)) {
        return;
      }
      Shape sh = Shape.of(c);
      out.writeInt(sh.names.length);
      for (int i = 0; i < sh.names.length; i++) {
        string(sh.names[i]);
        out.writeChar(sh.kinds[i]);
      }
    }

    private void type(Class<?> c) throws IOException {
      Integer at = named.get(c);
      if (at != null) {
        out.writeInt(at);
        return;
      }
      named.put(c, named.size());
      out.writeInt(-1);
      string(c.getName());
    }
  }

  /** A reader of what an {@link Out} wrote. */
  public static final class In {
    private final DataInput in;
    private final List<Class<?>> named = new ArrayList<>();
    private final Map<Class<?>, int[]> layouts = new HashMap<>();
    private final Map<Class<?>, char[]> kinds = new HashMap<>();
    private final List<String> changes = new ArrayList<>();

    public In(DataInput in) {
      this.in = in;
    }

    /**
     * Where the data and the program's classes differ (data of another version of the program):
     * the fields dropped and the fields left at their default. Empty if they are alike.
     */
    public List<String> changes() {
      return changes;
    }

    /**
     * Reads {@code c}'s description the first time: for each field the data has, where it goes in
     * the class ({@code -1}: dropped).
     */
    private int[] layout(Class<?> c) throws IOException {
      int[] at = layouts.get(c);
      if (at != null) {
        return at;
      }
      Shape sh = Shape.of(c);
      int n = in.readInt();
      at = new int[n];
      char[] k = new char[n];
      boolean[] found = new boolean[sh.names.length];
      for (int i = 0; i < n; i++) {
        String name = string();
        k[i] = in.readChar();
        at[i] = -1;
        for (int j = 0; j < sh.names.length; j++) {
          if (sh.names[j].equals(name)) {
            if (sh.kinds[j] != k[i]) {
              throw new IOException("the field " + name + " of " + c.getName() + " is of another type in the data");
            }
            at[i] = j;
            found[j] = true;
          }
        }
        if (at[i] < 0) {
          changes.add(c.getName() + ": " + name + " in the data, not in the program: dropped");
        }
      }
      for (int j = 0; j < found.length; j++) {
        if (!found[j]) {
          changes.add(c.getName() + ": " + sh.names[j] + " not in the data: left at its default");
        }
      }
      layouts.put(c, at);
      kinds.put(c, k);
      return at;
    }

    public DataInput data() {
      return in;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public Object read() throws IOException {
      byte tag = in.readByte();
      switch (tag) {
        case NULL:
          return null;
        case INT:
          return in.readInt();
        case DOUBLE:
          return in.readDouble();
        case LONG:
          return in.readLong();
        case BOOL:
          return in.readBoolean();
        case STRING:
          return string();
        case INTS: {
          int[] a = new int[in.readInt()];
          for (int i = 0; i < a.length; i++) {
            a[i] = in.readInt();
          }
          return a;
        }
        case DOUBLES: {
          double[] a = new double[in.readInt()];
          for (int i = 0; i < a.length; i++) {
            a[i] = in.readDouble();
          }
          return a;
        }
        case LONGS: {
          long[] a = new long[in.readInt()];
          for (int i = 0; i < a.length; i++) {
            a[i] = in.readLong();
          }
          return a;
        }
        case BOOLS: {
          boolean[] a = new boolean[in.readInt()];
          for (int i = 0; i < a.length; i++) {
            a[i] = in.readBoolean();
          }
          return a;
        }
        case BYTES: {
          byte[] a = new byte[in.readInt()];
          in.readFully(a);
          return a;
        }
        case FLOAT:
          return in.readFloat();
        case SHORT:
          return in.readShort();
        case BYTE:
          return in.readByte();
        case CHAR:
          return in.readChar();
        case ENUM: {
          Class<?> c = type();
          String name = string();
          for (Object e : c.getEnumConstants()) {
            if (((Enum<?>) e).name().equals(name)) {
              return e;
            }
          }
          throw new IOException("no " + name + " in " + c.getName());
        }
        case LIST: {
          byte kind = in.readByte();
          int n = in.readInt();
          List<Object> l = new ArrayList<>(n);
          for (int i = 0; i < n; i++) {
            l.add(read());
          }
          if (kind == FIXED) {
            return l.contains(null) ? Collections.unmodifiableList(l) : List.copyOf(l);
          }
          return kind == UNMODIFIABLE ? Collections.unmodifiableList(l) : l;
        }
        case SET: {
          byte kind = in.readByte();
          int n = in.readInt();
          Set<Object> s =
              switch (kind) {
                case HASH -> new HashSet<>();
                case SORTED -> new TreeSet<>();
                default -> new LinkedHashSet<>();
              };
          for (int i = 0; i < n; i++) {
            s.add(read());
          }
          if (kind == FIXED) {
            return Set.copyOf(s);
          }
          return kind == UNMODIFIABLE ? Collections.unmodifiableSet(s) : s;
        }
        case MAP: {
          byte kind = in.readByte();
          int n = in.readInt();
          Map<Object, Object> m =
              switch (kind) {
                case HASH -> new HashMap<>();
                case SORTED -> new TreeMap<>();
                default -> new LinkedHashMap<>();
              };
          for (int i = 0; i < n; i++) {
            Object k = read();
            m.put(k, read());
          }
          if (kind == FIXED) {
            return Map.copyOf(m);
          }
          return kind == UNMODIFIABLE ? Collections.unmodifiableMap(m) : m;
        }
        case RECORD: {
          Class<?> c = type();
          Shape sh = Shape.of(c);
          int[] at = layout(c);
          Object[] args = new Object[sh.accessors.length];
          for (int i = 0; i < args.length; i++) {
            args[i] = sh.blank(i);
          }
          for (int i = 0; i < at.length; i++) {
            Object v = read();
            if (at[i] >= 0) {
              args[at[i]] = v;
            }
          }
          try {
            return sh.canonical.newInstance(args);
          } catch (IllegalArgumentException e) {
            throw new IOException("a component of " + c.getName() + " is of another type in the data", e);
          } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("cannot make a " + c.getName(), e);
          }
        }
        case ARRAY: {
          Class<?> c = type();
          int n = in.readInt();
          Object a = Array.newInstance(c, n);
          for (int i = 0; i < n; i++) {
            Array.set(a, i, read());
          }
          return a;
        }
        case OBJECT: {
          Class<?> c = type();
          Object o = Shape.of(c).make();
          fields(c, o);
          return o;
        }
        default:
          throw new IOException("not a value written by Plain: tag " + tag);
      }
    }

    /**
     * Sets the fields of {@code o} to what {@link Out#fields} wrote; IOException if that was of
     * another class.
     */
    public void fields(Object o) throws IOException {
      Class<?> c = type();
      if (c != o.getClass()) {
        throw new IOException("the data holds a " + c.getName() + ", not a " + o.getClass().getName());
      }
      fields(c, o);
    }

    private void fields(Class<?> c, Object o) throws IOException {
      int[] at = layout(c);
      char[] k = kinds.get(c);
      Field[] fields = Shape.of(c).fields;
      for (int i = 0; i < at.length; i++) {
        Object v =
            switch (k[i]) {
              case 'I' -> in.readInt();
              case 'D' -> in.readDouble();
              case 'Z' -> in.readBoolean();
              case 'J' -> in.readLong();
              case 'F' -> in.readFloat();
              case 'S' -> in.readShort();
              case 'B' -> in.readByte();
              case 'C' -> in.readChar();
              default -> read();
            };
        if (at[i] >= 0) {
          try {
            fields[at[i]].set(o, v); // (a boxed value is unboxed into a field of a primitive type)
          } catch (IllegalArgumentException e) {
            throw new IOException("the field " + fields[at[i]].getName() + " of " + c.getName() + " is of another type in the data", e);
          } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
          }
        }
      }
    }

    private String string() throws IOException {
      byte[] b = new byte[in.readInt()];
      in.readFully(b);
      return new String(b, StandardCharsets.UTF_8);
    }

    private Class<?> type() throws IOException {
      int at = in.readInt();
      if (at >= 0) {
        return named.get(at);
      }
      String name = string();
      Class<?> c =
          switch (name) {
            case "int" -> int.class;
            case "double" -> double.class;
            case "long" -> long.class;
            case "boolean" -> boolean.class;
            case "float" -> float.class;
            case "short" -> short.class;
            case "byte" -> byte.class;
            case "char" -> char.class;
            default -> {
              try {
                yield Class.forName(name, false, Plain.class.getClassLoader());
              } catch (ClassNotFoundException e) {
                throw new IOException("a class of the data is not in this program: " + name, e);
              }
            }
          };
      named.add(c);
      return c;
    }
  }

  private static Object get(Method m, Object o) {
    try {
      return m.invoke(o);
    } catch (ReflectiveOperationException e) {
      throw new IllegalStateException(e);
    }
  }

  private static byte listKind(List<?> l) {
    String n = l.getClass().getName();
    if (n.startsWith("java.util.ImmutableCollections$")) {
      return FIXED;
    }
    if (n.startsWith("java.util.Collections$Unmodifiable")) {
      return UNMODIFIABLE;
    }
    if (l instanceof ArrayList<?> || n.equals("java.util.Arrays$ArrayList") || l instanceof java.util.LinkedList<?>) {
      return LINKED; // (read back as an ArrayList)
    }
    throw new IllegalArgumentException("a list of a kind not written: " + n);
  }

  private static byte setKind(Set<?> s) {
    String n = s.getClass().getName();
    if (n.startsWith("java.util.ImmutableCollections$")) {
      return FIXED;
    }
    if (n.startsWith("java.util.Collections$Unmodifiable")) {
      if (s instanceof SortedSet<?>) {
        throw new IllegalArgumentException("an unmodifiable sorted set is not written");
      }
      return UNMODIFIABLE;
    }
    if (s instanceof TreeSet<?> t) {
      if (t.comparator() != null) {
        throw new IllegalArgumentException("a tree set with a comparator is not written");
      }
      return SORTED;
    }
    if (s instanceof LinkedHashSet<?>) {
      return LINKED;
    }
    if (s instanceof HashSet<?>) {
      return HASH;
    }
    throw new IllegalArgumentException("a set of a kind not written: " + n);
  }

  private static byte mapKind(Map<?, ?> m) {
    String n = m.getClass().getName();
    if (n.startsWith("java.util.ImmutableCollections$")) {
      return FIXED;
    }
    if (n.startsWith("java.util.Collections$Unmodifiable")) {
      if (m instanceof SortedMap<?, ?>) {
        throw new IllegalArgumentException("an unmodifiable sorted map is not written");
      }
      return UNMODIFIABLE;
    }
    if (m instanceof TreeMap<?, ?> t) {
      if (t.comparator() != null) {
        throw new IllegalArgumentException("a tree map with a comparator is not written");
      }
      return SORTED;
    }
    if (m instanceof LinkedHashMap<?, ?>) {
      return LINKED;
    }
    if (m instanceof HashMap<?, ?>) {
      return HASH;
    }
    throw new IllegalArgumentException("a map of a kind not written: " + n);
  }

  /** What is known of a class: its record parts, or its fields, and how one is made. */
  private static final class Shape {
    private static final Map<Class<?>, Shape> SHAPES = new java.util.concurrent.ConcurrentHashMap<>();

    Method[] accessors = new Method[0];
    Constructor<?> canonical;
    Field[] fields = new Field[0];
    Constructor<?> bare;

    /** The fields' names (a record's components') and kinds: a primitive's letter, L for others. */
    String[] names = new String[0];
    char[] kinds = new char[0];

    private Class<?>[] types = new Class<?>[0];

    /** What component {@code i} of a record is when the data has none: null, zero, false. */
    Object blank(int i) {
      Class<?> t = types[i];
      if (!t.isPrimitive()) {
        return null;
      }
      return Array.get(Array.newInstance(t, 1), 0);
    }

    private static char kind(Class<?> t) {
      if (!t.isPrimitive()) {
        return 'L';
      }
      return t.descriptorString().charAt(0);
    }

    static Shape of(Class<?> c) {
      return SHAPES.computeIfAbsent(c, Shape::new);
    }

    private Shape(Class<?> c) {
      owner = c;
      if (c.isRecord()) {
        RecordComponent[] rc = c.getRecordComponents();
        accessors = new Method[rc.length];
        types = new Class<?>[rc.length];
        names = new String[rc.length];
        kinds = new char[rc.length];
        for (int i = 0; i < rc.length; i++) {
          accessors[i] = rc[i].getAccessor();
          accessors[i].setAccessible(true);
          types[i] = rc[i].getType();
          names[i] = rc[i].getName();
          kinds[i] = 'L'; // (a component is written as a value of its own, boxed)
        }
        try {
          canonical = c.getDeclaredConstructor(types);
          canonical.setAccessible(true);
        } catch (NoSuchMethodException e) {
          throw new IllegalStateException(e);
        }
        return;
      }
      if (c.isSynthetic() || c.isAnonymousClass() || c.isHidden()) {
        throw new IllegalArgumentException("not plain data: " + c.getName());
      }
      if (c.getName().startsWith("java.")) {
        throw new IllegalArgumentException("a class of Java not written: " + c.getName());
      }
      List<Field> all = new ArrayList<>();
      List<Class<?>> line = new ArrayList<>();
      for (Class<?> k = c; k != null && k != Object.class; k = k.getSuperclass()) {
        line.add(0, k);
      }
      for (Class<?> k : line) {
        for (Field f : k.getDeclaredFields()) {
          int mod = f.getModifiers();
          if (Modifier.isStatic(mod) || Modifier.isTransient(mod)) {
            continue;
          }
          f.setAccessible(true);
          all.add(f);
        }
      }
      fields = all.toArray(new Field[0]);
      names = new String[fields.length];
      kinds = new char[fields.length];
      for (int i = 0; i < fields.length; i++) {
        names[i] = fields[i].getDeclaringClass().getSimpleName() + "." + fields[i].getName();
        kinds[i] = kind(fields[i].getType());
      }
    }

    /** One made without running a constructor of its own (the fields are set after). */
    Object make() {
      try {
        if (bare == null) {
          bare = bare(fieldsClass());
        }
        return bare.newInstance();
      } catch (ReflectiveOperationException e) {
        throw new IllegalStateException(e);
      }
    }

    private final Class<?> owner;

    private Class<?> fieldsClass() {
      return owner;
    }

    private static Constructor<?> bare(Class<?> c) throws NoSuchMethodException {
      Constructor<?> root = Object.class.getDeclaredConstructor();
      @SuppressWarnings("removal")
      Constructor<?> made =
          sun.reflect.ReflectionFactory.getReflectionFactory().newConstructorForSerialization(c, root);
      return made;
    }
  }
}
