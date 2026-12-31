package com.startline.api.common;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 业务状态枚举与流转规则。
 * 所有关键业务的状态变更统一经 {@link #requireTransition} 校验，
 * 只允许规定路径，非法跳转抛出 2002 状态冲突异常。
 */
public final class BizStatus {

    public static final String REGISTRATION = "REGISTRATION";
    public static final String EVENT = "EVENT";
    public static final String CHECKIN = "CHECKIN";
    public static final String RESULT = "RESULT";

    /** 报名状态：0待审核 1已通过 2已驳回 3已退赛/已取消 4取消待审核 */
    public enum Registration implements Labelled {
        PENDING(0, "待审核"),
        APPROVED(1, "已通过"),
        REJECTED(2, "已驳回"),
        CANCELLED(3, "已退赛"),
        CANCEL_PENDING(4, "取消待审核");

        private final int value;
        private final String label;

        Registration(int value, String label) {
            this.value = value;
            this.label = label;
        }

        public int value() {
            return value;
        }

        public String label() {
            return label;
        }
    }

    /** 赛事状态：0草稿 1已发布 2已结束 3已下架 */
    public enum Event implements Labelled {
        DRAFT(0, "草稿"),
        PUBLISHED(1, "已发布"),
        FINISHED(2, "已结束"),
        OFFLINE(3, "已下架");

        private final int value;
        private final String label;

        Event(int value, String label) {
            this.value = value;
            this.label = label;
        }

        public int value() {
            return value;
        }

        public String label() {
            return label;
        }
    }

    /** 检录状态：0未签到 1已签到 */
    public enum Checkin implements Labelled {
        NOT_CHECKED_IN(0, "未签到"),
        CHECKED_IN(1, "已签到");

        private final int value;
        private final String label;

        Checkin(int value, String label) {
            this.value = value;
            this.label = label;
        }

        public int value() {
            return value;
        }

        public String label() {
            return label;
        }
    }

    /** 路跑成绩状态：0未完赛 1完赛 2弃赛 */
    public enum Result implements Labelled {
        DNF(0, "未完赛"),
        FINISHED(1, "完赛"),
        DNS(2, "弃赛");

        private final int value;
        private final String label;

        Result(int value, String label) {
            this.value = value;
            this.label = label;
        }

        public int value() {
            return value;
        }

        public String label() {
            return label;
        }
    }

    /** 允许的流转路径：key 为 from（null 表示新建），value 为允许的 to 集合。 */
    private static final Map<String, Map<Integer, Set<Integer>>> TRANSITIONS = new HashMap<>();

    static {
        register(REGISTRATION, null, Registration.PENDING.value());
        register(REGISTRATION, Registration.PENDING.value(), Registration.APPROVED.value(),
                Registration.REJECTED.value(), Registration.CANCEL_PENDING.value());
        register(REGISTRATION, Registration.APPROVED.value(), Registration.REJECTED.value(),
                Registration.CANCEL_PENDING.value());
        register(REGISTRATION, Registration.CANCEL_PENDING.value(), Registration.CANCELLED.value(),
                Registration.APPROVED.value(), Registration.PENDING.value());
        register(REGISTRATION, Registration.REJECTED.value(), Registration.PENDING.value());
        register(REGISTRATION, Registration.CANCELLED.value(), Registration.PENDING.value());

        register(EVENT, null, Event.DRAFT.value());
        register(EVENT, Event.DRAFT.value(), Event.PUBLISHED.value(), Event.OFFLINE.value());
        register(EVENT, Event.PUBLISHED.value(), Event.FINISHED.value(), Event.OFFLINE.value());

        register(CHECKIN, null, Checkin.CHECKED_IN.value());
        register(CHECKIN, Checkin.NOT_CHECKED_IN.value(), Checkin.CHECKED_IN.value());

        register(RESULT, null, Result.FINISHED.value(), Result.DNS.value());
        register(RESULT, Result.DNF.value(), Result.FINISHED.value(), Result.DNS.value());
        register(RESULT, Result.FINISHED.value(), Result.FINISHED.value(), Result.DNS.value());
        register(RESULT, Result.DNS.value(), Result.FINISHED.value(), Result.DNS.value());
    }

    private BizStatus() {
    }

    private static void register(String bizType, Integer from, int... targets) {
        Map<Integer, Set<Integer>> rules = TRANSITIONS.computeIfAbsent(bizType, k -> new HashMap<>());
        Set<Integer> allowed = new HashSet<>();
        for (int target : targets) {
            allowed.add(target);
        }
        rules.put(from, allowed);
    }

    /**
     * 校验状态流转是否合法，非法跳转统一抛出 2002 冲突异常。
     *
     * @param bizType 业务类型（REGISTRATION / EVENT / CHECKIN / RESULT）
     * @param from    变更前状态，null 表示新建记录
     * @param to      变更后状态
     */
    public static void requireTransition(String bizType, Integer from, int to) {
        Map<Integer, Set<Integer>> rules = TRANSITIONS.get(bizType);
        if (rules == null) {
            throw new IllegalArgumentException("未定义状态流转规则：" + bizType);
        }
        Set<Integer> allowed = rules.get(from);
        if (allowed == null || !allowed.contains(to)) {
            throw ApiException.conflict("非法状态跳转：" + bizName(bizType) + "不能从「"
                    + label(bizType, from) + "」变更为「" + label(bizType, to) + "」");
        }
    }

    /** 返回状态中文标签，用于提示信息与状态变更日志展示。 */
    public static String label(String bizType, Integer status) {
        if (status == null) {
            return "新建";
        }
        return switch (bizType) {
            case REGISTRATION -> {
                Registration found = find(Registration.values(), status);
                yield found == null ? "未知(" + status + ")" : found.label();
            }
            case EVENT -> {
                Event found = find(Event.values(), status);
                yield found == null ? "未知(" + status + ")" : found.label();
            }
            case CHECKIN -> {
                Checkin found = find(Checkin.values(), status);
                yield found == null ? "未知(" + status + ")" : found.label();
            }
            case RESULT -> {
                Result found = find(Result.values(), status);
                yield found == null ? "未知(" + status + ")" : found.label();
            }
            default -> "未知(" + status + ")";
        };
    }

    public static String bizName(String bizType) {
        return switch (bizType) {
            case REGISTRATION -> "报名";
            case EVENT -> "赛事";
            case CHECKIN -> "检录";
            case RESULT -> "成绩";
            default -> bizType;
        };
    }

    private interface Labelled {
        int value();
    }

    private static <T extends Enum<T> & Labelled> T find(T[] values, int status) {
        for (T item : values) {
            if (item.value() == status) {
                return item;
            }
        }
        return null;
    }
}
