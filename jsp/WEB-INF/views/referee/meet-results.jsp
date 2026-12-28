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
      <div class="page-header"><h2 class="page-title">运动会成绩录入</h2></div>
      <div class="el-card">
        <div class="el-card__body">
          <div class="filter-bar">
            <select class="el-select" id="event-select" style="width:220px"><option value="">选择运动会</option></select>
            <select class="el-select" id="item-select" style="width:180px"><option value="">全部项目</option></select>
            <button type="button" class="el-button" id="btn-refresh">刷新</button>
            <span class="muted">径赛统一按秒提交（支持 m'ss" 换算），田赛按米 / 器材原始值</span>
          </div>
          <div class="el-table el-table--striped" id="meet-result-table"></div>
        </div>
      </div>
    </section>
  </main>
  <%@ include file="/WEB-INF/views/common/toast.jspf" %>
  <script>window.STARTLINE = ${empty requestScope.bootstrapJson ? '{}' : requestScope.bootstrapJson};</script>
  <script src="${pageContext.request.contextPath}/static/js/api.js?v=20261228h"></script>
  <script src="${pageContext.request.contextPath}/static/js/common.js?v=20261228h"></script>
  <script src="${pageContext.request.contextPath}/static/js/pages/referee-meet-results.js?v=20261228h"></script>
</body>
</html>
