package com.nutcards.admin.service;

import com.nutcards.admin.entity.SpotProduct;
import com.nutcards.admin.repository.SpotProductRepository;
import com.nutcards.admin.util.CacheUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SpotProductService {

    private final SpotProductRepository repository;
    private final CacheUtil.ListCache<SpotProduct> cache = new CacheUtil.ListCache<>();
    private static final String ALL_KEY = "all";

    public List<SpotProduct> listAll() {
        return cache.getOrLoad(ALL_KEY, repository::findAllByOrderByIdAsc);
    }

    public SpotProduct create(SpotProduct p) {
        if (p.getName() == null || p.getName().isBlank()) throw new IllegalArgumentException("物品名称必填");
        if (p.getPrice() < 0) throw new IllegalArgumentException("价格不能为负");
        if (p.getStatus() == null) p.setStatus("ACTIVE");
        SpotProduct saved = repository.save(p);
        cache.updateWhere(ALL_KEY, list -> {
            List<SpotProduct> next = new ArrayList<>(list);
            next.add(saved);
            return next;
        });
        return saved;
    }

    public SpotProduct update(Long id, SpotProduct patch) {
        SpotProduct p = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("物品不存在: " + id));
        if (patch.getName() != null && !patch.getName().isBlank()) p.setName(patch.getName());
        if (patch.getPrice() >= 0) p.setPrice(patch.getPrice());
        if (patch.getStatus() != null) p.setStatus(patch.getStatus());
        SpotProduct saved = repository.save(p);
        cache.updateWhere(ALL_KEY, list -> {
            List<SpotProduct> next = new ArrayList<>(list);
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
        repository.deleteById(id);
        cache.updateWhere(ALL_KEY, list -> {
            List<SpotProduct> next = new ArrayList<>(list);
            next.removeIf(p -> p.getId().equals(id));
            return next;
        });
    }
}
