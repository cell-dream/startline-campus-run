<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
  <%@ include file="/WEB-INF/views/common/head.jspf" %>
  <link rel="stylesheet" href="${pageContext.request.contextPath}/static/css/pages/dashboard.css?v=20261231a" />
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
            <button type="button" class="quick-link" data-path="/admin/roles">角色管理</button>
            <button type="button" class="quick-link" data-path="/admin/run/records">记录审核</button>
            <button type="button" class="quick-link" data-path="/admin/run/anomalies">异常检测</button>
            <button type="button" class="quick-link" data-path="/admin/meet/schedule">赛程编排</button>
            <button type="button" class="quick-link" data-path="/meet/publish">成绩公示</button>
            <button type="button" class="quick-link" data-path="/admin/fitness/eligibility">补测资格审核</button>
            <button type="button" class="quick-link" data-path="/admin/stats">统计图表</button>
          </div>
        </div>
      </div>

      <div class="el-card status-distribution-card" id="status-distribution-card">
        <div class="el-card__header">
          <div class="status-distribution-card__header">
            <span>报名状态分布</span>
            <div class="status-distribution-card__tools">
              <select id="sd-event" class="el-select status-distribution-card__select" aria-label="选择赛事">
                <option value="">全部赛事</option>
              </select>
              <div class="el-radio-group sd-radio-group" id="sd-mode-group" role="group" aria-label="数值显示模式">
                <button type="button" class="el-radio-button is-active" data-mode="percent" aria-pressed="true">占比</button>
                <button type="button" class="el-radio-button" data-mode="count" aria-pressed="false">数量</button>
              </div>
              <div class="el-radio-group sd-radio-group" id="sd-type-group" role="group" aria-label="图表类型">
                <button type="button" class="el-radio-button is-active" data-type="donut" aria-pressed="true">环形图</button>
                <button type="button" class="el-radio-button" data-type="bar" aria-pressed="false">条形图</button>
              </div>
              <button type="button" class="el-button el-button--small" id="sd-export" disabled>导出 CSV</button>
            </div>
          </div>
        </div>
        <div class="el-card__body">
          <div class="status-summary-grid" id="sd-summary"></div>
          <div class="status-distribution" id="sd-wrap" style="height: 260px">
            <div class="status-distribution__chart" id="sd-chart"></div>
            <div class="status-distribution__center" id="sd-center">
              <span class="status-distribution__label" id="sd-center-label">报名总数</span>
              <strong class="status-distribution__value" id="sd-center-value">100.0%</strong>
              <span class="status-distribution__sub" id="sd-center-sub">0 条 · 4 类状态</span>
            </div>
            <div class="el-empty" id="sd-empty" hidden>
              <svg class="el-empty__icon" viewBox="0 0 64 64" fill="none" stroke="currentColor" stroke-width="2"><rect x="10" y="14" width="44" height="36" rx="4"/><path d="M10 26h44M24 14v36"/></svg>
              <div class="el-empty__description">暂无报名状态统计</div>
            </div>
          </div>
          <div class="status-breakdown" id="sd-breakdown" hidden></div>
          <p class="status-distribution__warning" id="sd-warning" hidden></p>
        </div>
      </div>

      <div class="dashboard-panel-grid dashboard-panel-grid--full">
        <div class="el-card dashboard-panel">
          <div class="el-card__header">各赛事报名与签到对比</div>
          <div class="el-card__body">
            <div class="dashboard-panel__chart" id="event-participation-chart" style="height: 300px"></div>
            <div class="el-empty dashboard-panel__empty" id="event-participation-empty" hidden>
              <div class="el-empty__description">暂无赛事报名或签到数据</div>
            </div>
          </div>
        </div>
      </div>

      <div class="dashboard-panel-grid">
        <div class="el-card dashboard-panel">
          <div class="el-card__header">长跑任务通过记录</div>
          <div class="el-card__body">
            <div class="dashboard-panel__chart" id="run-task-chart" style="height: 280px"></div>
            <div class="el-empty dashboard-panel__empty" id="run-task-empty" hidden>
              <div class="el-empty__description">暂无长跑任务通过记录</div>
            </div>
          </div>
        </div>
        <div class="el-card dashboard-panel">
          <div class="el-card__header">体测项目合格人数</div>
          <div class="el-card__body">
            <div class="dashboard-panel__chart" id="fitness-project-chart" style="height: 280px"></div>
            <div class="el-empty dashboard-panel__empty" id="fitness-project-empty" hidden>
              <div class="el-empty__description">暂无体测合格记录</div>
            </div>
          </div>
        </div>
      </div>

      <div class="el-card">
        <div class="el-card__header">说明</div>
        <div class="el-card__body">
          <ul class="todo-list">
            <li>指标来自 GET /api/admin/stats/overview，统计口径以后端返回为准。</li>
            <li>报名状态分布来自 GET /api/admin/stats?type=registrationStatus（支持按 eventId 筛选）；按状态字典补齐 0 值状态，占比保留 1 位小数，点击扇区或明细可筛选对应状态的报名记录。</li>
            <li>各赛事报名与签到对比来自 registration / checkin 统计；长跑任务通过记录、体测项目合格人数分别来自 run / fitness 统计，均只展示有数据的项目。</li>
            <li>图表趋势与分布请前往「统计图表」页查看（ECharts）。</li>
          </ul>
        </div>
      </div>
    </section>
  </main>
  <%@ include file="/WEB-INF/views/common/toast.jspf" %>
  <script>window.STARTLINE = ${empty requestScope.bootstrapJson ? '{}' : requestScope.bootstrapJson};</script>
  <script src="${pageContext.request.contextPath}/static/js/api.js?v=20261229a"></script>
  <script src="${pageContext.request.contextPath}/static/js/common.js?v=20261231b"></script>
  <script src="${pageContext.request.contextPath}/static/js/vendor/echarts.min.js?v=20261229a"></script>
  <script src="${pageContext.request.contextPath}/static/js/pages/dashboard.js?v=20261231a"></script>
</body>
</html>
