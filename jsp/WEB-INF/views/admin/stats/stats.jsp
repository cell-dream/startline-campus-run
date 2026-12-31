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
    <section class="page">
      <div class="page-header">
        <h2 class="page-title">统计图表</h2>
        <span class="page-sub">统计口径以后端返回为准，切换维度复用同一 ECharts 实例</span>
      </div>
      <div class="el-card">
        <div class="el-card__body">
          <div class="filter-bar">
            <select class="el-select" id="stats-type" style="width:180px">
              <option value="registration">报名统计</option>
              <option value="checkin">签到统计</option>
              <option value="run">长跑完成统计</option>
              <option value="fitness">体测合格统计</option>
              <option value="survey">问卷分布</option>
            </select>
            <select class="el-select" id="stats-event" style="width:240px"><option value="">全部赛事</option></select>
            <button type="button" class="el-button el-button--primary" id="btn-stats-refresh">刷新</button>
          </div>
          <div id="stats-wrap">
            <div class="chart-box" id="stats-chart" hidden></div>
            <div class="el-empty" id="stats-empty" hidden>
              <svg class="el-empty__icon" viewBox="0 0 64 64" fill="none" stroke="currentColor" stroke-width="2"><rect x="10" y="14" width="44" height="36" rx="4"/><path d="M10 26h44M24 14v36"/></svg>
              <div class="el-empty__description">暂无统计数据</div>
            </div>
          </div>
        </div>
      </div>
    </section>
  </main>
  <%@ include file="/WEB-INF/views/common/toast.jspf" %>
  <script>window.STARTLINE = ${empty requestScope.bootstrapJson ? '{}' : requestScope.bootstrapJson};</script>
  <script src="${pageContext.request.contextPath}/static/js/api.js?v=20261229a"></script>
  <script src="${pageContext.request.contextPath}/static/js/common.js?v=20261231b"></script>
  <script src="${pageContext.request.contextPath}/static/js/vendor/echarts.min.js?v=20261229a"></script>
  <script src="${pageContext.request.contextPath}/static/js/pages/stats.js?v=20261229a"></script>
</body>
</html>
