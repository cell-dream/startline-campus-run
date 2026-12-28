package com.startline.api.service.impl;

import com.startline.api.common.ApiException;
import com.startline.api.common.BizStatus;
import com.startline.api.common.Values;
import com.startline.api.dao.ResultDao;
import com.startline.api.dao.StatusLogDao;
import com.startline.api.dao.impl.ResultDaoImpl;
import com.startline.api.dao.impl.StatusLogDaoImpl;
import com.startline.api.service.ResultService;
import com.startline.api.util.DBUtil;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 路跑成绩业务实现：
 * 录入成绩在事务内 upsert + 全量重算总排名/组别排名（按芯片成绩，跳跃排名），
 * 排名依据 chip_time，配速 = 芯片成绩 / 组别距离。
 */
public class ResultServiceImpl implements ResultService {

    private static final Pattern HMS = Pattern.compile("^(\\d+):(\\d{1,2}):(\\d{1,2}(?:\\.\\d+)?)$");
    private static final Pattern MS = Pattern.compile("^(\\d+):(\\d{1,2}(?:\\.\\d+)?)$");
    private static final Pattern QUOTE_MS = Pattern.compile("^(\\d+)'(\\d{1,2}(?:\\.\\d+)?)[\"”″]?$");
    private static final Pattern NUMBER = Pattern.compile("^\\d+(?:\\.\\d+)?$");

    private final ResultDao resultDao = new ResultDaoImpl();
    private final StatusLogDao statusLogDao = new StatusLogDaoImpl();

    @Override
    public Map<String, Object> save(long operatorId, Map<String, Object> body) {
        Long registrationId = Values.longVal(body, "registrationId");
        if (registrationId == null || registrationId <= 0) {
            throw ApiException.badRequest("请选择报名记录");
        }
        Integer status = Values.intVal(body, "status");
        if (status == null) {
            status = 1;
        }
        if (status < 0 || status > 2) {
            throw ApiException.badRequest("成绩状态不合法");
        }
        Integer gunTime = parseSeconds(body.get("gunTime"), "枪声成绩", false);
        Integer chipTime = parseSeconds(body.get("chipTime"), "芯片成绩", false);
        if (status == 1) {
            if (chipTime == null) {
                throw ApiException.badRequest("完赛必须填写芯片成绩");
            }
            if (chipTime <= 0) {
                throw ApiException.badRequest("完赛芯片成绩必须大于 0");
            }
            if (gunTime != null && gunTime < chipTime) {
                throw ApiException.badRequest("枪声成绩不能小于芯片成绩");
            }
        }

        Connection conn = null;
        try {
            conn = DBUtil.getConnection();
            conn.setAutoCommit(false);
            Map<String, Object> registration = resultDao.findRegistration(conn, registrationId);
            if (registration == null) {
                throw ApiException.notFound("报名记录不存在");
            }
            if (Values.intVal(registration, "status", -1) != 1) {
                throw ApiException.business("该报名未审核通过，不能录入成绩");
            }
            int eventType = Values.intVal(registration, "eventType", -1);
            if (eventType != 1) {
                throw ApiException.business("只有路跑赛事可以录入路跑成绩");
            }
            long eventId = Values.longVal(registration, "eventId", 0);
            double distanceKm = Values.doubleVal(registration, "distanceKm", 0D);
            Integer pace = null;
            if (status == 1 && chipTime != null && distanceKm > 0) {
                pace = (int) Math.round(chipTime / distanceKm);
                if (pace <= 0) {
                    pace = 1;
                }
            }
            Map<String, Object> existingResult = resultDao.findByRegistration(conn, registrationId);
            Integer fromStatus = existingResult == null ? null : Values.intVal(existingResult, "status", -1);
            BizStatus.requireTransition(BizStatus.RESULT, fromStatus, status);
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("registrationId", registrationId);
            data.put("eventId", eventId);
            data.put("gunTime", gunTime);
            data.put("chipTime", status == 1 ? chipTime : null);
            data.put("paceSeconds", pace);
            data.put("status", status);
            data.put("operatorId", operatorId);
            resultDao.upsert(conn, data);

            resultDao.clearRanks(conn, eventId);
            recalculateRanks(conn, eventId);
            statusLogDao.insert(conn, BizStatus.RESULT, registrationId, fromStatus, status, operatorId,
                    "录入成绩：" + BizStatus.label(BizStatus.RESULT, status));
            Map<String, Object> result = resultDao.findByRegistration(conn, registrationId);
            conn.commit();
            return result;
        } catch (ApiException e) {
            rollback(conn);
            throw e;
        } catch (SQLException e) {
            rollback(conn);
            throw new RuntimeException("录入成绩失败", e);
        } catch (RuntimeException e) {
            rollback(conn);
            throw e;
        } finally {
            close(conn);
        }
    }

