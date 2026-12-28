package com.startline.api.controller;

import com.startline.api.common.ApiException;
import com.startline.api.common.BaseApiServlet;
import com.startline.api.common.BizStatus;
import com.startline.api.common.Values;
import com.startline.api.dao.StatusLogDao;
import com.startline.api.dao.impl.StatusLogDaoImpl;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/** 状态变更记录查询：按业务类型与业务 ID 查看状态变更时间线。 */
@WebServlet(urlPatterns = {"/status-logs"})
public class StatusLogServlet extends BaseApiServlet {

    private final StatusLogDao statusLogDao = new StatusLogDaoImpl();

    @Override
    protected void route(HttpServletRequest req, HttpServletResponse resp, String method, String path)
            throws IOException {
        if (!"GET".equals(method)) {
            throw ApiException.badRequest("不支持的请求方法");
        }
        String bizType = param(req, "bizType");
        if (!BizStatus.REGISTRATION.equals(bizType) && !BizStatus.EVENT.equals(bizType)
                && !BizStatus.CHECKIN.equals(bizType) && !BizStatus.RESULT.equals(bizType)) {
            throw ApiException.badRequest("业务类型不合法");
        }
        Long bizId = Values.longVal(queryParams(req), "bizId");
        if (bizId == null || bizId <= 0) {
            throw ApiException.badRequest("业务 ID 不合法");
        }
        int role = role(req);
        long uid = uid(req);
        if (role != 1) {
            if (role == 0) {
                try {
                    Map<String, Object> owner = statusLogDao.findOwner(bizType, bizId);
                    if (owner == null) {
                        throw ApiException.forbidden("无权查看该状态变更记录");
                    }
                    if (Values.longVal(owner, "userId", -1) != uid) {
                        throw ApiException.forbidden("只能查看本人报名的状态变更记录");
                    }
                } catch (SQLException e) {
                    throw new RuntimeException("查询业务归属失败", e);
                }
            } else if (role != 2 || BizStatus.REGISTRATION.equals(bizType) || BizStatus.EVENT.equals(bizType)) {
                throw ApiException.forbidden("权限不足");
            }
        }
        try {
            List<Map<String, Object>> logs = statusLogDao.list(bizType, bizId);
            ok(resp, listOf(logs));
        } catch (SQLException e) {
            throw new RuntimeException("查询状态变更记录失败", e);
        }
    }
}
