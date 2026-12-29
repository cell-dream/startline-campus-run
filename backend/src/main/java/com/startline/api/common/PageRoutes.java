package com.startline.api.common;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * JSP 页面路由表（与《StartLine-Vue转JSP-接口契约》第 4 节一致）：
 * 页面 URL -> JSP 视图、可访问角色、导航高亮项与动态路径参数。
 */
public final class PageRoutes {

    /** 页面路由描述。roles 为空表示仅要求已登录；isPublic 表示无需登录。 */
    public record Route(String jsp, String pageKey, String title, String activeMenu,
                        int[] roles, boolean isPublic, String pathId) {
    }

    private static final Map<String, Route> EXACT = new HashMap<>();
    private static final Pattern EVENT_DETAIL = Pattern.compile("^/events/(\\d+)$");
    private static final Pattern ADMIN_GROUPS = Pattern.compile("^/admin/events/(\\d+)/groups$");

    static {
        publicPage("/login", "auth/login.jsp", "login", "登录");
        publicPage("/register", "auth/register.jsp", "register", "注册");

        loggedIn("/events", "event/events.jsp", "events", "赛事中心", "/events");
        loggedIn("/profile", "profile/profile.jsp", "profile", "个人中心", "/profile");
        loggedIn("/results", "result/results.jsp", "results", "成绩查询", "/results");
        loggedIn("/files", "file/files.jsp", "files", "文件中心", "/files");

        rolePage("/my/registrations", "event/my-registrations.jsp", "my-registrations", "我的报名",
                "/my/registrations", new int[]{0});
        rolePage("/run", "run/run.jsp", "run", "阳光长跑", "/run", new int[]{0});
        rolePage("/my/fitness", "fitness/my-fitness.jsp", "my-fitness", "我的体测", "/my/fitness", new int[]{0});

        rolePage("/referee/checkin", "referee/checkin.jsp", "referee-checkin", "检录签到",
                "/referee/checkin", new int[]{1, 2});
        rolePage("/referee/results", "referee/results.jsp", "referee-results", "路跑成绩录入",
                "/referee/results", new int[]{1, 2});
        rolePage("/referee/meet/results", "referee/meet-results.jsp", "referee-meet-results",
                "运动会成绩录入", "/referee/meet/results", new int[]{1, 2});
        rolePage("/referee/fitness/input", "referee/fitness-input.jsp", "referee-fitness-input",
                "体测成绩录入", "/referee/fitness/input", new int[]{1, 2});

        rolePage("/admin/dashboard", "admin/dashboard.jsp", "dashboard", "后台看板",
                "/admin/dashboard", new int[]{1});
        rolePage("/admin/events", "admin/event/events.jsp", "admin-events", "赛事管理",
                "/admin/events", new int[]{1});
        rolePage("/admin/registrations", "admin/event/registrations.jsp", "admin-registrations",
                "报名审核", "/admin/registrations", new int[]{1});
        rolePage("/admin/stats", "admin/stats/stats.jsp", "admin-stats", "统计图表",
                "/admin/stats", new int[]{1});
        rolePage("/admin/students", "admin/student/students.jsp", "admin-students", "学生管理",
                "/admin/students", new int[]{1});
        rolePage("/admin/org", "admin/student/org.jsp", "admin-org", "学院专业",
                "/admin/org", new int[]{1});
        rolePage("/admin/run/tasks", "admin/run/tasks.jsp", "admin-run-tasks", "任务配置",
                "/admin/run/tasks", new int[]{1});
        rolePage("/admin/run/routes", "admin/run/routes.jsp", "admin-run-routes", "路线打卡点",
                "/admin/run/routes", new int[]{1});
        rolePage("/admin/run/records", "admin/run/records.jsp", "admin-run-records", "记录审核",
                "/admin/run/records", new int[]{1});
        rolePage("/admin/run/anomalies", "admin/run/anomalies.jsp", "admin-run-anomalies",
                "异常检测", "/admin/run/anomalies", new int[]{1});
        rolePage("/admin/meet/items", "admin/meet/items.jsp", "admin-meet-items", "比赛项目",
                "/admin/meet/items", new int[]{1});
        rolePage("/admin/meet/schedule", "admin/meet/schedule.jsp", "admin-meet-schedule",
                "赛程编排", "/admin/meet/schedule", new int[]{1});
        rolePage("/admin/meet/advancements", "admin/meet/advancements.jsp", "admin-meet-advancements",
                "晋级名单", "/admin/meet/advancements", new int[]{1});
        rolePage("/meet/publish", "meet/publish.jsp", "meet-publish", "成绩公示",
                "/meet/publish", new int[]{1});
        rolePage("/meet/publish/print", "meet/result-print.jsp", "result-print", "成绩公示打印",
                "/meet/publish", new int[]{1});
        rolePage("/admin/meet/feedback", "admin/meet/feedback.jsp", "admin-meet-feedback", "反馈信息",
                "/admin/meet/feedback", new int[]{1});
        rolePage("/admin/fitness/projects", "admin/fitness/projects.jsp", "admin-fitness-projects",
                "项目标准", "/admin/fitness/projects", new int[]{1});
        rolePage("/admin/fitness/eligibility", "admin/fitness/eligibility.jsp", "admin-fitness-eligibility",
                "补测审核", "/admin/fitness/eligibility", new int[]{1});
    }

    private PageRoutes() {
    }

    private static void publicPage(String path, String jsp, String pageKey, String title) {
        EXACT.put(path, new Route(jsp, pageKey, title, null, new int[0], true, null));
    }

    private static void loggedIn(String path, String jsp, String pageKey, String title, String activeMenu) {
        EXACT.put(path, new Route(jsp, pageKey, title, activeMenu, new int[0], false, null));
    }

    private static void rolePage(String path, String jsp, String pageKey, String title, String activeMenu,
                                 int[] roles) {
        EXACT.put(path, new Route(jsp, pageKey, title, activeMenu, roles, false, null));
    }

    /** 匹配页面路由；非页面路由返回 null。 */
    public static Route match(String path) {
        if (path == null) {
            return null;
        }
        Route exact = EXACT.get(path);
        if (exact != null) {
            return exact;
        }
        Matcher detail = EVENT_DETAIL.matcher(path);
        if (detail.matches()) {
            return new Route("event/event-detail.jsp", "event-detail", "赛事详情", "/events",
                    new int[0], false, detail.group(1));
        }
        Matcher groups = ADMIN_GROUPS.matcher(path);
        if (groups.matches()) {
            return new Route("admin/event/groups.jsp", "admin-groups", "组别管理", "/admin/events",
                    new int[]{1}, false, groups.group(1));
        }
        return null;
    }

    /** 角色首页（未登录跳登录；角色不符时重定向）。 */
    public static String homeForRole(int role) {
        return switch (role) {
            case 0 -> "/events";
            case 1 -> "/admin/dashboard";
            case 2 -> "/referee/checkin";
            default -> "/login";
        };
    }

    /** 判断角色是否可访问该页面（已登录）。roles 为空表示任意已登录角色。 */
    public static boolean roleAllowed(Route route, int role) {
        if (route.isPublic()) {
            return true;
        }
        if (route.roles().length == 0) {
            return role >= 0;
        }
        for (int allowed : route.roles()) {
            if (allowed == role) {
                return true;
            }
        }
        return false;
    }
}
