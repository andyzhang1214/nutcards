package com.nutcards.admin.dto;

import lombok.Data;
import java.util.List;

/** 通用分页结果 */
@Data
public class PageResult<T> {
    private List<T> content;
    private int page;       // 当前页（从 0 开始）
    private int size;       // 每页大小
    private long total;     // 总记录数
    private int totalPages; // 总页数

    public PageResult(List<T> content, int page, int size, long total) {
        this.content = content;
        this.page = page;
        this.size = size;
        this.total = total;
        this.totalPages = size > 0 ? (int) Math.ceil((double) total / size) : 0;
    }
}