    @Override
    public List<Map<String, Object>> list(Long eventId, Long groupId, String keyword, boolean includePending) {
        if (eventId != null && eventId <= 0) {
            throw ApiException.badRequest("赛事 ID 不合法");
        }
        if (groupId != null && groupId <= 0) {
            throw ApiException.badRequest("组别 ID 不合法");
        }
        return resultDao.list(eventId, groupId, keyword, includePending);
    }

    @Override
    public List<Map<String, Object>> my(long userId) {
        return resultDao.listMy(userId);
    }

    @Override
    public String exportCsv(long eventId) {
        if (eventId <= 0) {
            throw ApiException.badRequest("请选择赛事");
        }
        List<Map<String, Object>> rows = resultDao.list(eventId, null, null, false);
        StringBuilder csv = new StringBuilder();
        csv.append("排名,参赛号,姓名,学号,组别,枪声成绩,芯片成绩,配速,组别排名,成绩状态\n");
        for (Map<String, Object> row : rows) {
            csv.append(csvCell(row.get("rankOverall") == null ? "" : row.get("rankOverall"))).append(',')
                    .append(csvCell(row.get("bibNo"))).append(',')
                    .append(csvCell(row.get("realName"))).append(',')
                    .append(csvCell(row.get("studentNo"))).append(',')
                    .append(csvCell(row.get("groupName"))).append(',')
                    .append(csvCell(formatRaceTime(Values.intVal(row, "gunTime")))).append(',')
                    .append(csvCell(formatRaceTime(Values.intVal(row, "chipTime")))).append(',')
                    .append(csvCell(formatPace(Values.intVal(row, "paceSeconds")))).append(',')
                    .append(csvCell(row.get("rankGroup") == null ? "" : row.get("rankGroup"))).append(',')
                    .append(csvCell(statusLabel(Values.intVal(row, "status")))).append('\n');
        }
        return csv.toString();
    }

    private void recalculateRanks(Connection conn, long eventId) throws SQLException {
        List<Map<String, Object>> rows = resultDao.listFinishedForRanking(conn, eventId);
        int position = 0;
        Integer previousChip = null;
        int previousRank = 0;
        Map<Long, Integer> groupCounts = new HashMap<>();
        Map<Long, Integer> groupLastChip = new HashMap<>();
        Map<Long, Integer> groupLastRank = new HashMap<>();
        for (Map<String, Object> row : rows) {
            position++;
            long resultId = Values.longVal(row, "id", 0);
            long groupId = Values.longVal(row, "groupId", 0);
            int chip = Values.intVal(row, "chipTime", 0);
            int rankOverall;
            if (previousChip != null && chip == previousChip) {
                rankOverall = previousRank;
            } else {
                rankOverall = position;
                previousChip = chip;
                previousRank = rankOverall;
            }
            int groupCount = groupCounts.getOrDefault(groupId, 0) + 1;
            groupCounts.put(groupId, groupCount);
            int rankGroup;
            Integer lastChip = groupLastChip.get(groupId);
            if (lastChip != null && chip == lastChip) {
                rankGroup = groupLastRank.get(groupId);
            } else {
                rankGroup = groupCount;
                groupLastChip.put(groupId, chip);
                groupLastRank.put(groupId, rankGroup);
            }
            resultDao.updateRank(conn, resultId, rankOverall, rankGroup);
        }
    }

