<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
  <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body data-intro="1">
  <%@ include file="/WEB-INF/views/common/header.jspf" %>
  <main class="app-main">
    <section class="page" id="dashboard-page">
      <div class="page-header">
        <h2 class="page-title">后台看板</h2>
        <button type="button" class="el-button" id="btn-refresh">刷新指标</button>
      </div>
      <div class="stat-grid" id="stat-grid"></div>
      <div class="el-card">
        <div class="el-card__header">快捷入口</div>
        <div class="el-card__body">
          <div class="quick-grid">
            <button type="button" class="quick-link" data-path="/admin/registrations">报名审核</button>
            <button type="button" class="quick-link" data-path="/admin/events">赛事管理</button>
            <button type="button" class="quick-link" data-path="/admin/students">学生管理</button>
            <button type="button" class="quick-link" data-path="/admin/run/records">记录审核</button>
            <button type="button" class="quick-link" data-path="/admin/run/anomalies">异常检测</button>
            <button type="button" class="quick-link" data-path="/admin/meet/schedule">赛程编排</button>
            <button type="button" class="quick-link" data-path="/meet/publish">成绩公示</button>
            <button type="button" class="quick-link" data-path="/admin/fitness/eligibility">补测资格审核</button>
            <button type="button" class="quick-link" data-path="/admin/stats">统计图表</button>
          </div>
        </div>
      </div>
      <div class="el-card">
        <div class="el-card__header">报名状态分布</div>
        <div class="el-card__body">
          <div class="status-chart-wrap" id="status-chart-wrap">
            <div class="status-chart" id="status-chart" hidden></div>
            <div class="status-chart__center" id="status-chart-center" hidden>
              <span>报名总数</span>
              <strong id="status-total">0</strong>
            </div>
            <div class="el-empty" id="status-chart-empty" hidden>
              <svg class="el-empty__icon" viewBox="0 0 64 64" fill="none" stroke="currentColor" stroke-width="2"><rect x="10" y="14" width="44" height="36" rx="4"/><path d="M10 26h44M24 14v36"/></svg>
              <div class="el-empty__description">暂无报名状态统计</div>
            </div>
          </div>
        </div>
      </div>
      <div class="el-card">
        <div class="el-card__header">说明</div>
        <div class="el-card__body">
          <ul class="todo-list">
            <li>指标来自 GET /api/admin/stats/overview，统计口径以后端返回为准。</li>
            <li>图表趋势与分布请前往「统计图表」页查看（ECharts）。</li>
          </ul>
        </div>
      </div>
    </section>
  </main>
  <%@ include file="/WEB-INF/views/common/toast.jspf" %>
  <script>window.STARTLINE = ${empty requestScope.bootstrapJson ? '{}' : requestScope.bootstrapJson};</script>
  <script src="${pageContext.request.contextPath}/static/js/api.js?v=20261229a"></script>
  <script src="${pageContext.request.contextPath}/static/js/common.js?v=20261229a"></script>
  <script src="${pageContext.request.contextPath}/static/js/vendor/echarts.min.js?v=20261229a"></script>
  <script src="${pageContext.request.contextPath}/static/js/pages/dashboard.js?v=20261229a"></script>
</body>
</html>
