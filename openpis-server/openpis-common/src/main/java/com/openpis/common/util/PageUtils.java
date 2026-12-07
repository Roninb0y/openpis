package com.openpis.common.util;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * 分页参数规范化工具，防止负页码或超大单页查询拖垮服务。
 */
public final class PageUtils {

    public static final int MAX_PAGE_SIZE = 1000;

    private PageUtils() {
    }

    public static Pageable of(int page, int size, Sort sort) {
        int safePage = Math.max(page - 1, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        return sort != null ? PageRequest.of(safePage, safeSize, sort) : PageRequest.of(safePage, safeSize);
    }
}