    private static Integer parseSeconds(Object raw, String label, boolean required) {
        if (raw == null) {
            if (required) {
                throw ApiException.badRequest("请填写" + label);
            }
            return null;
        }
        if (raw instanceof Number number) {
            double value = number.doubleValue();
            if (Double.isNaN(value) || Double.isInfinite(value) || value < 0) {
                throw ApiException.badRequest(label + "不合法");
            }
            return checkedSeconds(value, label);
        }
        String text = String.valueOf(raw).trim();
        if (text.isEmpty()) {
            if (required) {
                throw ApiException.badRequest("请填写" + label);
            }
            return null;
        }
        String normalized = text.replace('′', '\'').replace('’', '\'')
                .replace('″', '"').replace('”', '"').replace(" ", "");
        try {
            if (NUMBER.matcher(normalized).matches()) {
                return checkedSeconds(Double.parseDouble(normalized), label);
            }
            Matcher hms = HMS.matcher(normalized);
            if (hms.matches()) {
                int hours = Integer.parseInt(hms.group(1));
                int minutes = Integer.parseInt(hms.group(2));
                double seconds = Double.parseDouble(hms.group(3));
                if (minutes >= 60 || seconds >= 60) {
                    throw ApiException.badRequest(label + "格式不正确");
                }
                return checkedSeconds(hours * 3600 + minutes * 60 + seconds, label);
            }
            Matcher ms = MS.matcher(normalized);
            if (ms.matches()) {
                int minutes = Integer.parseInt(ms.group(1));
                double seconds = Double.parseDouble(ms.group(2));
                if (seconds >= 60) {
                    throw ApiException.badRequest(label + "格式不正确");
                }
                return checkedSeconds(minutes * 60 + seconds, label);
            }
            Matcher quote = QUOTE_MS.matcher(normalized);
            if (quote.matches()) {
                int minutes = Integer.parseInt(quote.group(1));
                double seconds = Double.parseDouble(quote.group(2));
                if (seconds >= 60) {
                    throw ApiException.badRequest(label + "格式不正确");
                }
                return checkedSeconds(minutes * 60 + seconds, label);
            }
        } catch (NumberFormatException e) {
            throw ApiException.badRequest(label + "格式不正确");
        }
        throw ApiException.badRequest(label + "格式不正确，支持秒数、m'ss\" 或 H:mm:ss");
    }

    private static Integer checkedSeconds(double value, String label) {
        if (Double.isNaN(value) || Double.isInfinite(value) || value < 0 || value > 1_000_000D) {
            throw ApiException.badRequest(label + "数值超出范围");
        }
        return (int) Math.round(value);
    }

    public static String formatRaceTime(Integer seconds) {
        if (seconds == null || seconds < 0) {
            return "";
        }
        int minutes = seconds / 60;
        int rest = seconds % 60;
        if (minutes >= 60) {
            int hours = minutes / 60;
            minutes = minutes % 60;
            return String.format("%d:%02d:%02d", hours, minutes, rest);
        }
        return String.format("%d'%02d\"", minutes, rest);
    }

    public static String formatPace(Integer seconds) {
        if (seconds == null || seconds < 0) {
            return "";
        }
        return String.format("%d'%02d\"", seconds / 60, seconds % 60);
    }

    private static String statusLabel(Integer status) {
        if (status == null) {
            return "";
        }
        return switch (status) {
            case 1 -> "完赛";
            case 2 -> "弃赛";
            default -> "未完赛";
        };
    }

    private static String csvCell(Object value) {
        if (value == null) {
            return "";
        }
        String text = String.valueOf(value);
        if (text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
            return "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }

    private static void rollback(Connection conn) {
        if (conn != null) {
            try {
                conn.rollback();
            } catch (SQLException ignored) {
                // ignore
            }
        }
    }

    private static void close(Connection conn) {
        if (conn != null) {
            try {
                conn.setAutoCommit(true);
                conn.close();
            } catch (SQLException ignored) {
                // ignore
            }
        }
    }
}
