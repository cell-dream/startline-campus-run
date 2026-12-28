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
      <div class="page-header"><h2 class="page-title">路跑成绩录入</h2></div>
      <div class="el-card">
        <div class="el-card__body">
          <div class="filter-bar">
            <select class="el-select" id="event-select" style="width:260px"><option value="">选择赛事</option></select>
            <button type="button" class="el-button" id="btn-refresh">刷新</button>
            <span class="muted">成绩时间统一按秒存储，输入支持秒或 m'ss" 自动换算</span>
          </div>
          <div class="el-table el-table--striped" id="result-table"></div>
        </div>
      </div>
    </section>
  </main>
  <%@ include file="/WEB-INF/views/common/toast.jspf" %>
  <script>window.STARTLINE = ${empty requestScope.bootstrapJson ? '{}' : requestScope.bootstrapJson};</script>
  <script src="${pageContext.request.contextPath}/static/js/api.js?v=20261228g"></script>
  <script src="${pageContext.request.contextPath}/static/js/common.js?v=20261228g"></script>
  <script src="${pageContext.request.contextPath}/static/js/pages/referee-results.js?v=20261228g"></script>
</body>
</html>
