package com.nutcards.admin.controller;

import com.nutcards.admin.dto.ApiResult;
import com.nutcards.admin.entity.Store;
import com.nutcards.admin.service.StoreService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/stores")
@RequiredArgsConstructor
public class StoreController {

    private final StoreService storeService;

    @GetMapping
    public ApiResult<List<Store>> list() {
        return ApiResult.ok(storeService.list());
    }

    @GetMapping("/{id}")
    public ApiResult<Store> get(@PathVariable Long id) {
        return ApiResult.ok(storeService.get(id));
    }

    @PostMapping
    public ApiResult<Store> create(@RequestBody Store store) {
        return ApiResult.ok(storeService.save(store));
    }

    @PutMapping("/{id}")
    public ApiResult<Store> update(@PathVariable Long id, @RequestBody Store store) {
        return ApiResult.ok(storeService.update(id, store));
    }

    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable Long id) {
        storeService.delete(id);
        return ApiResult.ok(null);
    }
}
