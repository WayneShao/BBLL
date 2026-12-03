package com.xx.blbl.storage;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.RandomAccessFile;
import java.io.Serializable;
import java.util.HashMap;

/**
 * Legacy BBLL disk cache.
 *
 * <p>Direct port of the shipped {@code C5.c}. Entries live in
 * {@code <cacheDir>/BBLLCache} under the decimal {@link String#hashCode()} of
 * their key and hold Java-serialized values.</p>
 *
 * <p>Two on-disk formats are understood:</p>
 * <ul>
 *   <li>plain Java serialization, written by {@link #b(String, Serializable)}
 *       and {@link #c(String, byte[])};</li>
 *   <li>a legacy header {@code <13 digit createdMillis>-<ttlSeconds> <payload>},
 *       written by older releases. On read an expired header deletes the file
 *       and yields a miss; a live header is stripped before deserialization.</li>
 * </ul>
 *
 * <p>Instances are memoized per absolute directory and process id in
 * {@link #f731b}, so every reader and writer in a process shares one set of
 * size/count totals. Preserving that key (absolute path, no trailing
 * separator, {@code "_"} plus {@code Process.myPid()}) keeps existing cache
 * files and the shipped bookkeeping semantics intact.</p>
 */
public final class DiskCache {

    /** Memoized instances keyed by {@code <absolutePath>_<pid>}. */
    public static final HashMap<String, DiskCache> instances = new HashMap<String, DiskCache>();

    /**
     * Size/count bookkeeping shared by all reads and writes.
     *
     * <p>Named {@code a} to match the shipped field (JADX printed it as
     * {@code f732a}); {@code com.xx.blbl.ui.fragment.h} clears the cache through
     * {@code c5.d.m.a}.</p>
     */
    public final DiskCacheStore store;

    public DiskCache(File dir) {
        if (dir.exists() || dir.mkdirs()) {
            this.store = new DiskCacheStore(dir);
        } else {
            throw new RuntimeException("can't make dirs in " + dir.getAbsolutePath());
        }
    }

    /**
     * Reads the value stored under {@code key}.
     *
     * <p>Returns {@code null} when the entry is missing, expired or cannot be
     * deserialized. As in the shipped class, the entry is marked as recently
     * used <em>before</em> the existence check, so a miss still touches the
     * bookkeeping map instead of evicting live entries first.</p>
     */
    public final Object getObject(String key) {
        try {
            DiskCacheStore store = this.store;
            File file = new File(store.cacheDir, key.hashCode() + "");
            touch(store, file);
            if (!file.exists()) {
                return null;
            }
            byte[] data = readFully(file);
            if (expired(data)) {
                // Delete the expired entry and report the lookup as a miss.
                touch(store, file);
                file.delete();
                return null;
            }
            if (legacyPrefixed(data)) {
                data = slice(data, firstSpace(data) + 1, data.length);
            }
            return deserialize(data);
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    /** Serializes {@code value} and writes it under {@code key}. */
    public final void put(String key, Serializable value) {
        ObjectOutputStream out = null;
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            out = new ObjectOutputStream(bytes);
            out.writeObject(value);
            putBytes(key, bytes.toByteArray());
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }
    }

    /**
     * Writes a raw entry and registers it with the size/count bookkeeping.
     *
     * <p>The registration happens even when the write failed, exactly like the
     * shipped method: a failed write leaves a zero-length file that the
     * eviction logic can reclaim.</p>
     */
    public final void putBytes(String key, byte[] data) {
        DiskCacheStore store = this.store;
        File file = new File(store.cacheDir, key.hashCode() + "");
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(file);
            out.write(data);
            out.flush();
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
            DiskCacheStore.registerFile(store, file);
        }
    }

    /** Marks the entry as recently used, mirroring the shipped read path. */
    private static void touch(DiskCacheStore store, File file) {
        long now = System.currentTimeMillis();
        file.setLastModified(now);
        store.lastUsageDates.put(file, Long.valueOf(now));
    }

    private static byte[] readFully(File file) throws IOException {
        RandomAccessFile raf = new RandomAccessFile(file, "r");
        try {
            byte[] data = new byte[(int) raf.length()];
            raf.read(data);
            return data;
        } finally {
            try {
                raf.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    private static Object deserialize(byte[] data) {
        try {
            ByteArrayInputStream bytes = new ByteArrayInputStream(data);
            ObjectInputStream in = new ObjectInputStream(bytes);
            try {
                return in.readObject();
            } finally {
                try {
                    bytes.close();
                } catch (IOException e) {
                    e.printStackTrace();
                }
                try {
                    in.close();
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    /**
     * Legacy header check: longer than 15 bytes, {@code '-'} at index 13, and
     * the first space after index 14.
     */
    private static boolean legacyPrefixed(byte[] data) {
        if (data.length <= 15 || data[13] != '-') {
            return false;
        }
        return firstSpace(data) > 14;
    }

    private static int firstSpace(byte[] data) {
        for (int i = 0; i < data.length; i++) {
            if (data[i] == ' ') {
                return i;
            }
        }
        return -1;
    }

    /** True when a legacy header is present and {@code created + ttl} passed. */
    private static boolean expired(byte[] data) {
        if (!legacyPrefixed(data)) {
            return false;
        }
        String created = new String(slice(data, 0, 13));
        String ttl = new String(slice(data, 14, firstSpace(data)));
        while (created.startsWith("0")) {
            created = created.substring(1);
        }
        return System.currentTimeMillis()
                > Long.valueOf(ttl).longValue() * 1000L + Long.valueOf(created).longValue();
    }

    /** {@code Y6.b.e} copy helper: bytes in {@code [from, to)}. */
    private static byte[] slice(byte[] data, int from, int to) {
        int length = to - from;
        if (length < 0) {
            throw new IllegalArgumentException(from + " > " + to);
        }
        byte[] result = new byte[length];
        System.arraycopy(data, from, result, 0, Math.min(data.length - from, length));
        return result;
    }
}
