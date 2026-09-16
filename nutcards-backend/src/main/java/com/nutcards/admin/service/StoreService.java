package com.nutcards.admin.service;

import com.nutcards.admin.entity.Store;
import com.nutcards.admin.repository.StoreRepository;
import com.nutcards.admin.util.CacheUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class StoreService {

    private final StoreRepository storeRepository;
    private final CacheUtil.ListCache<Store> cache = new CacheUtil.ListCache<>();

    private static final String ALL_KEY = "all";

    public List<Store> list() {
        return cache.getOrLoad(ALL_KEY, storeRepository::findAll);
    }

    public Store get(Long id) {
        return list().stream().filter(s -> s.getId().equals(id)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("门店不存在: " + id));
    }

    public Store save(Store store) {
        Store saved = storeRepository.save(store);
        cache.updateWhere(ALL_KEY, list -> {
            List<Store> next = new ArrayList<>(list);
            next.add(saved);
            return next;
        });
        return saved;
    }

    public Store update(Long id, Store store) {
        Store exist = get(id);
        if (store.getName() != null) exist.setName(store.getName());
        if (store.getAddress() != null) exist.setAddress(store.getAddress());
        if (store.getPhone() != null) exist.setPhone(store.getPhone());
        if (store.getHours() != null) exist.setHours(store.getHours());
        if (store.getStatus() != null) exist.setStatus(store.getStatus());
        Store saved = storeRepository.save(exist);
        cache.updateWhere(ALL_KEY, list -> {
            List<Store> next = new ArrayList<>(list);
            for (int i = 0; i < next.size(); i++) {
                if (next.get(i).getId().equals(id)) {
                    next.set(i, saved);
                    break;
                }
            }
            return next;
        });
        return saved;
    }

    public void delete(Long id) {
        storeRepository.deleteById(id);
        cache.updateWhere(ALL_KEY, list -> {
            List<Store> next = new ArrayList<>(list);
            next.removeIf(s -> s.getId().equals(id));
            return next;
        });
    }
}
