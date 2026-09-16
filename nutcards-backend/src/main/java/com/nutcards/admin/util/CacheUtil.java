package com.nutcards.admin.util;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * 手动缓存工具：替代 Spring @Cacheable/@CacheEvict，支持精确增删改。
 * 基于 ConcurrentHashMap，永不过期，只在显式 put/remove/clear 时变更。
 */
public final class CacheUtil {

    private CacheUtil() {}

    /** 列表缓存：按 key 存储不可变列表 */
    public static class ListCache<T> {
        private final ConcurrentHashMap<String, List<T>> map = new ConcurrentHashMap<>();

        public List<T> getOrLoad(String key, Supplier<List<T>> loader) {
            return map.computeIfAbsent(key, k -> {
                List<T> loaded = loader.get();
                return loaded == null ? Collections.emptyList() : Collections.unmodifiableList(loaded);
            });
        }

        /** 覆盖写入 */
        public void put(String key, List<T> list) {
            map.put(key, Collections.unmodifiableList(list));
        }

        /** 对已有缓存的列表原地修改（如增删改条目），仅 key 存在时执行 */
        public void updateWhere(String key, Function<List<T>, List<T>> updater) {
            map.computeIfPresent(key, (k, old) -> {
                List<T> updated = updater.apply(old);
                return Collections.unmodifiableList(updated);
            });
        }

        public void remove(String key) { map.remove(key); }
        public void clear() { map.clear(); }
    }

    /** 单对象缓存：按 key 存储 */
    public static class ObjectCache<T> {
        private final ConcurrentHashMap<String, T> map = new ConcurrentHashMap<>();

        public T getOrLoad(String key, Supplier<T> loader) {
            return map.computeIfAbsent(key, k -> loader.get());
        }

        public void put(String key, T value) { map.put(key, value); }
        public void remove(String key) { map.remove(key); }
        public void clear() { map.clear(); }
    }
}
