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
        <h2 class="page-title">晋级名单管理</h2>
        <div class="page-toolbar">
          <button type="button" class="el-button el-button--primary" id="btn-generate-top">按规则生成</button>
          <button type="button" class="el-button el-button--success is-plain" id="btn-import">Excel 导入</button>
        </div>
      </div>
      <div class="el-card">
        <div class="el-card__body">
          <div class="filter-bar">
            <select class="el-select" id="event-select" style="width:220px"><option value="">选择运动会</option></select>
            <select class="el-select" id="item-select" style="width:200px"><option value="">选择比赛项目</option></select>
            <span class="muted">每组前 N 名 + 最好成绩补足：</span>
            <div class="el-input-number" data-step="1"><button type="button" class="el-input-number__decrease">-</button><input type="number" id="top-n" min="1" max="20" value="2" style="width:110px" /><button type="button" class="el-input-number__increase">+</button></div>
            <button type="button" class="el-button el-button--primary is-plain" id="btn-generate">生成（前 2 名 + 最好成绩）</button>
          </div>
          <div class="el-table el-table--striped" id="advancement-table"></div>
        </div>
      </div>
    </section>
  </main>
  <%@ include file="/WEB-INF/views/common/toast.jspf" %>
  <script>window.STARTLINE = ${empty requestScope.bootstrapJson ? '{}' : requestScope.bootstrapJson};</script>
  <script src="${pageContext.request.contextPath}/static/js/api.js?v=20261228f"></script>
  <script src="${pageContext.request.contextPath}/static/js/common.js?v=20261228f"></script>
  <script src="${pageContext.request.contextPath}/static/js/pages/admin-meet-advancements.js?v=20261228f"></script>
</body>
</html>
