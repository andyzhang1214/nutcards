package com.nutcards.admin.service;

import com.nutcards.admin.entity.BountyLabel;
import com.nutcards.admin.repository.BountyLabelRepository;
import com.nutcards.admin.util.CacheUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BountyLabelService {

    private final BountyLabelRepository repository;
    private final CacheUtil.ListCache<BountyLabel> cache = new CacheUtil.ListCache<>();

    private static final String ALL_KEY = "all";

    public List<BountyLabel> listAll() {
        return cache.getOrLoad(ALL_KEY, repository::findAllByOrderByIdAsc);
    }

    public BountyLabel create(BountyLabel l) {
        if (l.getName() == null || l.getName().isBlank()) throw new IllegalArgumentException("标签名称必填");
        String name = l.getName().trim();
        if (repository.existsByName(name)) throw new IllegalArgumentException("标签已存在: " + name);
        l.setName(name);
        BountyLabel saved = repository.save(l);
        cache.updateWhere(ALL_KEY, list -> {
            List<BountyLabel> next = new ArrayList<>(list);
            next.add(saved);
            return next;
        });
        return saved;
    }

    public BountyLabel rename(Long id, BountyLabel patch) {
        BountyLabel l = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("标签不存在: " + id));
        if (patch.getName() != null && !patch.getName().isBlank()) {
            String name = patch.getName().trim();
            if (!name.equals(l.getName()) && repository.existsByName(name)) {
                throw new IllegalArgumentException("标签已存在: " + name);
            }
            l.setName(name);
        }
        BountyLabel saved = repository.save(l);
        cache.updateWhere(ALL_KEY, list -> {
            List<BountyLabel> next = new ArrayList<>(list);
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
            List<BountyLabel> next = new ArrayList<>(list);
            next.removeIf(l -> l.getId().equals(id));
            return next;
        });
    }
}
