package com.openpis.common.event;

import lombok.Getter;

/**
 * 计划发布/撤销/变更后发出的事件，播放端 WebSocket 模块监听后向目标终端推送刷新指令。
 */
@Getter
public class PlanChangedEvent {

    public static final String SCOPE_ALL = "ALL";
    public static final String SCOPE_LINE = "LINE";
    public static final String SCOPE_GROUP = "GROUP";
    public static final String SCOPE_DEVICE = "DEVICE";

    public static final String TYPE_PLAN_CHANGED = "PLAN_CHANGED";
    public static final String TYPE_FORCE_RELOAD = "FORCE_RELOAD";

    private final String targetScope;
    private final String targetValue;
    private final String eventType;

    public PlanChangedEvent() {
        this(SCOPE_ALL, null, TYPE_PLAN_CHANGED);
    }

    public PlanChangedEvent(String targetScope, String targetValue, String eventType) {
        this.targetScope = (targetScope == null || targetScope.isBlank()) ? SCOPE_ALL : targetScope;
        this.targetValue = targetValue;
        this.eventType = (eventType == null || eventType.isBlank()) ? TYPE_PLAN_CHANGED : eventType;
    }

    public static PlanChangedEvent all() {
        return new PlanChangedEvent(SCOPE_ALL, null, TYPE_PLAN_CHANGED);
    }

    public static PlanChangedEvent targeted(String scope, String value) {
        return new PlanChangedEvent(scope, value, TYPE_PLAN_CHANGED);
    }

    public static PlanChangedEvent forceReload(String scope, String value) {
        return new PlanChangedEvent(scope, value, TYPE_FORCE_RELOAD);
    }
}
