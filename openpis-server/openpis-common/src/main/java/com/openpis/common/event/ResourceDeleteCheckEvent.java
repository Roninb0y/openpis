package com.openpis.common.event;

/**
 * 资源删除前置检查事件，下游模块监听后若发现仍被引用则抛出 BizException 阻止删除，
 * 以此在保持 Maven 模块单向依赖的前提下保障引用完整性。
 */
public record ResourceDeleteCheckEvent(String resourceType, Long resourceId) {
}
