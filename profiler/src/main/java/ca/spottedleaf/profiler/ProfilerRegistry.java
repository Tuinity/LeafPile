package ca.spottedleaf.profiler;

import java.util.Arrays;
import java.util.concurrent.ConcurrentHashMap;

public final class ProfilerRegistry {

    // volatile required to ensure correct publishing when resizing
    private volatile ProfilerEntry[] typesById = new ProfilerEntry[16];
    private int totalEntries;
    private final ConcurrentHashMap<String, ProfilerEntry> nameToEntry = new ConcurrentHashMap<>();

    public ProfilerRegistry() {}

    public ProfilerEntry getById(final int id) {
        final ProfilerEntry[] entries = this.typesById;

        return id < 0 || id >= entries.length ? null : entries[id];
    }

    public ProfilerEntry getByName(final String name) {
        return this.nameToEntry.get(name);
    }

    private static int getIdChecked(final ProfilerEntry entry, final ProfileType type) {
        if (entry.type != type) {
            throw new IllegalStateException("Entry \"" + entry.name + "\" is a " + entry.type + ", not a " + type);
        }
        return entry.id;
    }

    public int getOrCreateType(final ProfileType type, final String name) {
        ProfilerEntry entry = this.nameToEntry.get(name);
        if (entry != null) {
            return getIdChecked(entry, type);
        }
        synchronized (this) {
            entry = this.nameToEntry.get(name);
            if (entry != null) {
                return getIdChecked(entry, type);
            }
            return this.createType(type, name);
        }
    }

    public int getOrCreateTimer(final String name) {
        return this.getOrCreateType(ProfileType.TIMER, name);
    }

    public int getOrCreateCounter(final String name) {
        return this.getOrCreateType(ProfileType.COUNTER, name);
    }

    public int createType(final ProfileType type, final String name) {
        synchronized (this) {
            final ProfilerEntry prev = this.nameToEntry.get(name);

            if (prev != null) {
                throw new IllegalStateException("Entry already exists: " + prev);
            }

            final int id = this.totalEntries++;

            final ProfilerEntry ret = new ProfilerEntry(type, name, id);

            ProfilerEntry[] entries = this.typesById;

            if (id >= entries.length) {
                this.typesById = entries = Arrays.copyOf(entries, entries.length * 2);
            }

            // should be opaque, but I don't think that matters here.
            entries[id] = ret;

            // must be last: once the name is visible, other threads may retrieve the id and invoke getById
            this.nameToEntry.put(name, ret);

            return id;
        }
    }

    public static enum ProfileType {
        COUNTER, TIMER;
    }

    public static record ProfilerEntry(ProfileType type, String name, int id) {}
}
