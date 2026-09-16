package com.nutcards.admin.service;

import com.nutcards.admin.entity.Bounty;
import com.nutcards.admin.repository.BountyRepository;
import com.nutcards.admin.util.CacheUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BountyService {

    private final BountyRepository repository;
    private final CacheUtil.ListCache<Bounty> cache = new CacheUtil.ListCache<>();
    private static final String ALL_KEY = "all";

    public List<Bounty> list() {
        return cache.getOrLoad(ALL_KEY, repository::findAllByOrderByIdDesc);
    }

    public Bounty get(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("赏金不存在: " + id));
    }

    /** 当前激活的赏金 */
    public Bounty active() {
        return list().stream().filter(b -> "ACTIVE".equals(b.getStatus())).findFirst().orElse(null);
    }

    public Bounty create(Bounty b) {
        if (b.getTitle() == null || b.getTitle().isBlank()) {
            throw new IllegalArgumentException("标题必填");
        }
        if (b.getStatus() == null) b.setStatus("DISABLED");
        Bounty saved = repository.save(b);
        cache.updateWhere(ALL_KEY, list -> {
            List<Bounty> next = new ArrayList<>(list);
            next.add(0, saved); // 新条目插入列表最前面（id 倒序）
            return next;
        });
        return saved;
    }

    public Bounty update(Long id, Bounty patch) {
        Bounty b = get(id);
        if (patch.getTitle() != null && !patch.getTitle().isBlank()) b.setTitle(patch.getTitle());
        if (patch.getSubtitle() != null) b.setSubtitle(patch.getSubtitle());
        if (patch.getReward() != null) b.setReward(patch.getReward());
        if (patch.getDescription() != null) b.setDescription(patch.getDescription());
        if (patch.getStatus() != null) b.setStatus(patch.getStatus());
        Bounty saved = repository.save(b);
        cache.updateWhere(ALL_KEY, list -> {
            List<Bounty> next = new ArrayList<>(list);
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
        repository.delete(get(id));
        cache.updateWhere(ALL_KEY, list -> {
            List<Bounty> next = new ArrayList<>(list);
            next.removeIf(b -> b.getId().equals(id));
            return next;
        });
    }
}
