package com.nutcards.admin.service;

import com.nutcards.admin.dto.CardProductReq;
import com.nutcards.admin.entity.CardProduct;
import com.nutcards.admin.repository.CardProductRepository;
import com.nutcards.admin.util.CacheUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CardProductService {

    private final CardProductRepository repository;
    private final AuditService auditService;
    private final CacheUtil.ListCache<CardProduct> cache = new CacheUtil.ListCache<>();
    private static final String ALL_KEY = "all";

    /** 套餐列表；status 为空返回全部 */
    public List<CardProduct> list(String status) {
        List<CardProduct> all = cache.getOrLoad(ALL_KEY, repository::findAll);
        if (status == null || status.isBlank()) {
            return all;
        }
        return all.stream().filter(p -> status.equals(p.getStatus())).toList();
    }

    public CardProduct get(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("次卡套餐不存在: " + id));
    }

    /** 新建套餐 */
    public CardProduct create(CardProductReq req, String admin) {
        if (req.getTimes() <= 0 || req.getPrice() <= 0) {
            throw new IllegalArgumentException("次数与价格必须大于 0");
        }
        CardProduct p = new CardProduct();
        p.setTimes(req.getTimes());
        p.setPrice(req.getPrice());
        p.setDiscount(req.getDiscount() != null ? req.getDiscount() : 0);
        p.setStackable(Boolean.TRUE.equals(req.getStackable()));
        p.setValidDays(req.getValidDays() != null ? req.getValidDays() : 0);
        p.setStatus(req.getStatus() != null ? req.getStatus() : "ACTIVE");
        CardProduct saved = repository.save(p);
        auditService.record(admin, "CARD_PRODUCT_CREATE", "cardProduct#" + saved.getId(),
                saved.getName() + " " + saved.getTimes() + "次 " + saved.getPrice() + "分");
        cache.updateWhere(ALL_KEY, list -> {
            List<CardProduct> next = new ArrayList<>(list);
            next.add(saved);
            return next;
        });
        return saved;
    }

    /** 编辑套餐 */
    public CardProduct update(Long id, CardProductReq req, String admin) {
        CardProduct p = get(id);
        if (req.getTimes() > 0) p.setTimes(req.getTimes());
        if (req.getPrice() >= 0) p.setPrice(req.getPrice());
        if (req.getDiscount() != null) p.setDiscount(req.getDiscount());
        if (req.getStackable() != null) p.setStackable(req.getStackable());
        if (req.getValidDays() != null) p.setValidDays(req.getValidDays());
        if (req.getStatus() != null) p.setStatus(req.getStatus());
        CardProduct saved = repository.save(p);
        auditService.record(admin, "CARD_PRODUCT_EDIT", "cardProduct#" + saved.getId(),
                saved.getName() + " " + saved.getTimes() + "次 " + saved.getPrice() + "分");
        cache.updateWhere(ALL_KEY, list -> {
            List<CardProduct> next = new ArrayList<>(list);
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

    public void delete(Long id, String admin) {
        CardProduct p = get(id);
        repository.delete(p);
        auditService.record(admin, "CARD_PRODUCT_DELETE", "cardProduct#" + id, p.getName());
        cache.updateWhere(ALL_KEY, list -> {
            List<CardProduct> next = new ArrayList<>(list);
            next.removeIf(cp -> cp.getId().equals(id));
            return next;
        });
    }
}
