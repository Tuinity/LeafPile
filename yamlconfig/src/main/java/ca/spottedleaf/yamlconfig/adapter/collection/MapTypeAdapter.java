package ca.spottedleaf.yamlconfig.adapter.collection;

import ca.spottedleaf.yamlconfig.adapter.TypeAdapter;
import ca.spottedleaf.yamlconfig.adapter.TypeAdapterRegistry;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.LinkedHashMap;
import java.util.Map;

public class MapTypeAdapter extends TypeAdapter<Map<Object, Object>, Map<String, Object>> {

    public static final MapTypeAdapter INSTANCE = new MapTypeAdapter();

    private static String serializedKeyToString(final Object key) {
        if (key instanceof String string) {
            return string;
        }
        if (key instanceof Number || key instanceof Boolean) {
            return key.toString();
        }
        throw new IllegalArgumentException("Map key must serialize to a string, number, or boolean: " + (key == null ? null : key.getClass()));
    }

    protected LinkedHashMap<String, Object> sortMap(final LinkedHashMap<String, Object> map) {
        return map;
    }

    @Override
    public final Map<Object, Object> deserialize(final TypeAdapterRegistry registry, final Object input, final Type type) {
        if (!(type instanceof ParameterizedType parameterizedType)) {
            throw new IllegalArgumentException("Collection field must specify generic type");
        }
        final Type keyType = parameterizedType.getActualTypeArguments()[0];
        final Type valueType = parameterizedType.getActualTypeArguments()[1];

        if (input instanceof Map<?,?>  mapInput) {
            // the yaml parser may resolve unquoted keys to non-string types (i.e. numbers or booleans), so
            // only use the string form for sorting and let the key type's adapter handle the parsed key
            final LinkedHashMap<String, Object> entriesByName = new LinkedHashMap<>(mapInput.size());
            for (final Map.Entry<?, ?> entry : mapInput.entrySet()) {
                if (entry.getKey() == null) {
                    throw new IllegalArgumentException("Map key may not be null");
                }
                if (entry.getValue() == null) {
                    // treat as not set, same as fields
                    continue;
                }
                entriesByName.put((String)registry.deserialize(entry.getKey(), String.class), entry);
            }

            final LinkedHashMap<String, Object> sorted = this.sortMap(entriesByName);

            final LinkedHashMap<Object, Object> ret = new LinkedHashMap<>(sorted.size());

            for (final Object sortedEntry : sorted.values()) {
                final Map.Entry<?, ?> entry = (Map.Entry<?, ?>)sortedEntry;
                final Object key = entry.getKey();
                final Object value = entry.getValue();

                final Object deserializedKey = registry.deserialize(key, keyType);
                final Object deserializedValue = registry.deserialize(value, valueType);

                ret.put(deserializedKey, deserializedValue);
            }

            return ret;
        }

        throw new IllegalArgumentException("Not a map type: " + input.getClass());
    }

    @Override
    public final Map<String, Object> serialize(final TypeAdapterRegistry registry, final Map<Object, Object> value, final Type type) {
        final LinkedHashMap<String, Object> ret = new LinkedHashMap<>(value.size());

        final Type keyType = type instanceof ParameterizedType parameterizedType ? parameterizedType.getActualTypeArguments()[0] : null;
        final Type valueType = type instanceof ParameterizedType parameterizedType ? parameterizedType.getActualTypeArguments()[1] : null;

        for (final Map.Entry<Object, Object> entry : value.entrySet()) {
            final Object key = entry.getKey();
            final Object val = entry.getValue();

            if (key == null) {
                throw new IllegalArgumentException("Map key may not be null");
            }
            if (val == null) {
                // treat as not set, same as fields
                continue;
            }

            final String serializedKey = serializedKeyToString(registry.serialize(key, keyType));
            final Object serializedVal = registry.serialize(val, valueType);

            ret.put(serializedKey, serializedVal);
        }

        return this.sortMap(ret);
    }
}
