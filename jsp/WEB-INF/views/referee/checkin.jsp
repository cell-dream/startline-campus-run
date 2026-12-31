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
        <h2 class="page-title">检录签到</h2>
        <span class="page-sub">已签到 <span id="checked-count">0</span> / 共 <span id="total-count">0</span> 人</span>
      </div>
      <div class="el-card">
        <div class="el-card__body">
          <div class="filter-bar">
            <select class="el-select" id="event-select" style="width:240px"><option value="">选择赛事</option></select>
            <div class="el-input" style="width:220px"><input class="el-input__inner" id="checkin-keyword" placeholder="参赛号 / 学号" /></div>
            <button type="button" class="el-button el-button--primary" id="btn-checkin">一键签到核销</button>
            <button type="button" class="el-button" id="btn-refresh">刷新名单</button>
          </div>
          <div class="el-table el-table--striped" id="checkin-table"></div>
          <p class="muted mt-10">异常提示：未报名 / 未审核通过 / 已签到 / 组别不符 均由后端校验并返回原因；核销成功后名单自动刷新，输入框清空并聚焦。</p>
        </div>
      </div>
    </section>
  </main>
  <%@ include file="/WEB-INF/views/common/toast.jspf" %>
  <script>window.STARTLINE = ${empty requestScope.bootstrapJson ? '{}' : requestScope.bootstrapJson};</script>
  <script src="${pageContext.request.contextPath}/static/js/api.js?v=20261229a"></script>
  <script src="${pageContext.request.contextPath}/static/js/common.js?v=20261231a"></script>
  <script src="${pageContext.request.contextPath}/static/js/pages/referee-checkin.js?v=20261229a"></script>
</body>
</html>
