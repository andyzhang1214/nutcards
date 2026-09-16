package com.nutcards.admin.service;

import com.nutcards.admin.dto.FishNoticeReq;
import com.nutcards.admin.entity.FishNotice;
import com.nutcards.admin.repository.FishNoticeRepository;
import com.nutcards.admin.util.CacheUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

/**
 * 鱼讯缓存：latest 精确缓存（增删改时更新），分页列表在写操作时清空（因增删会改变分页排序）。
 */
@Service
@RequiredArgsConstructor
public class FishNoticeService {

    private final FishNoticeRepository repository;
    private final AuditService auditService;

    private final CacheUtil.ObjectCache<FishNotice> latestCache = new CacheUtil.ObjectCache<>();
    private final CacheUtil.ObjectCache<Page<FishNotice>> pageCache = new CacheUtil.ObjectCache<>();

    /** 推送鱼讯（管理员） */
    public FishNotice create(FishNoticeReq req, String admin) {
        if (req.getTitle() == null || req.getTitle().isBlank()) {
            throw new IllegalArgumentException("请填写鱼讯标题");
        }
        if (req.getContent() == null || req.getContent().isBlank()) {
            throw new IllegalArgumentException("请填写鱼讯内容");
        }
        FishNotice n = new FishNotice();
        n.setTitle(req.getTitle());
        n.setContent(req.getContent());
        FishNotice saved = repository.save(n);
        auditService.record(admin, "FISH_NOTICE_PUSH", "fishNotice#" + saved.getId(), saved.getTitle());
        latestCache.put("latest", saved);
        pageCache.clear();
        return saved;
    }

    /** 最新一条鱼讯（首页 banner 用） */
    public FishNotice latest() {
        return latestCache.getOrLoad("latest", () -> {
            Page<FishNotice> page = repository.findAll(PageRequest.of(0, 1, Sort.by(Sort.Direction.DESC, "createdAt")));
            return page.isEmpty() ? null : page.getContent().get(0);
        });
    }

    /** 历史鱼讯分页（倒序，上滑加载更多） */
    public Page<FishNotice> list(int page, int size) {
        int s = Math.min(Math.max(size, 1), 50);
        int p = Math.max(page, 0);
        return pageCache.getOrLoad(p + ":" + s,
                () -> repository.findAll(PageRequest.of(p, s, Sort.by(Sort.Direction.DESC, "createdAt"))));
    }

    /** 编辑鱼讯（管理员） */
    public FishNotice update(Long id, FishNoticeReq req, String admin) {
        FishNotice n = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("鱼讯不存在: " + id));
        if (req.getTitle() != null && !req.getTitle().isBlank()) n.setTitle(req.getTitle());
        if (req.getContent() != null && !req.getContent().isBlank()) n.setContent(req.getContent());
        FishNotice saved = repository.save(n);
        auditService.record(admin, "FISH_NOTICE_UPDATE", "fishNotice#" + saved.getId(), saved.getTitle());
        latestCache.remove("latest");
        pageCache.clear();
        return saved;
    }

    /** 删除鱼讯（管理员） */
    public void delete(Long id, String admin) {
        FishNotice n = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("鱼讯不存在: " + id));
        repository.delete(n);
        auditService.record(admin, "FISH_NOTICE_DELETE", "fishNotice#" + id, n.getTitle());
        latestCache.remove("latest");
        pageCache.clear();
    }
}
