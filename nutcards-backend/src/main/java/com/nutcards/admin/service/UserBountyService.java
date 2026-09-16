package com.nutcards.admin.service;

import com.nutcards.admin.dto.LeaderboardGroup;
import com.nutcards.admin.dto.LeaderboardItem;
import com.nutcards.admin.entity.UserBounty;
import com.nutcards.admin.repository.BountyLabelRepository;
import com.nutcards.admin.repository.UserBountyRepository;
import com.nutcards.admin.util.CacheUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class UserBountyService {

    private final UserBountyRepository repository;
    private final BountyLabelRepository labelRepository;

    /** 排行榜缓存：key = period:label，写操作全清 */
    private final CacheUtil.ObjectCache<List<LeaderboardGroup>> leaderboardCache = new CacheUtil.ObjectCache<>();

    public List<UserBounty> listAll() {
        return repository.findAllByOrderByIdDesc();
    }

    /** 后台分页查询 */
    public com.nutcards.admin.dto.PageResult<UserBounty> listAllPaged(int page, int size) {
        int p = Math.max(page, 0);
        int s = Math.max(size, 1);
        org.springframework.data.domain.PageRequest pr =
            org.springframework.data.domain.PageRequest.of(p, s, org.springframework.data.domain.Sort.by("id").descending());
        org.springframework.data.domain.Page<UserBounty> pg = repository.findAll(pr);
        return new com.nutcards.admin.dto.PageResult<>(pg.getContent(), pg.getNumber(), pg.getSize(), pg.getTotalElements());
    }

    public List<UserBounty> byPhone(String phone) {
        return repository.findByPhoneOrderByIdDesc(phone);
    }

    /**
     * 排行榜：
     * - label 指定：只统计该标签（单组，标签名即组名）；
     * - 未指定 label 时：WEEK/MONTH/YEAR 按标签分组，ALL（默认）为所有标签总和（单组「全部」）。
     * 缓存 key = period大写:label（label 空时为空串）。
     */
    public List<LeaderboardGroup> leaderboardGrouped(String period, String label) {
        String cacheKey = (period == null || period.isBlank() ? "ALL" : period.trim().toUpperCase())
                + ":" + (label == null || label.isBlank() ? "" : label.trim());
        return leaderboardCache.getOrLoad(cacheKey, () -> doLeaderboard(period, label));
    }

    private List<LeaderboardGroup> doLeaderboard(String period, String label) {
        boolean overall = period == null || period.trim().equalsIgnoreCase("ALL");
        String filterLabel = (label == null || label.isBlank()) ? null : label.trim();
        LocalDateTime since = periodStart(period);
        List<UserBounty> rows = since == null ? repository.findAll() : repository.findAllByCreatedAtAfter(since);

        Map<String, String> names = new LinkedHashMap<>();
        for (UserBounty u : rows) {
            if (u.getPhone() != null && u.getUserName() != null) names.put(u.getPhone(), u.getUserName());
        }

        if (filterLabel != null) {
            Map<String, BigDecimal> totals = new LinkedHashMap<>();
            for (UserBounty u : rows) {
                if (u.getPhone() == null || u.getPhone().isBlank() || u.getAmount() == null) continue;
                if (!filterLabel.equals(u.getLabel())) continue;
                totals.merge(u.getPhone(), u.getAmount(), BigDecimal::add);
            }
            return List.of(new LeaderboardGroup(filterLabel, buildRankings(totals, names)));
        }

        if (overall) {
            Map<String, BigDecimal> totals = new LinkedHashMap<>();
            for (UserBounty u : rows) {
                if (u.getPhone() == null || u.getPhone().isBlank() || u.getAmount() == null) continue;
                totals.merge(u.getPhone(), u.getAmount(), BigDecimal::add);
            }
            return List.of(new LeaderboardGroup("全部", buildRankings(totals, names)));
        }

        Map<String, Map<String, BigDecimal>> byLabel = new LinkedHashMap<>();
        for (UserBounty u : rows) {
            if (u.getPhone() == null || u.getPhone().isBlank() || u.getLabel() == null || u.getAmount() == null) continue;
            byLabel.computeIfAbsent(u.getLabel(), k -> new LinkedHashMap<>())
                    .merge(u.getPhone(), u.getAmount(), BigDecimal::add);
        }
        List<LeaderboardGroup> groups = new ArrayList<>();
        for (Map.Entry<String, Map<String, BigDecimal>> e : byLabel.entrySet()) {
            groups.add(new LeaderboardGroup(e.getKey(), buildRankings(e.getValue(), names)));
        }
        return groups;
    }

    private List<LeaderboardItem> buildRankings(Map<String, BigDecimal> totals, Map<String, String> names) {
        List<LeaderboardItem> rankings = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> e : totals.entrySet()) {
            rankings.add(new LeaderboardItem(e.getKey(), names.get(e.getKey()), e.getValue()));
        }
        rankings.sort(Comparator.comparing(LeaderboardItem::getTotal).reversed());
        for (int i = 0; i < rankings.size(); i++) rankings.get(i).setRank(i + 1);
        return rankings;
    }

    private LocalDateTime periodStart(String period) {
        if (period == null) return null;
        String p = period.trim().toUpperCase();
        LocalDateTime now = LocalDateTime.now();
        return switch (p) {
            case "WEEK" -> now.minusDays(7);
            case "MONTH" -> now.minusDays(30);
            case "YEAR" -> now.minusDays(365);
            default -> null;
        };
    }

    public UserBounty create(UserBounty b) {
        if (b.getPhone() == null || b.getPhone().isBlank()) throw new IllegalArgumentException("手机号必填");
        if (b.getLabel() == null || b.getLabel().isBlank()) throw new IllegalArgumentException("赏金标签必填");
        String label = b.getLabel().trim();
        if (!labelRepository.existsByName(label)) throw new IllegalArgumentException("标签不存在，请先在后台「赏金标签」中创建: " + label);
        if (b.getAmount() == null) b.setAmount(BigDecimal.ZERO);
        b.setPhone(b.getPhone().trim());
        b.setLabel(label);
        UserBounty saved = repository.save(b);
        leaderboardCache.clear();
        return saved;
    }

    public UserBounty update(Long id, UserBounty patch) {
        UserBounty b = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("赏金记录不存在: " + id));
        if (patch.getPhone() != null && !patch.getPhone().isBlank()) b.setPhone(patch.getPhone().trim());
        if (patch.getUserName() != null) b.setUserName(patch.getUserName());
        if (patch.getLabel() != null && !patch.getLabel().isBlank()) {
            String label = patch.getLabel().trim();
            if (!labelRepository.existsByName(label)) throw new IllegalArgumentException("标签不存在: " + label);
            b.setLabel(label);
        }
        if (patch.getAmount() != null) b.setAmount(patch.getAmount());
        UserBounty saved = repository.save(b);
        leaderboardCache.clear();
        return saved;
    }

    public void delete(Long id) {
        repository.deleteById(id);
        leaderboardCache.clear();
    }
}
